import {fastest} from '../../html/skins/route-advisor/path.js';
export {fastest};
// Initial travel-time estimates, in km/h. These are not posted speed limits.
function speed(lanes) {
    if (lanes.some(l => /motorway|freeway|highway/i.test(l))) return 80;
    if (lanes.some(l => /city|urban|local/i.test(l))) return 45;
    return 65;
}

export function buildGraph({nodes, roads, prefabs, companies}, {looks,layouts}, guards = new Set([0])) {
    const edges = [], adj = new Map(), depots = [];
    const stats = {unknownRoads:0, unknownPrefabs:0, oneWay:0, turns:0, roadEdges:0};
    function add(a,b,metres,kmh,source) {
        if (a === b || !nodes.has(a) || !nodes.has(b) || !(metres>0 && Number.isFinite(metres))) return;
        const edge = {a,b,metres,seconds:metres*3.6/kmh,source};
        if (!adj.has(a)) adj.set(a,[]);
        adj.get(a).push(edge);
        edges.push(edge);
    }
    roads.forEach(([a,b,guard,hidden,token,length],i) => {
        if (!guards.has(guard ?? 0) || hidden) return;
        const lanes = looks.get(token);
        if (!lanes) { stats.unknownRoads++; return; }
        if (!!lanes.left.length !== !!lanes.right.length) stats.oneWay++;
        if (lanes.right.length) add(a,b,length,speed(lanes.right),i);
        if (lanes.left.length) add(b,a,length,speed(lanes.left),i);
    });
    stats.roadEdges = edges.length;
    const entrances = new Map();
    let source = roads.length;
    for (const [id,ids,token,origin,guard,hidden] of prefabs) {
        if (!guards.has(guard ?? 0) || hidden) continue;
        entrances.set(id,ids.filter(k => nodes.has(k)));
        const layout = layouts.get(token);
        if (!layout || layout.count !== ids.length || !(origin >= 0 && origin < ids.length)) {
            stats.unknownPrefabs++;
            continue;
        }
        const at = i => ids[(i+ids.length-origin)%ids.length];
        for (const [a,b,length] of layout.turns) add(at(a),at(b),length,30,source);
        source++;
    }
    stats.turns = edges.length-stats.roadEdges;
    const endpoints = new Set(edges.flatMap(e => [e.a,e.b]));
    for (const [city,company,id] of companies) {
        const ids = (entrances.get(id) || []).filter(k => endpoints.has(k));
        if (ids.length) depots.push({city,company,id,ids});
    }
    stats.depots = depots.length;
    stats.vertices = endpoints.size;
    return {edges,adj,depots,stats};
}

// A deterministic intercity check, independent of the current player profile.
export function sample(graph) {
    const sorted = graph.depots.slice().sort((a,b)=>a.city.localeCompare(b.city));
    const first = ['berlin','hamburg','nurnberg'].map(c => sorted.find(d=>d.city===c)).filter(Boolean);
    const candidates = [...first,...sorted.slice(0,6)];
    for (const from of candidates.slice(0,4)) {
        for (const to of candidates) {
            if (from.city === to.city) continue;
            const result = fastest(graph.adj,from.ids,[to.ids]);
            if (result?.path.length) return {from:from.city,to:to.city,...result};
        }
    }
    return null;
}
