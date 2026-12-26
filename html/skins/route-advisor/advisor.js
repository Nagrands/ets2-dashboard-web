import {fastest,routePosition,roadLookup,routeTracker} from './path.js';
import {cue,itinerary,estimate,instructions} from './guidance.js';
import {navigationVoice} from './voice.js';
import {mapView} from './map.js';

const title = name => name.replaceAll('_',' ').replace(/\b[a-z]/g,c=>c.toUpperCase());
const originalName = d => title(d.city)+' · '+title(d.company);
function parse(data,lang) {
    if (data.format!==3 || !data.edges?.length) throw Error('format');
    const nodes=new Map(data.nodes), adj=new Map(),vertices=new Set(),labels=new Map(),names=new Map();
    for (const edge of data.edges) {
        delete edge.points;
        delete edge.span;
        if (!(edge.metres>0 && Number.isFinite(edge.metres) && edge.seconds>0 && Number.isFinite(edge.seconds))) throw Error('weight');
        if (!adj.has(edge.a)) adj.set(edge.a,[]);
        adj.get(edge.a).push(edge);
        vertices.add(edge.a);vertices.add(edge.b);
    }
    for (const id of vertices) {
        if (!/^[a-f0-9]{1,16}$/.test(id) || nodes.get(id)?.length!==3 ||
            !nodes.get(id).every(Number.isFinite)) throw Error('vertex');
    }
    const depots=data.depots.filter(d=>d.ids.length && d.ids.every(k=>vertices.has(k)));
    const display=(entry,live,id)=>{
        for (const value of [entry?.[lang],live,entry?.original])
            if (typeof value==='string' && value.trim() && !value.startsWith('@@')) return value;
        return title(id);
    };
    function rename(order={}) {
        labels.clear();
        for (const d of depots) {
            const city=display(data.names?.cities?.[d.city],
                d.city===order.destinationCityId && order.destinationCity,d.city);
            const company=display(data.names?.companies?.[d.company],
                d.company===order.destinationCompanyId && order.destinationCompany,d.company);
            labels.set(city,nodes.get(d.ids[0]));
            d.caption=city+' · '+company;
            for (const k of d.ids) names.set(k,d.caption);
        }
    }
    rename();
    return {rename,nearby:roadLookup(data.edges,nodes),roadCount:data.roads?.length??Infinity,nodes,adj,vertices,labels,names,depots,edges:data.edges,sample:data.sample};
}

export function mount(tr,prefs,host) {
    const root=document.querySelector('#advisor'), $=s=>root.querySelector(s);
    const dialog=$('dialog'), search=$('dialog input'), footer=$('footer');
    const signals=[...root.querySelectorAll('[data-signal]')];
    const captions=[tr('Левый поворотник','Left indicator'),tr('Аварийка','Hazards'),tr('Правый поворотник','Right indicator')];
    signals.forEach((el,i)=>el.ariaLabel=captions[i]);
    const menuButton=$('#signal-menu');
    menuButton.title=menuButton.ariaLabel=tr('Поворотники и аварийка','Turn signals and hazards');
    const lamps=$('#lamps');
    const icons=[...lamps.children];
    icons.forEach((icon,i)=>icon.setAttribute('aria-label',captions[i]));
    let hazardUntil=0;
    function indicators(connected,t) {
        const left=connected && !!t.blinkerLeftActive, right=connected && !!t.blinkerRightActive;
        const now=performance.now();
        if (!connected || left || right) hazardUntil=0;
        else if (t.blinkerLeftOn && t.blinkerRightOn) hazardUntil=now+1200;
        const hazard=(left && right) || now<hazardUntil;
        const active=[left || hazard,hazard,right || hazard];
        const lit=[t.blinkerLeftOn,t.blinkerLeftOn && t.blinkerRightOn,t.blinkerRightOn];
        if (lamps.hidden===active.some(Boolean)) lamps.hidden=!lamps.hidden;
        icons.forEach((icon,i)=>{
            if (icon.hasAttribute('hidden')===active[i]) icon.toggleAttribute('hidden',!active[i]);
            icon.classList.toggle('lit',active[i] && !!lit[i]);
            if (signals[i].getAttribute('aria-pressed')!==String(active[i]))
                signals[i].setAttribute('aria-pressed',String(active[i]));
        });
    }
    const headers={'X-Dashboard':'1'};
    let net, online=false, revision=-1, stops=[], start, point, current, job='', light=false;
    let lastFailure='', mapVersion=null, mapState='', delivery=false, finished=false;
    let manual=false, request=0, toast, pending=false, lastCheck=0, offSince=0;
    const map=mapView($('canvas'),id=>id ? choose(id) : note(tr('Выберите точку ближе к дороге','Choose a point closer to a road')));
    const name=id=>net.names.get(id) || tr('Точка на карте','Map point');
    function note(value) {
        clearTimeout(toast);
        $('output').hidden=false;
        $('output').textContent=value;
        toast=setTimeout(()=>$('output').hidden=true,4200);
    }
    const voice=navigationVoice($,tr,prefs,note,host), cues=instructions(tr);
    let clock, paused=true, match, lastUpdate=0;
    function guide() {
        const panel=$('#turn');
        panel.hidden=!point || !match || !current?.progress;
        if (!current?.progress) return;
        const {turn,after,metres,km,minutes}=current.progress(current.offset+(match?.index||0),match?.fraction);
        const summary=(stops.length>1?tr('Остановки ','Stops ')+(stops.length-1)+' · ':'')+
            '≈ '+km.toFixed(1).replace('.',tr(',','.'))+tr(' км',' km')+' · '+estimate(minutes,clock,tr);
        if ($('footer span').textContent!==summary) $('footer span').textContent=summary;
        if (panel.hidden) { if (paused) voice.cancel(); return; }
        const [arrow,label]=cue(turn,cues,tr);
        const distance=metres>=1000?(metres/1000).toFixed(1).replace('.',tr(',','.'))+tr(' км',' km'):
            Math.round(metres)+tr(' м',' m');
        for (const [selector,text] of [['b',arrow],['strong',distance],['span',label],
            ['small',after?tr('Затем ','Then ')+cue(after,cues,tr).join(' '):'']]) {
            const field=panel.querySelector(selector);
            if (field.textContent!==text) field.textContent=text;
        }
        if (paused) voice.cancel();
        else voice.prompt({turn,metres},label,point[4]);
    }
    function button(id,label,action) {
        $(id).title=label;
        $(id).setAttribute('aria-label',label);
        $(id).onclick=action;
    }
    function theme(value) {
        light=value;
        map.theme(light);
        root.classList.toggle('day',light);
    }
    let mode=prefs.read('gps.theme') || 'auto';
    let tilt=prefs.read('gps.tilt')==='true';
    function perspective() {
        map.tilt(tilt);
        $('#tilt').textContent=tilt?'2D':'3D';
    }
    perspective(); theme(mode==='light');
    button('#theme',tr('Тема','Theme'),()=>{
        mode=mode==='auto'?'light':mode==='light'?'dark':'auto';
        prefs.save('gps.theme',mode);
        if (mode!=='auto') theme(mode==='light');
        else note(tr('Тема по времени игры','Theme follows game time'));
    });
    button('#plus',tr('Приблизить','Zoom in'),()=>map.scale(1.6));
    button('#minus',tr('Отдалить','Zoom out'),()=>map.scale(.625));
    button('#tilt',tr('Перспектива','Perspective'),()=>{
        tilt=!tilt; prefs.save('gps.tilt',String(tilt)); perspective();
    });
    button('#fit',tr('Весь маршрут','Fit route'),map.fit);
    button('#locate',tr('К грузовику','Follow truck'),()=>point?map.follow():note(tr('Нет связи с грузовиком','Truck offline')));
    button('#clear',tr('Снять маршрут','Clear route'),()=>save([]));
    const input=$('#open-map input');
    $('#open-map').title=tr('Открыть файл сети','Open network file');
    $('#welcome h2').textContent=tr('Откройте карту ETS2','Open your ETS2 map');
    $('#welcome p').textContent=tr('Выберите network.local.json из папки проверки RouteProbe 3.','Choose network.local.json from the RouteProbe 3 results folder.');
    $('#welcome button').textContent=tr('Выбрать файл','Choose file');
    $('#welcome button').onclick=()=>input.click();
    function welcome() { $('#welcome').hidden=false; }
    function menu(rows) {
        $('dialog section').replaceChildren(...rows.map(([text,action])=>{
            const b=document.createElement('button');
            b.textContent=text;
            b.onclick=()=>{dialog.close();action();};
            return b;
        }));
        if (!dialog.open) dialog.showModal();
    }
    $('dialog button').onclick=()=>dialog.close();
    function choose(id) {
        search.hidden=true;
        const rows=[[tr('Ехать сюда','Go here')+' · '+name(id),()=>save([id])]];
        if (stops.length) rows.push([tr('Добавить остановку','Add stop'),()=>save([...stops.slice(0,-1),id,stops.at(-1)],delivery)]);
        if (!point) rows.push([tr('Начать отсюда','Start here'),()=>{start=id;calculate(true); }]);
        menu(rows);
    }
    const find=tr('Город или компания','City or company');
    $('#find span').textContent=find;
    button('#find',find,()=>{
        if (!net) return input.click();
        search.hidden=false; search.value=''; search.placeholder=find;
        search.oninput(); search.focus();
    });
    search.oninput=()=>{
        const term=search.value.toLowerCase().trim();
        const rows=net.depots.filter(d=>d.caption.toLowerCase().includes(term) || originalName(d).toLowerCase().includes(term))
            .sort((a,b)=>a.city.localeCompare(b.city)).map(d=>[d.caption,()=>choose(d.ids[0])]);
        menu(rows.length?rows:[[tr('Нет совпадений','No matches'),()=>{}]]);
    };
    $('footer div').onclick=()=>{
        if (!stops.length) return;
        search.hidden=true;
        menu(stops.map((id,i)=>[(i+1)+'. '+name(id)+tr(' · Убрать',' · Remove'),()=>save(stops.filter((_,k)=>k!==i),delivery && i!==stops.length-1)]));
    };
    function nearest() {
        if (!point) return start;
        let best=250, found;
        for (const id of net.adj.keys()) {
            const [x,y,z]=net.nodes.get(id);
            if (Math.abs(x-point[0])>best) continue;
            let distance=Math.hypot(x-point[0],y-point[1],(z-point[2])*2);
            if (point[4]>8 && distance<best) {
                // SCS heading is measured in turns counterclockwise from north.
                const direction=point[3]*Math.PI*2;
                const alignment=Math.max(...net.adj.get(id).map(e=>{
                    const [tx,ty]=net.nodes.get(e.b);
                    return -((tx-x)*Math.sin(direction)+(ty-y)*Math.cos(direction))/(Math.hypot(tx-x,ty-y)||1);
                }));
                if (alignment<0) distance-=alignment*55;
            }
            if (distance<best) { best=distance; found=id; }
        }
        return found;
    }
    function locate() {
        match=point && current ? current.track(point,current.path,current.offset,performance.now()) : null;
        if (match) offSince=0;
        map.position(point,match);
        return match;
    }
    function approach() {
        if (!point) return;
        if (point[4]>8) return net.nearby(point);
        if (match && current) return {...match,edge:current.path[match.index]};
        // Use the cab heading to distinguish opposite lanes even at startup.
        return net.nearby([...point.slice(0,4),9]);
    }
    function calculate(fit=false,confirmedRoad=null) {
        const prior=current?.progress?.(current.offset+(match?.index||0),match?.fraction).turn;
        const road=confirmedRoad||approach();
        const approachEdge=road && road.penalty<12 && (road.edge.ring!=null ||
            road.fraction>.02 && road.fraction<.99) ? road.edge : null;
        const from=approachEdge?.b ?? nearest();
        offSince=0;
        current=from && stops.length ? fastest(net.adj,[from],stops.map(k=>[k]),approachEdge,net.nodes) : null;
        // The closest vertex can be ahead of the cab. Retain the approach
        // segment so the line starts at the truck, even on a long straight.
        if (current && approachEdge) current.path.unshift(approachEdge);
        if (!approachEdge && point && current?.path.length && !routePosition(point,current.path,net.nodes)) {
            let approach, best=Infinity;
            for (const edge of net.edges) {
                if (edge.b!==from || edge.source===current.path[0].source) continue;
                const match=routePosition(point,[edge],net.nodes);
                if (!match) continue;
                const [x,y,z]=match.position;
                const distance=Math.hypot(x-point[0],y-point[1],z-point[2]);
                if (distance<best) { best=distance; approach=edge; }
            }
            if (approach) current.path.unshift(approach);
        }
        if (!current) voice.reset();
        if (current) {
            current.progress=itinerary(current.path,net,stops);
            current.offset=0;
            current.track=routeTracker(net.nodes,net.nearby);
        }
        const lines=current?.path.map(e=>e.points||[net.nodes.get(e.a),net.nodes.get(e.b)]) || [];
        map.route(lines,stops.map(k=>net.nodes.get(k)));
        locate();
        if (current && match) {
            const next=current.progress(match.index,match.fraction).turn;
            voice.reconcile(prior,next,next.kind==='exit' ? current.path.slice(match.index,next.index) : [],
                !!confirmedRoad);
        } else voice.cancel();
        if (fit) map.fit();
        footer.hidden=!stops.length;
        $('footer small').textContent=point?tr('ETS2 · В ПУТИ','ETS2 · LIVE'):tr('ОБЗОР МАРШРУТА','ROUTE PREVIEW');
        $('footer strong').textContent=stops.length?name(stops.at(-1)):'';
        guide();
        if (!current) $('footer span').textContent=!from?tr('Нет начальной точки','No starting point'):tr('Путь не найден · Изменить','No path · Edit stops');
    }
    function apply(next,fit) {
        if (next.length>32 || next.some(id=>!net.vertices.has(id))) {
            note(tr('Проверьте версию карты','Check map version')); return;
        }
        if (!next.length || stops.at(-1)!==next.at(-1)) voice.reset();
        stops=next;
        calculate(fit);
    }
    async function sync(next,forDelivery=false) {
        if (!online || pending) return;
        pending=true;
        const token=request;
        try {
            const response=await fetch('/api/route/plan',{headers,...(next?{method:'POST',
                body:JSON.stringify({revision,stops:next,mapVersion,delivery:forDelivery})}:{})});
            if (token!==request) return;
            if (!response.ok && response.status!==409) throw Error();
            const plan=await response.json();
            if (token!==request) return;
            if (mapVersion && plan.mapVersion && mapVersion!==plan.mapVersion) {
                // Release the plan request before the replacement map requests its itinerary.
                pending=false;
                online=false;
                load(serverMap,true);
                return;
            }
            if (mapState!==plan.mapState) {
                mapState=plan.mapState;
                if (mapState==='updating') note(tr('Карта обновляется. Пока используется прежняя версия.',
                    'Updating the map. The previous version is still in use.'));
                if (mapState==='waiting') note(tr('Новая карта откроется после завершения маршрута.',
                    'The new map will open when the route ends.'));
                if (mapState==='unavailable') note(tr('Не удалось обновить карту. Повторим автоматически.',
                    'Map update failed. The server will retry automatically.'));
            }
            const failed=plan.failedDlc?.join(', ') || '';
            if (failed && failed!==lastFailure) note(tr(
                'Не удалось прочитать '+failed+'. Проверьте DLC в Steam. Повторим автоматически.',
                'Could not read '+failed+'. Check the DLC in Steam. The server will retry automatically.'));
            lastFailure=failed;
            if (revision!==plan.revision) {
                delivery=!!plan.delivery;
                revision=plan.revision;
                apply(plan.stops,!point);
            }
            if (response.status===409) note(tr('Маршрут изменён на другом устройстве','Route changed on another device'));
        } catch { note(tr('Нет связи с сервером маршрута','Route server unavailable')); }
        finally { pending=false; }
    }
    function save(next,forDelivery=false) {
        if (next.length>32) return note(tr('До 32 точек','Up to 32 points'));
        manual=next.length>0;
        if (online) return pending?note(tr('Обновление, повторите выбор','Updating, retry selection')):sync(next,forDelivery);
        delivery=forDelivery;
        apply(next,!point);
    }
    async function load(source,shared) {
        const token=++request;
        try {
            const data=await source(token);
            if (token!==request) return;
            const parsed=parse(data,tr('ru','en'));
            net=parsed;
            voice.share(shared);
            online=shared; revision=-1; delivery=false; manual=false;
            if (!shared) { job=''; mapVersion=null; }
            start=net.sample?.[0]?.[0] || net.depots[0]?.ids[0];
            map.load(net);
            $('#welcome').hidden=true;
            const end=net.sample?.at(-1)?.[1];
            apply(!shared && !point && end?[end]:[],true);
            if (online) await sync();
            if (point) { locate(); map.follow(); }
        } catch {
            if (token!==request) return;
            if (!net) welcome();
            if (!shared) note(tr('Нужен файл сети RouteProbe 3','Choose a RouteProbe 3 network file'));
        }
    }
    input.onchange=()=>{
        const file=input.files[0]; input.value='';
        if (file) load(async()=>JSON.parse(await file.text()),false);
    };
    function preparation({stage,processed,total}) {
        const labels={
            checking:tr('Проверяем файлы игры','Checking game files'),
            steam:tr('Ждём завершения обновления Steam','Waiting for Steam to finish updating'),
            settling:tr('Ждём 30 секунд без изменений файлов','Waiting for 30 seconds without file changes'),
            archives:tr('Читаем архивы игры и DLC','Reading game and DLC archives'),
            sectors:tr('Читаем секторы','Reading sectors'),
            links:tr('Соединяем дороги','Connecting roads'),
            assets:tr('Загружаем полосы и развязки','Loading lanes and junctions'),
            routing:tr('Проверяем маршрут','Checking a route'),
            output:tr('Сохраняем карту','Saving map'),
            validating:tr('Проверяем карту','Validating map')
        };
        const bar=$('#welcome progress');
        bar.hidden=false;
        bar.removeAttribute('value');
        let message=labels[stage] || labels.checking;
        bar.setAttribute('aria-label',message);
        if (stage==='sectors' && total>0 && processed>=0 && processed<=total) {
            bar.value=Math.floor(100*processed/total);
            message+=' · '+bar.value+'% · '+processed+' / '+total;
        }
        $('#welcome h2').textContent=tr('Подготовка карты ETS2','Preparing the ETS2 map');
        $('#welcome p').textContent=message;
        welcome();
    }
    async function serverMap(token) {
        while (token===request) {
            let response;
            try { response=await fetch('/api/route/map',{headers}); }
            catch {
                if (token!==request) return;
                if (!net) welcome();
                await new Promise(resolve=>setTimeout(resolve,3000));
                continue;
            }
            if (token!==request) return;
            if (response.status===200) {
                const data=await response.json();
                if (token===request) mapVersion=response.headers.get('X-Map-Version');
                return data;
            }
            if (response.status!==202) {
                $('#welcome progress').hidden=true;
                $('#welcome h2').textContent=response.status===404
                    ? tr('ETS2 не найдена','ETS2 not found')
                    : tr('Карта недоступна','Map unavailable');
                $('#welcome p').textContent=tr(
                    'Проверьте путь к ETS2 и права на запись в папку приложения. Повторим автоматически. Можно выбрать network.local.json.',
                    'Check the ETS2 path and write access to the application folder. Retrying automatically. You can also select network.local.json.');
                if (!net) welcome();
                await new Promise(resolve=>setTimeout(resolve,10000));
                continue;
            }
            const progress=await response.json().catch(()=>({}));
            if (token!==request) return;
            preparation(progress);
            await new Promise(resolve=>setTimeout(resolve,1500));
        }
    }
    if (host) {
        load(serverMap,true);
        setInterval(()=>sync(),2000);
    }
    return data=>{
        const {game,truck,job:order}=data;
        indicators(game.connected && game.gameName!=='ATS',truck);
        const p=truck.placement;
        if (!game.connected || !p || game.gameName==='ATS') {
            if (point) { point=null; match=null; clock=null; voice.reset(); $('#turn').hidden=true; $('footer span').textContent=''; map.position(null);$('#pace').hidden=true;
                $('footer small').textContent=tr('НЕТ СВЯЗИ','OFFLINE'); }
            return;
        }
        if (mode==='auto' && Number.isFinite(data.hour)) {
            const daytime=data.hour>=6 && data.hour<20;
            if (light!==daytime) theme(daytime);
        }
        paused=game.paused;
        clock=data.gpsMinute;
        const first=!point;
        const moved=first || point[0]!==p.x || point[1]!==p.z || point[3]!==p.heading || point[2]!==p.y;
        point=[p.x,p.z,p.y,p.heading,Math.abs(truck.speed)];
        if (!net) return;
        if (net.cityId!==order.destinationCityId || net.companyId!==order.destinationCompanyId ||
            net.cityName!==order.destinationCity || net.companyName!==order.destinationCompany) {
            net.cityId=order.destinationCityId;
            net.companyId=order.destinationCompanyId;
            net.cityName=order.destinationCity;
            net.companyName=order.destinationCompany;
            net.rename(order);
            if (stops.length) $('footer strong').textContent=name(stops.at(-1));
        }
        if (moved) locate();
        $('#pace').hidden=false;
        for (const [selector,value] of [['strong',String(Math.round(point[4]))],
            ['small',tr('км/ч','km/h')],['b',String(data.navigation?.speedLimit || '')]]) {
            const el=$('#pace '+selector);
            if (el.textContent!==value) el.textContent=value;
        }
        if (first) { map.follow(); calculate(); }
        if (performance.now()-lastUpdate>180) { lastUpdate=performance.now(); guide(); }
        const event=data.jobEvent?.jobDelivered || data.jobEvent?.jobCancelled;
        if (delivery && event) finished=true;
        if ((online && revision<0) || pending) return;
        if (finished) {
            if (delivery && stops.length) return save([]);
            finished=false;
        }
        const key=order.destinationCityId && order.destinationCompanyId ?
            order.destinationCityId+'/'+order.destinationCompanyId:'';
        if (!event && job!==key) {
            job=key;
            const matches=net.depots.filter(d=>d.city+'/'+d.company===job);
            if (job && matches.length===1 && !stops.includes(matches[0].ids[0])) {
                const end=matches[0].ids[0];
                if (!manual && !stops.length) save([end],true);
                else {
                    search.hidden=true;
                    menu([[tr('Новый заказ','New job')+' · '+matches[0].caption,()=>save([end],true)],
                        [tr('Сохранить остановки','Keep stops'),()=>save([...stops.slice(0,-1),end],true)],
                        [tr('Оставить маршрут','Keep route'),()=>{}]]);
                }
            } else if (job && matches.length!==1) note(tr('Уточните склад на карте','Select the depot on the map'));
        }
        const now=performance.now();
        if (!stops.length || now-lastCheck<400 || game.paused) return;
        lastCheck=now;
        const [x,y,z]=net.nodes.get(stops[0]);
        if (Math.hypot(x-point[0],y-point[1])<12 && Math.abs(z-point[2])<4) {
            if (stops.length>1) return save(stops.slice(1),delivery);
            if (!delivery && online) return save([]);
            current=null;
            $('#turn').hidden=true;
            voice.cancel();
            map.route([], [net.nodes.get(stops[0])]);
            $('footer span').textContent=tr('Рядом с целью','Near destination');
            return;
        }
        locate();
        // Confirm forward motion past the planned fork before starting another
        // lap. Waiting for the general off-route timeout can miss a small circle.
        if (current && point[4]>3) {
            const turn=current.progress(current.offset+(match?.index||0),match?.fraction).turn;
            if (turn.kind==='exit') {
                const road=net.nearby(point);
                if (road && road.edge.ring===turn.ring && road.edge.a===turn.branch &&
                    road.gap<4 && road.fraction*road.edge.metres>5 &&
                    (!match || match.penalty>road.penalty+2)) {
                    calculate(false,road);
                    return;
                }
            }
        }
        if (match) {
            offSince=0;
            if (match.index>0) {
                current.offset+=match.index;
                current.path.splice(0,match.index);
                map.route(current.path.map(e=>e.points||[net.nodes.get(e.a),net.nodes.get(e.b)]),
                    stops.map(id=>net.nodes.get(id)));
                locate();
                guide();
            }
            return;
        }
        if (!offSince) offSince=now;
        if (now-offSince>Math.max(2400,6500-point[4]*45)) { calculate(); offSince=0; }
    };
}
