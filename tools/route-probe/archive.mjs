// HashFS v2 layout and SCS variant of CityHash64, see NOTICE.md.
import fs from 'node:fs';
import { inflateSync, inflateRawSync, zstdDecompressSync } from 'node:zlib';

const u = n => BigInt.asUintN(64, n);
const rotate = (n, k) => u((u(n) >> k) | (n << (64n - k)));
function combine(x, y) {
    const m = 0x9ddfea08eb382d69n;
    const mix = n => n ^ (n >> 47n);
    const a = mix(u((x ^ y) * m));
    return u(mix(u((y ^ a) * m)) * m);
}

const k0 = 0xc3a5c85c97cb3127n, k1 = 0xb492b66fbe98f273n, k2 = 0x9ae16a3b2f90404fn;
const shiftMix = x => u(x) ^ (u(x) >> 47n);

// CityHash64 as used by the archive index. Asset names can exceed 64 bytes.
function longId(word, n) {
    const len = BigInt(n);
    if (n <= 64) {
        function half(a, b, c, z) {
            const v = rotate(a + z, 52n) + rotate(a, 37n) + rotate(a + b, 7n);
            return [a + b + c + z, v + rotate(a + b + c, 31n)];
        }
        const [vf, vs] = half(word(0) + (len + word(n-16))*k0, word(8), word(16), word(24));
        const [wf, ws] = half(word(16) + word(n-32), word(n-24), word(n-16), word(n-8));
        return u(shiftMix(shiftMix((vf + ws)*k2 + (wf + vs)*k0)*k0 + vs)*k2);
    }
    function weak(i, a, b) {
        a += word(i);
        const first = a;
        b = rotate(b + a + word(i+24), 21n);
        a += word(i+8) + word(i+16);
        return [u(a + word(i+24)), u(b + rotate(a,44n) + first)];
    }
    let x = word(n-40), y = word(n-16) + word(n-56);
    let z = combine(word(n-48) + len, word(n-24));
    let v = weak(n-64, len, z), w = weak(n-32, y+k1, x);
    x = x*k1 + word(0);
    for (let i=0; i+64<n; i+=64) {
        x = u(rotate(x+y+v[0]+word(i+8),37n)*k1) ^ w[1];
        y = u(rotate(y+v[1]+word(i+48),42n)*k1 + v[0] + word(i+40));
        z = u(rotate(z+w[0],33n)*k1);
        v = weak(i,v[1]*k1,x+w[0]);
        w = weak(i+32,z+w[1],y+word(i+16));
        [x,z] = [z,x];
    }
    return combine(combine(v[0],w[0])+shiftMix(y)*k1+z, combine(v[1],w[1])+x);
}

export function pathId(path) {
    const bytes = Buffer.from(path);
    const len = BigInt(bytes.length);
    const word = i => bytes.readBigUInt64LE(i);
    if (len >= 4n && len <= 8n) return combine(len + 8n * BigInt(bytes.readUInt32LE()), BigInt(bytes.readUInt32LE(bytes.length-4)));
    if (len > 8n && len <= 16n) {
        const last = word(bytes.length-8);
        return combine(word(0), rotate(last + len, len)) ^ last;
    }
    if (len > 32n) return longId(word, bytes.length);
    if (len < 17n || len > 32n) throw Error('PATH_LENGTH');
    const a = word(0) * 0xb492b66fbe98f273n;
    const b = word(8);
    const c = word(bytes.length - 8) * 0x9ae16a3b2f90404fn;
    const d = word(bytes.length - 16) * 0xc3a5c85c97cb3127n;
    return combine(rotate(a - b, 43n) + rotate(c, 30n) + d,
        a + rotate(b ^ 0xc949d7c7509e6557n, 20n) - c + len);
}

export function indexArchive(fd, diagnostic = {}) {
    diagnostic.stage = 'header';
    const size = fs.fstatSync(fd).size;
    function read(offset, length, expected = length, method = length === expected ? 0 : 1) {
        if (offset + length > size || Math.max(length, expected) > 128 * 1024 ** 2) throw Error('BOUNDS');
        const buf = Buffer.alloc(length);
        if (fs.readSync(fd, buf, 0, length, offset) !== length) throw Error('SHORT_READ');
        const decode = [null, inflateSync, inflateRawSync, null, zstdDecompressSync][method];
        if (method && !decode) throw Error('COMPRESSION_' + method);
        const result = method ? decode(buf, {maxOutputLength: expected || 1}) : buf;
        if (result.length !== expected) throw Error('LENGTH');
        return result;
    }
    const h = read(0, 53);
    if (h.toString('latin1', 0, 4) !== 'SCS#' || h.readUInt32LE(4) !== 2 ||
        h.toString('latin1', 8, 12) !== 'CITY') throw Error('HASHFS_HEADER');
    // HashFS v2 counts 16-byte entries and 4-byte metadata blocks.
    // The compressed lengths, in contrast, are already in bytes.
    diagnostic.entryCount = h.readUInt32LE(12);
    diagnostic.metadataBlocks = h.readUInt32LE(20);
    diagnostic.stage = 'entries';
    const table = read(Number(h.readBigUInt64LE(28)), h.readUInt32LE(16), diagnostic.entryCount * 16);
    diagnostic.stage = 'metadata';
    const meta = read(Number(h.readBigUInt64LE(36)), h.readUInt32LE(24), diagnostic.metadataBlocks * 4);
    diagnostic.stage = 'directory';
    const entries = new Map();
    for (let i = 0; i < table.length; i += 16) {
        entries.set(table.readBigUInt64LE(i), table.readUInt32LE(i + 8) * 4);
    }
    function file(name, type) {
        const index = entries.get(pathId(name));
        if (index === undefined) throw Error('MISSING_ENTRY');
        if (meta[index + 3] !== type) throw Error('METADATA_TYPE');
        const start = meta.readUIntLE(index, 3) * 4;
        const packed = meta.readUInt32LE(start);
        return read(meta.readUInt32LE(start + 12) * 16, packed & 0xfffffff,
            meta.readUInt32LE(start + 4) & 0xfffffff, packed >>> 28);
    }
    return {
        has: name => entries.has(pathId(name)),
        read: name => file(name,128),
        list: name => listing(file(name,129))
    };
}

export function archive(fd, diagnostic = {}) {
    const index = indexArchive(fd, diagnostic);
    const root = ['map/europe', 'map/usa'].find(index.has);
    if (!root) throw Error('NO_MAP');
    const names = index.list(root).filter(name => /^sec[+-]\d{4}[+-]\d{4}\.(base|aux)$/.test(name));
    if (!names.length) throw Error('NO_SECTORS');
    diagnostic.stage = 'sectors';
    return {root, names, sector: name => index.read(root + '/' + name), index};
}

function listing(dir) {
    const names = [];
    const count = dir.readUInt32LE();
    let pos = 4 + count;
    if (pos > dir.length) throw Error('DIRECTORY');
    for (const n of dir.subarray(4, pos)) {
        const name = dir.toString('utf8', pos, pos + n);
        names.push(name);
        pos += n;
    }
    if (pos !== dir.length) throw Error('DIRECTORY');
    return names;
}
