import {geometry} from './geometry.mjs';
import {gameNames} from './names.mjs';
import fs from 'node:fs';
import path from 'node:path';
import {indexArchive} from './archive.mjs';

// Read only the units required by the base-map routing probe.
export function definitions(text, looks, models) {
    const clean = text.replace(/\/\*[\s\S]*?\*\/|\/\/[^\n]*|#[^\n]*/g, '');
    for (const [,type,key,body] of clean.matchAll(/\b(road_look|prefab_model)\s*:\s*\w+\.(\w+)\s*\{([^{}]*)\}/gi)) {
        if (type.toLowerCase() === 'prefab_model') {
            const file = body.match(/\bprefab_desc\s*:\s*"\/?([^"]+\.ppd)"/i);
            if (file) models.set(key.toLowerCase(), file[1]);
        } else {
            const lanes = {left: [], right: []};
            for (const [,side,value] of body.matchAll(/lanes_(left|right)\s*\[\d*\]\s*:\s*"?([\w.]+)/gi)) {
                lanes[side.toLowerCase()].push(value);
            }
            looks.set(key.toLowerCase(),lanes);
        }
    }
}

// PPD 25. Each input lane starts a chain of curves. A geometric crossing
// never creates an edge. Stop at exit lanes and keep the shortest branch.
export function junction(buf) {
    if (buf.readUInt32LE() !== 25) throw Error('PPD_VERSION');
    const count = buf.readUInt32LE(4), curves = buf.readUInt32LE(8);
    const nodesAt = buf.readUInt32LE(48), curvesAt = buf.readUInt32LE(52);
    if (count > 128 || curves > 65536 || nodesAt + count*104 > buf.length ||
        curvesAt + curves*132 > buf.length) throw Error('PPD_SIZE');
    const {ports,lanes}=geometry(buf,count,curves,nodesAt,curvesAt);
    const paths=new Map();
    const inputs = [], outputs = new Map(), turns = [];
    for (let i=0; i<count; i++) {
        const start = nodesAt + i*104 + 40;
        inputs.push([]);
        for (let j=0; j<16; j++) {
            const lane = buf.readInt32LE(start + j*4);
            if (lane === -1) continue;
            if (lane < 0 || lane >= curves) throw Error('PPD_LANE');
            if (j<8) inputs[i].push(lane);
            else outputs.set(lane,i);
        }
    }
    inputs.forEach((entries,from) => {
        const best = new Map(), exits = new Map();
        const queue = entries.map(l => [l,0,null]);
        for (const [lane,cost,parent] of queue) {
            if (cost >= (best.get(lane) ?? Infinity)) continue;
            best.set(lane,cost);
            const link={lane,parent};
            const {length,next}=lanes[lane];
            const total = cost + length;
            if (outputs.has(lane)) {
                const to = outputs.get(lane);
                if (to !== from && total < (exits.get(to) ?? Infinity)) {
                    exits.set(to,total);
                    const path=[];
                    for (let p=link;p;p=p.parent) path.push(p.lane);
                    paths.set(from+":"+to,path.reverse());
                }
                continue;
            }
            for (const id of next) queue.push([id,total,link]);
        }
        for (const [to,length] of exits) turns.push([from,to,length]);
    });
    return {count,turns,inputs,outputs,ports,lanes,paths};
}

export function readAssets(folder, map, tokens, stats, layers = []) {
    const handles = [], archives = [map], looks = new Map(), models = new Map(), layouts = new Map();
    const errors = stats.errors = {};
    function note(e) {
        if (e.dlc) throw e;
        const key = e.code || (/^[A-Z_0-9]+$/.test(e.message) ? e.message : 'INVALID');
        errors[key] = (errors[key] || 0) + 1;
    }
    try {
        for (const file of ['base.scs','base_share.scs','def.scs']) {
            try {
                const fd = fs.openSync(path.join(folder,file),'r');
                handles.push(fd);
                archives.unshift(indexArchive(fd));
            } catch (e) { note(e); }
        }
        stats.archives = archives.length;
        // Later archives override individual files. Parse definitions in the same order.
        for (const {file,index} of layers) {
            const wrap = fn => name => {
                try { return fn(name); }
                catch (e) { throw Object.assign(e,{dlc:file}); }
            };
            archives.unshift({has:index.has,read:wrap(index.read),list:wrap(index.list)});
        }
        const read = name => {
            const source = archives.find(a => a.has(name));
            if (!source) throw Error('MISSING_ASSET');
            return source.read(name);
        };
        const seen = new Set();
        function parse(name) {
            if (seen.has(name)) return;
            seen.add(name);
            try {
                const text = read(name).toString('utf8');
                definitions(text,looks,models);
                for (const [,file] of text.matchAll(/^\s*@include\s+"([^"]+)"/gm)) {
                    parse(path.posix.resolve('/',path.posix.dirname(name),file).slice(1));
                }
            } catch (e) { note(e); }
        }
        for (const a of [...archives].reverse()) {
            if (!a.has('def/world')) continue;
            try {
                for (const f of a.list('def/world')) {
                    if (/^(road_look|prefab)\..*sii$/.test(f)) parse('def/world/'+f);
                }
            } catch (e) { note(e); }
        }
        for (const token of tokens) {
            if (!models.has(token)) continue;
            try { layouts.set(token,junction(read(models.get(token)))); }
            catch (e) { note(e); }
        }
        Object.assign(stats,{definitionFiles:seen.size, looks:looks.size, models:models.size, layouts:layouts.size});
        return {looks,layouts,names:gameNames(archives)};
    } finally { for (const fd of handles) fs.closeSync(fd); }
}
