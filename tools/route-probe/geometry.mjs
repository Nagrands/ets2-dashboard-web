// PPD v25 positions use X,Z(height),Y. Sample Hermite tangents in the map plane.
export function geometry(buf,count,curves,nodesAt,curvesAt) {
    const point=p=>[buf.readFloatLE(p),buf.readFloatLE(p+8),buf.readFloatLE(p+4)];
    const ports=Array.from({length:count},(_,i)=>point(nodesAt+i*104+16));
    const lanes=Array.from({length:curves},(_,i)=>{
        const p=curvesAt+i*132, length=buf.readFloatLE(p+72), n=buf.readUInt32LE(p+108);
        if (!Number.isFinite(length) || length<0 || n>4) throw Error('PPD_CURVE');
        const next=Array.from({length:n},(_,j)=>buf.readUInt32LE(p+76+j*4));
        if (next.some(id=>id>=curves)) throw Error('PPD_NEXT');
        const a=point(p+16), b=point(p+28);
        function tangent(offset) {
            const w=buf.readFloatLE(p+offset), y=buf.readFloatLE(p+offset+8);
            if (Math.hypot(w,y)<.5) return [b[0]-a[0],b[1]-a[1]];
            const angle=2*Math.atan2(-y,w)-Math.PI/2;
            return [length*Math.cos(angle),length*Math.sin(angle)];
        }
        const u=tangent(40),v=tangent(56), points=[a];
        const steps=Math.min(32,Math.ceil(length/5));
        for (let j=1;j<steps;j++) {
            const t=j/steps,s=1-t;
            points.push(a.map((x,k)=>k===2 ? s*x+t*b[k] :
                x*s*s*(1+2*t)+b[k]*t*t*(1+2*s)+s*t*(s*u[k]-t*v[k])));
        }
        points.push(b);
        return {points,next,length};
    });
    return {ports,lanes};
}

export const gap=(a,b)=>Math.hypot(a[0]-b[0],a[1]-b[1]);

export function placement(ports,world) {
    if (!ports || ports.length<2 || world.some(p=>!p)) return;
    const a=ports[0], b=world[0];
    const i=ports.reduce((best,p,j)=>gap(a,p)>gap(a,ports[best])?j:best,0);
    if (gap(a,ports[i])<1) return;
    const angle=(p,q)=>Math.atan2(q[1]-p[1],q[0]-p[0]);
    const d=angle(b,world[i])-angle(a,ports[i]), c=Math.cos(d),s=Math.sin(d);
    const transform=([x,y,z])=>[b[0]+c*(x-a[0])-s*(y-a[1]),b[1]+s*(x-a[0])+c*(y-a[1]),b[2]+z-a[2]]
        .map(n=>Math.round(n*100)/100);
    if (ports.every((p,j)=>gap(transform(p),world[j])<2)) return transform;
}

// A directed cycle alone can be a city block. Require a compact, nearly
// circular loop with consistent winding and several independent branches.
export function circular(points) {
    if (points.length<6) return false;
    const center=[0,1].map(k=>{
        const values=points.map(p=>p[k]);
        return (Math.min(...values)+Math.max(...values))/2;
    });
    const radii=points.map(p=>gap(center,p)), radius=Math.max(...radii);
    if (!(radius>=5 && radius<=110 && Math.min(...radii)>.68*radius)) return false;
    let winding=0,travel=0;
    for (let i=0;i<points.length;i++) {
        const [x,y]=points[i], [u,v]=points[(i+1)%points.length];
        const delta=Math.atan2(v-center[1],u-center[0])-Math.atan2(y-center[1],x-center[0]);
        const step=Math.atan2(Math.sin(delta),Math.cos(delta));
        if (Math.abs(step)>1.3) return false;
        winding+=step;
        travel+=Math.abs(step);
    }
    return Math.abs(winding)>6 && travel<7;
}

export function ringLanes({lanes,outputs}) {
    const seen=new Set(), active=new Map(), stack=[], ring=new Set();
    function visit(id) {
        if (active.has(id)) {
            const cycle=stack.slice(active.get(id));
            if (cycle.filter(k=>lanes[k].next.length>1).length>=3 &&
                circular(cycle.flatMap(k=>lanes[k].points.slice(0,-1)))) {
                for (const k of cycle) ring.add(k);
            }
            return;
        }
        if (seen.has(id) || outputs.has(id) || stack.length>=256) return;
        seen.add(id);
        active.set(id,stack.length);
        stack.push(id);
        for (const next of lanes[id].next) visit(next);
        stack.pop();
        active.delete(id);
    }
    lanes.forEach((_,i)=>visit(i));
    // A merge may share its first fork with a circulating lane. A driver
    // can take that exit before traversing any edge of the closed cycle.
    const forks=new Map();
    for (const i of ring) {
        const next=lanes[i].next;
        if (next.length>1) forks.set([...next].sort().join(','),lanes[i].points.at(-1));
    }
    lanes.forEach(({points,next},i)=>{
        const fork=forks.get([...next].sort().join(','));
        if (fork && gap(points.at(-1),fork)<1) ring.add(i);
    });
    return ring;
}

// Split only confirmed rings. A vertex at each lane end preserves legal
// successors even where several lane centre lines cross.
export function expandRing(layout,at,transform,nodes,allocate,emit,group) {
    const ring=layout.ring??=ringLanes(layout);
    if (!ring.size || layout.outputs.size<3) return false;
    const {lanes,inputs,outputs}=layout;
    const paths=lanes.map(l=>l.points.map(transform));
    if (paths.some((path,i)=>!path.flat().every(Number.isFinite) ||
        lanes[i].next.some(j=>gap(path.at(-1),paths[j][0])>3))) return false;
    const ends=paths.map((path,i)=>outputs.has(i)?at(outputs.get(i)):allocate(path.at(-1)));
    function connect(a,i,prev) {
        const b=ends[i], lane=lanes[i];
        const fields={junction:group};
        if (outputs.has(i)) fields.port=true;
        if (ring.has(i)) fields.ring=group;
        else if (ring.has(prev)) {
            const todo=new Set([i]), destinations=new Set();
            for (const k of todo) {
                if (outputs.has(k)) destinations.add(at(outputs.get(k)));
                else for (const j of lanes[k].next) if (!ring.has(j)) todo.add(j);
            }
            if (destinations.size===1) fields.outlet=[...destinations][0];
        }
        emit(a,b,Math.max(.1,lane.length),paths[i].slice(1,-1),fields);
    }
    inputs.forEach((list,k)=>list.forEach(i=>connect(at(k),i)));
    lanes.forEach((lane,k)=>{
        if (!outputs.has(k)) for (const i of lane.next) connect(ends[k],i,k);
    });
    return true;
}

// Some circles consist of separate junctions joined by short one-way roads.
export function markCircles(edges,adj,nodes,roadCount) {
    for (const first of edges) {
        if (first.ring!=null || first.source>=roadCount || first.metres>100) continue;
        const path=[], visited=new Set();
        let budget=96;
        function follow(e,length) {
            if (--budget<0 || e.ring!=null || e.junction!=null || e.metres+length>600 || path.length>=36 ||
                visited.has(e.a) || (adj.get(e.b)||[]).some(back=>back.b===e.a)) return false;
            path.push(e);
            visited.add(e.a);
            const next=adj.get(e.b)||[];
            if (e.b===first.a) {
                const branches=path.filter(link=>adj.get(link.a).some(x=>x!==link));
                if (branches.length>=3 && circular(path.flatMap(x=>[nodes.get(x.a),...(x.shape||[])]))) {
                    for (const link of path) {
                        link.ring=first.source;
                    }
                    return true;
                }
            } else if (next.some(x=>x.source!==e.source && follow(x,length+e.metres))) return true;
            visited.delete(e.a);
            path.pop();
            return false;
        }
        follow(first,0);
    }
}
