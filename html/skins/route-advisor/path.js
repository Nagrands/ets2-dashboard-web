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
export function fastest(adj, starts, stops, approach=null) {
    const queue = new MinQueue(), best = new Map();
    const goals = stops.map(ids => new Set(ids));
    function visit(node, step, cost, edge, prev) {
        while (goals[step]?.has(node)) step++;
        const key = [node,step,edge?.source].join('/');
        if (cost >= (best.get(key) ?? Infinity)) return;
        best.set(key,cost);
        queue.push({key,node,step,cost,edge,prev});
    }
    for (const start of starts) visit(start,0,0,approach);
    for (let state; (state=queue.pop()); ) {
        if (best.get(state.key) !== state.cost) continue;
        if (state.step === goals.length) {
            const path = [];
            for (let cur=state; cur.edge; cur=cur.prev) path.push(cur.edge);
            return {seconds:state.cost,metres:path.reduce((n,e)=>n+e.metres,0),path:path.reverse()};
        }
        for (const e of adj.get(state.node) || []) {
            if (state.edge?.source !== e.source) visit(e.b,state.step,state.cost+e.seconds,e,state);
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
        const {a,b}=path[i], from=nodes.get(a), to=nodes.get(b);
        const dx=to[0]-from[0], dy=to[1]-from[1], length=Math.hypot(dx,dy);
        if (!count && previous) ahead=-previous.fraction*length;
        const start=ahead;
        if (previous || count) ahead+=length;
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
        best={index:i, fraction:t, gap, penalty, position:[px,py,pz,heading,speed]};
    }
    return best;
}

// A small local index lets us check whether a different carriageway is a
// better match without scanning the entire ETS2 graph on every frame.
export function roadLookup(edges,nodes) {
    const cells=new Map(), cell=v=>Math.floor(v/256);
    for (const edge of edges) {
        const [x,y]=nodes.get(edge.a), [u,v]=nodes.get(edge.b);
        const steps=Math.max(1,Math.ceil(Math.hypot(u-x,v-y)/100));
        if (steps>10000) continue;
        let last;
        for (let i=0;i<=steps;i++) {
            const key=cell(x+(u-x)*i/steps)+','+cell(y+(v-y)*i/steps);
            if (key===last) continue;
            if (!cells.has(key)) cells.set(key,[]);
            cells.get(key).push(edge);
            last=key;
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
