// RouteProbe measures physical metres. Keep these for manoeuvre timing.
// Its v3 graph has no scale zones, so approximate cities around depots.
export function itinerary(path,net,stops) {
    const distance=[0], kilometres=[0], minutes=[0], events=[];
    const depots=net.depots.map(d=>net.nodes.get(d.ids[0]));
    const direction=e=>{
        const a=net.nodes.get(e.a), b=net.nodes.get(e.b);
        return Math.atan2(b[1]-a[1],b[0]-a[0]);
    };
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
        if (!i) continue;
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
        right:['↱',tr('Поверните направо','Turn right')],
        left:['↰',tr('Поверните налево','Turn left')],
        reverse:['↶',tr('Развернитесь','Make a U-turn')],
        bearRight:['↗',tr('Держитесь правее','Keep right')],
        bearLeft:['↖',tr('Держитесь левее','Keep left')],
        stop:['●',tr('Остановка','Stop ahead')],
        arrive:['⚑',tr('Место назначения','Destination ahead')]
    };
}
