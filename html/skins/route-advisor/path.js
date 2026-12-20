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
export function fastest(adj, starts, stops) {
    const queue = new MinQueue(), best = new Map();
    const goals = stops.map(ids => new Set(ids));
    function visit(node, step, cost, edge, prev) {
        while (goals[step]?.has(node)) step++;
        const key = [node,step,edge?.source].join('/');
        if (cost >= (best.get(key) ?? Infinity)) return;
        best.set(key,cost);
        queue.push({key,node,step,cost,edge,prev});
    }
    for (const start of starts) visit(start,0,0);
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
export function routePosition(point,path,nodes) {
    const [x,y,z,heading,speed]=point;
    const angle=heading*2*Math.PI;
    let best, score=Infinity, ahead=0;
    for (let i=0; i<path.length && i<12 && ahead<180; i++) {
        const {a,b}=path[i], from=nodes.get(a), to=nodes.get(b);
        const dx=to[0]-from[0], dy=to[1]-from[1], length=Math.hypot(dx,dy);
        ahead+=length;
        if (length<.01) continue;
        const alignment=-(dx*Math.sin(angle)+dy*Math.cos(angle))/length;
        if (speed>8 && alignment<-.35) continue;
        const along=((x-from[0])*dx+(y-from[1])*dy)/length;
        if (along < -2 || along>length+2) continue;
        const t=Math.max(0,Math.min(1,along/length));
        const px=from[0]+t*dx, py=from[1]+t*dy, pz=from[2]+t*(to[2]-from[2]);
        const gap=Math.hypot(x-px,y-py), height=Math.abs(z-pz);
        if (gap>16 || height>4) continue;
        const penalty=gap+2*height+(speed>8 ? 4*(1-alignment) : 0)+i*.25;
        if (penalty>=score) continue;
        score=penalty;
        best={index:i, fraction:t, position:[px,py,pz,heading,speed]};
    }
    return best;
}
