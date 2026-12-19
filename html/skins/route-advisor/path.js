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
