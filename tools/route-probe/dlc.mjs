import fs from 'node:fs';
import path from 'node:path';
import {Ets2DlcGuards, Ets2ScsSourceToDlcGuard} from '@truckermudgeon/map/constants';
import {indexArchive} from './archive.mjs';

// Only sources with a known guard can grant access. Never scan mod or Workshop folders.
export function withExpansions(base, folder, report, collect) {
    const files = fs.readdirSync(folder).sort().filter(file =>
        /^dlc_\w+\.scs$/i.test(file) && Object.hasOwn(Ets2ScsSourceToDlcGuard,file.toLowerCase()));
    const failed = report.dlc.failed;
    const handles = [], layers = [];
    try {
        for (const file of files) {
            try {
                const fd = fs.openSync(path.join(folder,file),'r');
                handles.push(fd);
                const index = indexArchive(fd);
                const names = index.has(base.root) ? index.list(base.root)
                    .filter(name=>/^sec[+-]\d{4}[+-]\d{4}\.(base|aux)$/.test(name)) : [];
                if (!names.length && !index.has('def/world') && !index.has('def/city'))
                    throw Error('NO_MAP_DATA');
                layers.push({file,index,names,guard:Ets2ScsSourceToDlcGuard[file.toLowerCase()]});
            } catch (e) {
                failed[file] = e.code || 'INVALID_ARCHIVE';
            }
        }
        // If a sector fails, discard the whole attempt, including any nodes from that DLC.
        for (;;) {
            const active = layers.filter(layer=>!failed[layer.file]);
            const owners = new Map(base.names.map(name=>[name,null]));
            const installed = new Set();
            for (const layer of active) {
                for (const name of layer.names) owners.set(name,layer);
                for (const id of Ets2DlcGuards[layer.guard]) installed.add(id);
            }
            const guards = new Set(Object.entries(Ets2DlcGuards)
                .filter(([,ids])=>[...ids].every(id=>installed.has(id))).map(([key])=>Number(key)));
            report.dlc.loaded = active.map(layer=>layer.file);
            report.dlc.guards = [...guards];
            Object.assign(report,{processed:0,decoded:0,errors:{},versions:{}});
            try {
                collect({...base,guards,owners,names:[...owners.keys()],layers:active,
                    sector(name) {
                        const layer = owners.get(name);
                        return layer ? layer.index.read(base.root+'/'+name) : base.sector(name);
                    }},folder);
                return;
            } catch (e) {
                if (!active.some(layer=>layer.file===e.dlc)) throw e;
                failed[e.dlc] = 'INVALID_DATA';
            }
        }
    } finally {
        for (const fd of handles) fs.closeSync(fd);
    }
}
