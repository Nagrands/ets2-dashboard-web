import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { spawnSync } from 'node:child_process';
import { fixture, defs } from './fixtures.mjs';
import { pathId } from './archive.mjs';

assert.equal(pathId('map/europe'), 2581552279261312147n);
assert.equal(pathId('map/usa'), 16306826772919642381n);
assert.equal(pathId('map/europe/sec+0000+0000.base'), 14321506504709260186n);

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
