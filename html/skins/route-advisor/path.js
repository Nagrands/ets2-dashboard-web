class MinQueue {
    data = [];
    push(item) {
        let i = this.data.length;
        while (i) {
            const parent = (i-1)>>1;
            if (this.data[parent].cost <= item.cost) break;
            this.data[i] = this.data[parent];
            i = parent;
        }
        this.data[i] = item;
    }
    pop() {
        const a = this.data, first = a[0], tail = a.pop();
        if (a.length) {
            let i = 0;
            while (2*i+1 < a.length) {
                let child = 2*i+1;
                if (child+1 < a.length && a[child+1].cost < a[child].cost) child++;
                if (tail.cost <= a[child].cost) break;
                a[i] = a[child];
                i = child;
            }
            a[i] = tail;
        }
        return first;
    }
}

// Dijkstra with incoming item and ordered stops. A vehicle cannot reverse
// through the same road or chain unrelated turns inside the same prefab.
export function fastest(adj, starts, stops, approach=null,nodes=null) {
    const queue = new MinQueue(), best = new Map();
    const goals = stops.map(ids => new Set(ids));
    function visit(node, step, cost, edge, prev) {
        while (goals[step]?.has(node)) step++;
        const key = [node,step,edge?.source,nodes?edge?.a:null,nodes?prev?.edge?.source:null].join('/');
        if (cost >= (best.get(key) ?? Infinity)) return;
        best.set(key,cost);
        queue.push({key,node,step,cost,edge,prev});
    }
    for (const start of starts) visit(start,0,0,approach);
    for (let state; (state=queue.pop()); ) {
        if (best.get(state.key) !== state.cost) continue;
        if (state.step === goals.length) {
            const path = [];
            for (let cur=state; cur.prev; cur=cur.prev) path.push(cur.edge);
            return {seconds:path.reduce((n,e)=>n+e.seconds,0),metres:path.reduce((n,e)=>n+e.metres,0),path:path.reverse()};
        }
        for (const e of adj.get(state.node) || []) {
            const incoming=state.edge;
            if (incoming?.source===e.source || (incoming?.port && incoming.junction===e.junction)) continue;
            let penalty=0;
            if (nodes && incoming && incoming.ring==null && e.ring==null) {
                const a=nodes.get(incoming.a), b=nodes.get(e.a), c=nodes.get(e.b);
                const delta=Math.atan2(c[1]-b[1],c[0]-b[0])-Math.atan2(b[1]-a[1],b[0]-a[0]);
                // A legal reversal must save at least one minute of driving.
                if (Math.cos(delta)<-.9) penalty=60;
                else if (state.prev?.edge && incoming.metres<40 && state.prev.edge.ring==null) {
                    const d=nodes.get(state.prev.edge.a);
                    if (Math.cos(Math.atan2(c[1]-b[1],c[0]-b[0])-Math.atan2(a[1]-d[1],a[0]-d[0]))<-.94)
                        penalty=60;
                }
            }
            visit(e.b,state.step,state.cost+e.seconds+penalty,e,state);
        }
    }
    return null;
}

// Match only the beginning of the remaining itinerary. Looking ahead to a
// distant leg can skip an entire loop when two sections share a junction.
export function routePosition(point,path,nodes,previous=null,elapsed=0) {
    const [x,y,z,heading,speed]=point;
    const angle=heading*2*Math.PI;
    // Measure lookahead from the last projection, not the beginning of a long road.
    const expected=previous ? (speed+previous.position[4])*elapsed/7200 : 0;
    let best, score=Infinity, ahead=0;
    for (let i=previous?.index??0, count=0; i<path.length && count<18 && ahead<180; i++,count++) {
        const edge=path[i], points=edge.points;
        const total=edge.span ?? Math.hypot(nodes.get(edge.b)[0]-nodes.get(edge.a)[0],
            nodes.get(edge.b)[1]-nodes.get(edge.a)[1]);
        if (!total) continue;
        if (!count && previous) ahead=-previous.fraction*total;
        const base=ahead;
        if (previous || count) ahead+=total;
        let covered=0;
        for (let part=0;part<(points?.length??2)-1;part++) {
            const from=points?.[part]??nodes.get(edge.a),to=points?.[part+1]??nodes.get(edge.b);
            const dx=to[0]-from[0], dy=to[1]-from[1], length=Math.hypot(dx,dy);
            const start=base+covered;
            covered+=length;
            if (length<.01) continue;
            const alignment=-(dx*Math.sin(angle)+dy*Math.cos(angle))/length;
            if (speed>8 && alignment<-.35) continue;
            const along=((x-from[0])*dx+(y-from[1])*dy)/length;
            const margin=previous ? Math.min(10,3+speed/12) : 2;
            if (along < -margin || along>length+margin) continue;
            const t=Math.max(0,Math.min(1,along/length));
            const px=from[0]+t*dx, py=from[1]+t*dy, pz=from[2]+t*(to[2]-from[2]);
            const gap=Math.hypot(x-px,y-py), height=Math.abs(z-pz);
            const advance=start+t*length;
            const drift=previous ? Math.abs(advance-expected) : 0;
            if (previous && (advance < -8 || drift>18+expected*.75)) continue;
            if (gap>(previous && alignment>.65 ? 24 : 16) || height>4) continue;
            const penalty=gap+2*height+(speed>8 ? 6*(1-alignment) : 0)+count*.25+drift*.55;
            if (penalty>=score) continue;
            score=penalty;
            best={index:i,part, fraction:(start-base+t*length)/total, gap, penalty, position:[px,py,pz,heading,speed]};
        }
    }
    return best;
}

// A small local index lets us check whether a different carriageway is a
// better match without scanning the entire ETS2 graph on every frame.
export function roadLookup(edges,nodes) {
    const cells=new Map(), cell=v=>Math.floor(v/256);
    for (const edge of edges) {
        const a=nodes.get(edge.a),b=nodes.get(edge.b);
        if (Array.isArray(edge.shape) && edge.shape.length<=2048 &&
            edge.shape.every(p=>Array.isArray(p) && p.length===3 && p.every(Number.isFinite))) {
            const points=[a,...edge.shape,b];
            const span=points.slice(1).reduce((sum,p,i)=>sum+Math.hypot(p[0]-points[i][0],p[1]-points[i][1]),0);
            if (span>0 && span<edge.metres*3+30) {
                edge.points=points;
                edge.span=span;
            }
        }
        const points=edge.points||[a,b];
        let last;
        for (let k=1;k<points.length;k++) {
            const [x,y]=points[k-1], [u,v]=points[k];
            const steps=Math.max(1,Math.ceil(Math.hypot(u-x,v-y)/100));
            if (steps>10000) continue;
            for (let i=0;i<=steps;i++) {
                const key=cell(x+(u-x)*i/steps)+','+cell(y+(v-y)*i/steps);
                if (key===last) continue;
                if (!cells.has(key)) cells.set(key,[]);
                cells.get(key).push(edge);
                last=key;
            }
        }
    }
    return point=>{
        const cx=cell(point[0]), cy=cell(point[1]);
        let best;
        for (let x=cx-1;x<=cx+1;x++) for (let y=cy-1;y<=cy+1;y++) {
            for (const edge of cells.get(x+','+y)||[]) {
                const candidate=routePosition(point,[edge],nodes);
                if (candidate && (!best || candidate.penalty<best.penalty)) best={...candidate,edge};
            }
        }
        return best;
    };
}

export function routeTracker(nodes,nearby) {
    let last, confirmedAt, suspectSince;
    return (point,path,offset,now)=>{
        const elapsed=now-confirmedAt;
        const previous=last && elapsed<2500 && last.index>=offset
            ? {...last,index:last.index-offset} : null;
        const candidate=routePosition(point,path,nodes,previous,elapsed);
        if (!candidate) return;
        const other=candidate.gap>6 ? nearby(point) : null;
        const competing=other && other.edge.source!==path[candidate.index].source &&
            other.penalty+5<candidate.gap;
        if (candidate.gap>16 || competing) {
            // Do not renew the grace period from weak matches alone.
            suspectSince??=now;
            if (!last || now-suspectSince>900) return;
        } else suspectSince=undefined;
        last={...candidate,index:offset+candidate.index};
        confirmedAt=now;
        return candidate;
    };
}
