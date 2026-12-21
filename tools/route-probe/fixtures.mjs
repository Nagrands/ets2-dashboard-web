// Synthetic HashFS archives. No files from a game installation are needed.
import assert from 'node:assert/strict';
import {deflateSync} from 'node:zlib';
import {pathId} from './archive.mjs';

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
export function fixture(version, compressMetadata = true, guard = 0) {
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

export const defs = Buffer.alloc(512);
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
