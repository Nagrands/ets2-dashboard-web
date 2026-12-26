import {withExpansions} from './dlc.mjs';
import {readAssets} from './definitions.mjs';
import {buildGraph,sample} from './routing.mjs';
import {preview} from './preview.mjs';
import fs from 'node:fs';
import path from 'node:path';
import { archive } from './archive.mjs';
import { parseSector } from 'sector-parser';
import { ItemType } from '@truckermudgeon/map/constants';

const en = process.argv.includes('--en');
const tr = (ru, english) => en ? english : ru;
const report = {format: 3, stage: 'input', status: 'FAILED', versions: {}, decoded: 0, errors: {}};
const start = performance.now();

function progress(stage) {
    if (!process.argv.includes('--embedded')) return;
    const total = stage==='sectors' ? report.sectors : 0;
    fs.writeFileSync('progress.json',JSON.stringify({stage,total,processed:total ? report.processed : 0}));
}

function collect(source,folder) {
    const nodes = new Map(), roads = [], companies = [], prefabs = new Map();
    report.map = source.root;
    report.sectors = source.names.length;
    progress('sectors');
    for (const name of source.names) {
        let phase = 'READ';
        try {
            const data = source.sector(name);
            const version = data.readUInt32LE();
            report.versions[version] = (report.versions[version] || 0) + 1;
            if (version !== 907) throw Error('VERSION');
            phase = 'DECODE';
            const sector = parseSector(data, nodes);
            for (const n of sector.nodes) nodes.set(n.uid, [n.x, n.y, n.z]);
            for (const i of sector.items) {
                if (i.type === ItemType.Road) roads.push([i.startNodeUid, i.endNodeUid, i.dlcGuard, i.hidden ?? false, i.roadLookToken, i.length]);
                if (i.type === ItemType.Prefab) prefabs.set(i.uid, [i.nodeUids,i.token,i.originNodeIndex,i.dlcGuard,i.hidden ?? false]);
                if (i.type === ItemType.Company) companies.push([i.cityToken, i.token, i.prefabUid, i.x, i.y]);
            }
            report.decoded++;
        } catch (error) {
            const owner = source.owners?.get(name);
            if (owner) throw Object.assign(error,{dlc:owner.file});
            const code = phase === 'READ' && /^[A-Z0-9_]+$/.test(error.message) ? error.message : phase;
            report.errors[code] = (report.errors[code] || 0) + 1;
        }
        if (++report.processed % 25 === 0) progress('sectors');
        if (report.processed % 100 === 0) console.log(report.processed, '/', report.sectors);
    }
    report.stage = 'links';
    progress(report.stage);
    const coords = id => nodes.get(id);
    const connected = roads.filter(([a,b]) => nodes.has(a) && nodes.has(b));
    Object.assign(report, {
        nodes: nodes.size, roads: roads.length, connectedRoads: connected.length,
        roadsWithHeightChange: connected.filter(([a,b]) => coords(a)[2] !== coords(b)[2]).length,
        prefabs: prefabs.size, companies: companies.length,
        matchedCompanies: companies.filter(c => prefabs.has(c[2])).length
    });
    if (!connected.length || !report.matchedCompanies) throw Error('NO_LINKS');
    const instances = Array.from(prefabs, ([id,fields]) => [id,...fields]);
    const used = new Set();
    for (const [a,b] of roads) { used.add(a); used.add(b); }
    for (const [,ids] of instances) for (const id of ids) used.add(id);
    for (const id of nodes.keys()) if (!used.has(id)) nodes.delete(id);
    report.keptNodes = nodes.size;
    report.stage = 'assets';
    progress(report.stage);
    console.log(tr('Чтение полос и развязок…','Reading lanes and junctions…'));
    report.assets = {};
    const assets = readAssets(folder,source.index,new Set(instances.map(p=>p[2])),report.assets,source.layers);
    report.stage = 'routing';
    progress(report.stage);
    const network = {nodes,roads,companies,prefabs:instances};
    const graph = buildGraph(network,assets,source.guards);
    report.graph = graph.stats;
    const route = sample(graph);
    report.routing = route ? {status:'SAMPLE_FOUND',from:route.from,to:route.to,
        edges:route.path.length,worldMetres:Math.round(route.metres)} : {status:'NO_SAMPLE'};
    report.stage = 'output';
    progress(report.stage);
    const data = JSON.stringify({format:3,geometryVersion:1,...network,nodes:[...nodes],edges:graph.edges,
        names:assets.names,depots:graph.depots,sample:route?.path.map(e=>[e.a,e.b])},
        (_, v) => typeof v === 'bigint' ? v.toString(16) : v);
    fs.writeFileSync('network.local.json', data);
    report.cacheBytes = Buffer.byteLength(data);
    if (!process.argv.includes('--embedded')) preview(connected, companies, coords, route);
    report.status = report.decoded === report.sectors && connected.length === roads.length &&
        report.matchedCompanies === companies.length ? 'DECODED' : 'PARTIAL';
}

function run() {
    const input = process.argv[2];
    if (!input) throw Error('NO_INPUT');
    const file = fs.statSync(input).isDirectory() ? path.join(input, 'base_map.scs') : input;
    const fd = fs.openSync(file, 'r');
    try {
        report.processed = 0;
        progress('archives');
        const base = archive(fd, report);
        if (process.argv.includes('--embedded') && base.root==='map/europe') {
            report.dlc = {failed:{}};
            withExpansions(base,path.dirname(file),report,collect);
        } else collect(base,path.dirname(file));
        report.stage = 'complete';
    } finally { fs.closeSync(fd); }
}

try {
    console.log('RouteProbe 3', tr('Чтение карты…', 'Reading map…'));
    run();
} catch (error) {
    report.reason = error.code || (/^[A-Z0-9_]+$/.test(error.message) ? error.message : 'INVALID_DATA');
} finally {
    report.seconds = Math.round(performance.now() - start) / 1000;
    report.peakMiB = Math.round(process.resourceUsage().maxRSS / 1024);
    fs.writeFileSync('report.json', JSON.stringify(report, null, 2));
    if (report.routing) console.log(report.routing.status);
    console.log(report.status, report.reason || '', tr('Отчёт сохранён в report.json', 'Report saved to report.json'));
    if (report.status !== 'DECODED') process.exitCode = 1;
}
