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

import {routePosition} from '../../html/skins/route-advisor/path.js';
const coordinates=new Map([[1,[0,100,2]],[2,[0,0,2]],[3,[100,0,2]]]);
const itinerary=[{a:1,b:2},{a:2,b:3}];
const locate=(...point)=>routePosition(point,itinerary,coordinates);
assert.deepEqual(locate(6,23,2,0,40).position,[0,23,2,0,40]);
assert.equal(locate(0,23,10,0,40),undefined);
assert.equal(locate(0,34,2,.5,50),undefined);
assert.equal(locate(42,1,2,.75,45).index,1);
assert.equal(locate(28,38,2,0,40),undefined);
console.log('Route position OK');

import {itinerary as guidance,estimate} from '../../html/skins/route-advisor/guidance.js';
const segments=[[1,2],[2,3],[3,4],[4,5]].map(([a,b],source)=>({a,b,source,metres:100,seconds:10}));
const network={nodes:new Map([...coordinates,[4,[100,-100,2]],[5,[150,-100,2]]]),
    adj:new Map(segments.map(e=>[e.a,[e,{source:11}]])),roadCount:10,depots:[]};
const progress=guidance(segments,network,[4,5]);
assert.equal(progress().turn.kind,'right');
assert.equal(progress().after.kind,'left');
assert.equal(progress(1).after.kind,'stop');
assert.equal(progress(3).turn.kind,'arrive');
assert.equal(progress(0,locate(0,23,2,0,40).fraction).metres,23);
assert.ok(Math.abs(progress(1,.5).km-4.75)<1e-6);
assert.equal(estimate(15,1439,ru=>ru),'Прибытие 00:14 (+1)');
assert.equal(estimate(74,null,ru=>ru),'1 ч 14 мин');
assert.equal(guidance([],network,[1])().km,0);
network.adj=new Map(segments.map(e=>[e.a,[e]]));
assert.equal(guidance(segments,network,[5])().turn.kind,'arrive'); // bends without junctions
segments[1].source=12;
network.nodes.set(4,[200,0,2]);
assert.equal(guidance(segments,network,[5])().turn.kind,'right'); // junction entry to exit
console.log('Route guidance OK');

const longRoad=new Map([[1,[0,420,2]],[2,[0,0,2]],[3,[0,-120,2]]]);
assert.equal(routePosition([2,-10,2,0,89],itinerary,longRoad)?.index,1,
    'crossing the end of a long edge at speed');
import {roadLookup,routeTracker} from '../../html/skins/route-advisor/path.js';
const lanes=new Map([...longRoad,[4,[12,420,2]],[5,[12,0,2]],[6,[0,420,10]],[7,[0,0,10]]]);
const main=[{a:1,b:2,source:1},{a:2,b:3,source:2}];
const parallel={a:4,b:5,source:3},bridge={a:6,b:7,source:4};
const lookup=roadLookup([...main,parallel,bridge],lanes);
const track=routeTracker(lanes,lookup);
const truck=(x,y,z=2)=>[x,y,z,0,90];
assert.equal(lookup(truck(0,90,10)).edge,bridge);
assert.equal(track(truck(0,90),main,0,0).index,0);
assert.equal(track(truck(0,85,10),main,0,200),undefined);
assert.equal(track(truck(1,80),main,0,400).index,0);
assert.equal(track(truck(18,75),main,0,600).position[0],0);
assert.equal(track(truck(2,70),main,0,800).index,0);
for (let t=1000;t<=1800;t+=200) assert.ok(track(truck(12,90-t/40),main,0,t));
assert.equal(track(truck(12,40),main,0,2000),undefined);
assert.equal(lookup(truck(12,40)).edge,parallel);
assert.equal(track(truck(1,35),main,0,2200).index,0);
assert.equal(track(truck(0,-5),main,0,3800).index,1);
assert.equal(track(truck(0,-10),main.slice(1),1,4000).index,0);
assert.equal(track(truck(0,-100),main.slice(1),1,4200),undefined);
console.log('Route continuity, parallel exits and bridges OK');

for (const enabled of [false,true]) {
    const guards = new Set(enabled ? [0,1,6,7] : [0,1]);
    const network = buildGraph({
        nodes:new Set([1,2,3,4,5]),
        roads:[[1,2,1,false,'one',120],[3,4,7,false,'one',100],[4,5,255,false,'one',1]],
        prefabs:[[10,[2,3,5],'test',0,7,false]],companies:[]
    },{looks,layouts:new Map([['test',layout]])},guards);
    assert.equal(network.stats.turns,enabled ? 1 : 0);
    assert.equal(!!fastest(network.adj,[1],[[4]]),enabled);
    assert.equal(fastest(network.adj,[1],[[5]]),null);
}
console.log('DLC interchanges OK');

import {cue,instructions} from '../../html/skins/route-advisor/guidance.js';
import {markCircles,ringLanes} from './geometry.mjs';
// Four ports, rotated by 90 degrees in world coordinates. Drive on either side.
for (const sign of [-1,1]) {
    const polar=(i,r)=>[r*Math.cos(i*Math.PI/4),sign*r*Math.sin(i*Math.PI/4),0];
    const ports=[0,2,4,6].map(i=>polar(i,40));
    const world=([x,y])=>[500-y,100+x,2];
    const nodes=new Map(ports.map((p,i)=>[i,world(p)]));
    const inputs=[], outputs=new Map();
    const lanes=Array.from({length:8},(_,i)=>({
        points:[polar(i,20),polar(i+.5,20),polar(i+1,20)],length:16,next:[(i+1)%8]
    }));
    const roads=[];
    for (let i=0;i<4;i++) {
        nodes.set(i+4,world(polar(i*2,120)));
        roads.push([i+4,i,0,false,'two',80]);
        const point=polar(2*i,20);
        inputs.push([lanes.length]);
        lanes.push({points:[ports[i],point],length:20,next:[2*i]});
        outputs.set(lanes.length,i);
        lanes[(2*i+7)%8].next.push(lanes.length);
        lanes.push({points:[point,ports[i]],length:20,next:[]});
    }
    const layout={ports,lanes,inputs,outputs,count:4,turns:[]};
    const merge={points:[ports[0],polar(2,20)],length:30,next:[...lanes[1].next]};
    assert.ok(ringLanes({lanes:[...lanes,merge],outputs}).has(lanes.length));
    const net=buildGraph({nodes,roads,prefabs:[[100,[0,1,2,3],'circle',0]],companies:[]},
        {looks,layouts:new Map([['circle',layout]])});
    Object.assign(net,{nodes,roadCount:4});
    const lookup=roadLookup(net.edges,nodes);
    for (const n of [1,3]) {
        const {path}=fastest(net.adj,[4],[[4+n]],null,nodes);
        const progress=guidance(path,net,[4+n]);
        assert.equal(progress().turn.number,n);
        assert.equal(progress().metres,80);
        assert.equal(progress(1).turn.kind,'exit');
        assert.equal(progress(2).metres,n*32);
        assert.equal(progress(2).after.kind,'arrive');
        const mid=world(polar(.5,20));
        const matched=lookup([...mid,0,0]);
        assert.ok(matched.gap<.02);
        assert.ok(Math.abs(matched.fraction-.5)<.01);
        const exit=progress(1).turn;
        const missed=net.adj.get(exit.branch).find(e=>e.ring!=null);
        const lap=fastest(net.adj,[missed.b],[[4+n]],missed,nodes);
        assert.equal(guidance([missed,...lap.path],net,[4+n])().turn.id,exit.id);
        const branch=net.adj.get(exit.branch).find(e=>e.outlet!=null);
        const atFork=net.adj.get(exit.branch);
        atFork.push({...branch,source:999});
        assert.equal(guidance(path,net,[4+n])().turn.number,n,'two lanes of one exit');
        atFork.pop();
        const outlet=branch.outlet;
        delete branch.outlet;
        const unknown=guidance(path,net,[4+n])().turn;
        assert.equal(unknown.number,null);
        const en=(_,english)=>english;
        assert.equal(cue(unknown,instructions(en),en)[1],'Roundabout ahead');
        branch.outlet=outlet;
    }
}
// A circle made of individual one-way links, with an ordinary exit at each fork.
{
    const nodes=new Map(),edges=[],adj=new Map();
    for (let i=0;i<8;i++) {
        const edge={a:i,b:(i+1)%8,source:i,metres:16};
        nodes.set(i,[20*Math.cos(i*Math.PI/4),20*Math.sin(i*Math.PI/4),0]);
        edges.push(edge);
        adj.set(i,[edge,{a:i,b:i+8,source:i+8,metres:200}]);
    }
    markCircles(edges,adj,nodes,8);
    assert.ok(edges.every(e=>e.ring===0));
}
{
    const nodes=new Map([[0,[0,0]],[1,[100,0]],[2,[10,1]],[3,[150,80]]]);
    const incoming={a:0,b:1,source:0,metres:100,seconds:10};
    const back={a:1,b:2,source:1,metres:90,seconds:9};
    const forward={a:1,b:3,source:2,metres:100,seconds:10};
    const detour={a:3,b:2,source:3,metres:170,seconds:17};
    const adj=new Map([[1,[back,forward]],[3,[detour]]]);
    const drive=()=>fastest(adj,[1],[[2]],incoming,nodes);
    assert.equal(drive().path[0],forward);
    detour.seconds=100;
    assert.equal(drive().path[0],back);
    assert.equal(drive().seconds,9);
}
console.log('Rotated circles, exits, missed turns and reversal costs OK');
