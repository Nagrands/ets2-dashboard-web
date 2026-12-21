import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { spawnSync } from 'node:child_process';
import { deflateSync } from 'node:zlib';
import { pathId } from './archive.mjs';

assert.equal(pathId('map/europe'), 2581552279261312147n);
assert.equal(pathId('map/usa'), 16306826772919642381n);
assert.equal(pathId('map/europe/sec+0000+0000.base'), 14321506504709260186n);

function u32(n) {
    const b = Buffer.alloc(4);
    b.writeUInt32LE(n);
    return b;
}
function item(type, id, n) {
    const b = Buffer.alloc(57 + n);
    b.writeUInt32LE(type);
    b.writeBigUInt64LE(id, 4);
    return b;
}
function node(id, x, height) {
    const b = Buffer.alloc(56);
    b.writeBigUInt64LE(id);
    b.writeInt32LE(x * 256, 8);
    b.writeInt32LE(height * 256, 12);
    b.writeFloatLE(1, 20);
    return b;
}
function sector(version) {
    const road = item(3, 10n, 212);
    road.writeBigUInt64LE(1n, 57 + 192);
    road.writeBigUInt64LE(2n, 57 + 200);
    road.writeBigUInt64LE(11n, 57+4); // road.a
    road.writeFloatLE(42,57+208);
    const prefab = item(4, 20n, 66);
    prefab.writeUInt32LE(1, 57 + 20);
    prefab.writeBigUInt64LE(2n, 57 + 24);
    const company = item(6, 30n, 36);
    company.writeBigUInt64LE(20n, 57 + 8);
    company.writeBigUInt64LE(12n,57); // b
    const origin = Buffer.from(prefab);
    origin.writeBigUInt64LE(21n,4);
    origin.writeBigUInt64LE(1n,57+24);
    const sender = Buffer.from(company);
    sender.writeBigUInt64LE(31n,4);
    sender.writeBigUInt64LE(11n,57); // a
    sender.writeBigUInt64LE(21n,57+8);
    return Buffer.concat([u32(version), Buffer.alloc(12), u32(5), road, prefab, company, origin, sender,
        u32(2), node(1n, -5, 1), node(2n, 6, 7), u32(0)]);
}
function fixture(version, compressMetadata = true, guard = 0) {
    const name = Buffer.from('sec+0000+0000.base');
    const dir = Buffer.concat([u32(1), Buffer.from([name.length]), name]);
    const data = sector(version);
    data[20+57+1] = guard;
    const packed = deflateSync(data);
    const h = Buffer.alloc(256);
    h.write('SCS#'); h.writeUInt32LE(2, 4); h.write('CITY', 8);
    [2,32,10,40,64,0,96].forEach((v,i) => h.writeUInt32LE(v, 12 + i*4));
    h.writeBigUInt64LE(2581552279261312147n,64);
    h.writeBigUInt64LE(14321506504709260186n,80);
    h[76]=1; h[78]=1; h[88]=1; h[92]=1;
    h[96]=2; h[99]=129; h[100]=6; h[103]=128;
    h[104]=dir.length; h[108]=dir.length; h[116]=10;
    h.writeUInt32LE(0x10000000 + packed.length,120);
    h.writeUInt32LE(data.length,124); h[132]=16;
    if (compressMetadata) {
        const compressed = deflateSync(h.subarray(96,136));
        assert.notEqual(compressed.length,40);
        h.writeUInt32LE(compressed.length,24);
        compressed.copy(h,96);
    }
    dir.copy(h,160);
    return Buffer.concat([h,packed]);
}
const cwd = fs.mkdtempSync(path.join(os.tmpdir(), 'GPS тест '));
function check(data, code) {
    fs.writeFileSync(path.join(cwd, 'base_map.scs'), data);
    const result = spawnSync(process.execPath, [path.resolve(process.argv[2]), cwd, '--en'], {cwd, encoding:'utf8'});
    assert.equal(result.status, code, result.stdout + result.stderr);
    const raw = fs.readFileSync(path.join(cwd,'report.json'),'utf8');
    assert(!raw.includes(cwd));
    return JSON.parse(raw);
}
const ok = check(fixture(907),0);
assert.equal(ok.format,3);
assert.equal(ok.metadataBlocks,10);
assert.equal(ok.stage,'complete');
assert.equal(check(fixture(907,false),0).status,'DECODED');
const malformed = fixture(907);
malformed.writeUInt32LE(1,20);
const failure = check(malformed,1);
assert.equal(failure.stage,'metadata');
assert.equal(failure.reason,'ERR_BUFFER_TOO_LARGE');
assert.equal(ok.connectedRoads,1);
assert.match(fs.readFileSync(path.join(cwd,"overview.local.svg"),"utf8"), /M-5,0L6,0/);
assert.equal(ok.matchedCompanies,2);
assert.equal(ok.roadsWithHeightChange,1);
assert.deepEqual(JSON.parse(fs.readFileSync(path.join(cwd,'network.local.json'))).nodes,
    [['1',[-5,0,1]],['2',[6,0,7]]]);
assert.equal(check(fixture(999),1).errors.VERSION,1);
assert.equal(check(fixture(907).subarray(0,256),1).errors.BOUNDS,1);
assert.equal(check(Buffer.alloc(53),1).reason,'HASHFS_HEADER');
assert.equal(ok.routing.status,'NO_SAMPLE');
// Synthetic def.scs with a one-way road. Both depots are reachable
// only in order a -> b. Missing definitions above must yield no route.
const defs = Buffer.alloc(512);
fixture(907,false).copy(defs,0,0,136);
const name = Buffer.from('road_look.sii');
const dir = Buffer.concat([u32(1),Buffer.from([name.length]),name]);
const body = Buffer.from('SiiNunit { road_look : road.a { lanes_right[]: "traffic_lane.local" } }');
defs.writeBigUInt64LE(pathId('def/world'),64);
defs.writeBigUInt64LE(pathId('def/world/road_look.sii'),80);
defs.writeUInt32LE(dir.length,104);
defs.writeUInt32LE(dir.length,108);
defs.writeUInt32LE(body.length,120);
defs.writeUInt32LE(body.length,124);
dir.copy(defs,160);
body.copy(defs,256);
fs.writeFileSync(path.join(cwd,'def.scs'),defs);
const routed = check(fixture(907),0);
assert.deepEqual(routed.routing,{status:'SAMPLE_FOUND',from:'a',to:'b',edges:1,worldMetres:42});
assert.equal(routed.graph.oneWay,1);
assert.equal(routed.graph.roadEdges,1);
for (const name of ['base.scs','base_share.scs']) fs.writeFileSync(path.join(cwd,name),defs);
fs.unlinkSync(path.join(cwd,'overview.local.svg'));
const embedded = spawnSync(process.execPath,[path.resolve(process.argv[2]),cwd,'--embedded'],{cwd,encoding:'utf8'});
assert.equal(embedded.status,0,embedded.stdout+embedded.stderr);
assert.equal(JSON.parse(fs.readFileSync(path.join(cwd,'report.json'))).assets.archives,4);
assert(!fs.existsSync(path.join(cwd,'overview.local.svg')));
console.log('RouteProbe OK');

function expansionCheck() {
    const run = spawnSync(process.execPath,[path.resolve(process.argv[2]),cwd,'--embedded'],{cwd,encoding:'utf8'});
    assert.equal(run.status,0,run.stdout+run.stderr);
    return JSON.parse(fs.readFileSync(path.join(cwd,'report.json')));
}
const east = path.join(cwd,'dlc_east.scs'), balt = path.join(cwd,'dlc_balt.scs');
fs.writeFileSync(east,fixture(907,true,7));
assert.equal(expansionCheck().graph.roadEdges,0); // transition requires both regions
fs.writeFileSync(balt,defs);
const both = expansionCheck();
assert.deepEqual(both.dlc.guards,[0,1,6,7]);
assert.equal(both.graph.roadEdges,1);
fs.unlinkSync(balt);
assert.equal(expansionCheck().graph.roadEdges,0);
fs.writeFileSync(east,fixture(999));
const fallback = expansionCheck();
assert.equal(fallback.dlc.failed['dlc_east.scs'],'INVALID_DATA');
assert.equal(fallback.graph.roadEdges,1);
fs.writeFileSync(east,Buffer.alloc(10));
fs.writeFileSync(balt,defs);
const partial = expansionCheck();
assert.deepEqual(partial.dlc.loaded,['dlc_balt.scs']);
assert.deepEqual(partial.dlc.guards,[0,6]);
assert(partial.dlc.failed['dlc_east.scs']);
console.log('DLC overlay, combined guards, removal and partial recovery OK');
