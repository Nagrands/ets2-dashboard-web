// Group a directed arc and its approach/exit lanes into one manoeuvre.
function circles(path,net) {
    const turns=new Map(), skip=new Set();
    for (let i=0;i<path.length;i++) {
        const ring=path[i].ring;
        if (ring==null) continue;
        let start=i, end=i+1;
        while (start && path[start-1].junction===ring) start--;
        while (path[end]?.ring===ring) end++;
        const exit=path[end];
        if (!exit) break;
        let last=end;
        while (path[last+1]?.junction===ring) last++;
        for (let k=start;k<=last;k++) skip.add(k);
        const seen=new Set();
        let certain=true, previous=0, arc=0;
        for (let k=i;k<end;k++) {
            const edge=path[k];
            arc+=edge.metres;
            const outlets=new Set();
            for (const branch of net.adj.get(edge.b)||[]) {
                if (branch.ring===ring || branch.source===edge.source) continue;
                const to=branch.junction===ring ? branch.outlet : branch.b;
                if (to==null) certain=false;
                else if (branch.junction!==ring || net.adj.get(to)?.some(e=>e.junction!==ring)) outlets.add(to);
            }
            if (outlets.size>1) certain=false;
            for (const to of outlets) {
                if (!seen.has(to) && k<end-1) previous=arc;
                seen.add(to);
            }
        }
        const target=exit.outlet??exit.b;
        const id=ring+'/'+target;
        const number=certain && seen.has(target) ? seen.size : null;
        if (start) turns.set(start,{kind:'circle',ring,id:'enter/'+id,number});
        turns.set(end,{kind:'exit',ring,id:'exit/'+id,branch:exit.a,
            limit:previous ? Math.max(2,arc-previous-2) : Infinity});
        i=end-1;
    }
    return {turns,skip};
}

export function cue(turn,cues,tr) {
    if (turn.kind!=='circle' || !turn.number) return cues[turn.kind];
    const n=turn.number;
    const ru=['','первый','второй','третий','четвёртый','пятый','шестой','седьмой','восьмой'][n];
    const en=['','first','second','third','fourth','fifth','sixth','seventh','eighth'][n];
    return ['⟳',tr(ru?'На кольце сверните на '+ru+' съезд':'На кольце выберите съезд номер '+n,
        en?'At the roundabout, take the '+en+' exit':'At the roundabout, take exit number '+n)];
}

// RouteProbe measures physical metres. Keep these for manoeuvre timing.
// Its v3 graph has no scale zones, so approximate cities around depots.
export function itinerary(path,net,stops) {
    const distance=[0], kilometres=[0], minutes=[0], events=[];
    const depots=net.depots.map(d=>net.nodes.get(d.ids[0]));
    const direction=e=>{
        const a=net.nodes.get(e.a), b=net.nodes.get(e.b);
        return Math.atan2(b[1]-a[1],b[0]-a[0]);
    };
    const {turns,skip}=circles(path,net);
    let stop=0;
    for (const [i,e] of path.entries()) {
        const [x,y]=net.nodes.get(e.a);
        const scale=depots.some(([a,b])=>(x-a)**2+(y-b)**2<800**2)?3:19;
        distance.push(distance[i]+e.metres);
        kilometres.push(kilometres[i]+e.metres*scale/1000);
        minutes.push(minutes[i]+e.seconds*scale/60);
        const add=kind=>events.push({kind,index:i,at:distance[i],id:e.a+'/'+e.b+'/'+kind});
        if (stops[stop]===e.a) {
            while (stops[stop]===e.a) stop++;
            if (i) add('stop');
            continue;
        }
        if (turns.has(i)) events.push({...turns.get(i),index:i,at:distance[i]});
        if (!i || skip.has(i)) continue;
        const before=path[i-1];
        const prefab=e.source>=net.roadCount;
        const exits=net.adj.get(e.a).filter(edge=>edge.source!==before.source);
        if (!prefab && (before.source>=net.roadCount || exits.length<2)) continue;
        const delta=direction(prefab && path[i+1] || e)-direction(before);
        const angle=Math.atan2(Math.sin(delta),Math.cos(delta))*180/Math.PI;
        const degrees=Math.abs(angle);
        if (degrees>=155) add('reverse');
        else if (degrees>=38) add(angle>0?'right':'left');
        else if (degrees>=12 && exits.length>1) add(angle>0?'bearRight':'bearLeft');
    }
    events.push({kind:'arrive',index:path.length,at:distance.at(-1),id:'end/'+stops.at(-1)});
    return (index=0,fraction=0)=>{
        const remaining=a=>a.at(-1)-a[index]-fraction*((a[index+1]??a[index])-a[index]);
        const travelled=distance.at(-1)-remaining(distance);
        const next=events.findIndex(e=>e.index>index || e.kind==='arrive');
        return {km:remaining(kilometres),minutes:remaining(minutes),
            turn:events[next],after:events[next+1],metres:Math.max(0,events[next].at-travelled)};
    };
}

export function estimate(minutes,clock,tr) {
    const total=Math.max(0,Math.round(minutes));
    if (!Number.isFinite(clock)) return Math.floor(total/60)+tr(' ч ',' h ')+total%60+tr(' мин',' min');
    const end=clock+total, days=Math.floor(end/1440);
    const pad=n=>String(n).padStart(2,'0');
    return tr('Прибытие ','ETA ')+pad(Math.floor(end/60)%24)+':'+pad(end%60)+(days?' (+'+days+')':'');
}

export function instructions(tr) {
    return {
        circle:['⟳',tr('Впереди кольцо','Roundabout ahead')],
        exit:['↗',tr('Съезжайте с кольца','Exit the roundabout')],
        right:['↱',tr('Поверните направо','Turn right')],
        left:['↰',tr('Поверните налево','Turn left')],
        reverse:['↶',tr('Развернитесь','Make a U-turn')],
        bearRight:['↗',tr('Держитесь правее','Keep right')],
        bearLeft:['↖',tr('Держитесь левее','Keep left')],
        stop:['●',tr('Остановка','Stop ahead')],
        arrive:['⚑',tr('Место назначения','Destination ahead')]
    };
}
