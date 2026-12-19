import assert from 'node:assert/strict';
import {definitions,junction} from './definitions.mjs';
import {buildGraph,fastest,sample} from './routing.mjs';
import {pathId} from './archive.mjs';

for (const [n,ref] of [[33,7871681864638632205n],[64,4160706257083980174n],
        [65,6874214977554585622n],[136,12864314975552397203n]]) {
    assert.equal(pathId(Array.from({length:n},(_,k)=>String.fromCharCode(32+k%93)).join('')),ref);
}
const looks = new Map(), models = new Map();
definitions(`
SiiNunit {
    prefab_model : prefab.test { prefab_desc: "/prefab/cross/example.ppd" }
    road_look : road.one {
        lanes_right[]: "traffic_lane.highway"
        // lanes_left[]: "traffic_lane.highway"
    }
    road_look : road.two {
        lanes_right[0]: "traffic_lane.local"
        lanes_left[0]: "traffic_lane.local"
    }
}`,looks,models);
assert.equal(models.get('test'),'prefab/cross/example.ppd');
assert.deepEqual(looks.get('one').left,[]);

// PPD with three ports. Curve 0 branches to itself and curve 1.
// Port 2 has no legal entrance from port 0.
const start = 96, curves = start+3*104;
const buf = Buffer.alloc(curves+2*132);
buf.writeUInt32LE(25);
buf.writeUInt32LE(3,4);
buf.writeUInt32LE(2,8);
buf.writeUInt32LE(start,48);
buf.writeUInt32LE(curves,52);
for (let i=0;i<3;i++) buf.fill(255,start+i*104+40,start+(i+1)*104);
buf.writeInt32LE(0,start+40);
buf.writeInt32LE(1,start+104+72);
buf.writeFloatLE(5,curves+72);
buf.writeFloatLE(8,curves+132+72);
buf.writeUInt32LE(2,curves+108);
buf.writeInt32LE(1,curves+80);
const layout = junction(buf);
assert.deepEqual(layout.turns,[[0,1,13]]);
assert.throws(()=>junction(buf.subarray(0,200)),/PPD_SIZE/);
const graph = buildGraph({
    nodes:new Set([1,2,3,4,5,6,7,8]),
    roads:[[1,2,0,false,'one',120],[3,4,0,false,'two',100],
        [1,6,0,false,'one',90],[6,4,0,false,'one',130],
        [1,4,0,false,'two',160],[4,7,1,false,'one',1],[4,8,0,true,'one',1]],
    prefabs:[[10,[3,5,2],'test',1,0,false],[11,[1],'depot',0],[12,[4],'depot',0]],
    companies:[['berlin','one',11],['hamburg','two',12]]
},{looks,layouts:new Map([['test',layout]])});
const solve = (a,...stops) => fastest(graph.adj,[a],stops.map(s=>[s]));
assert.equal(solve(1,4).metres,220); // longer but faster
assert.equal(solve(1,2,4).metres,233);
assert.equal(solve(2,5),null);
assert.equal(solve(2,3).metres,13);
assert.equal(solve(1,7),null);
assert.equal(solve(1,8),null);
assert.equal(solve(1,5,4),null);
assert.deepEqual(solve(3,4,3).path.map(e=>e.b),[4,1,2,3]); // detour instead of U-turn
assert.equal(sample(graph).metres,220);
assert.equal(fastest(new Map([[1,[{a:1,b:2,source:1,seconds:1,metres:4}]]]),[2],[[1]]),null);
console.log('Route graph OK');
