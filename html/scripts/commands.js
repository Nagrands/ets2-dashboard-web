'use strict';

function startCommands() {
    const classic = document.querySelector('.k-buttons');
    const modern = document.querySelector('#switches');
    const amber = document.querySelector('#amber');
    const box = classic || modern;
    const newClient = () => Array.from(crypto.getRandomValues(new Uint32Array(4))).join('-');
    let client = newClient();
    const labels = {
        parkbrake:tr('Ручник','Park brake'),engine:tr('Двигатель','Engine'),startstop:tr('Зажигание','Ignition'),
        turnleft:tr('Левый поворотник','Left indicator'),turnright:tr('Правый поворотник','Right indicator'),
        hazard:tr('Аварийка','Hazards'),trailer:tr('Прицеп','Trailer'),ok:'OK',
        wiperup:tr('Дворники +','Wipers +'),wiperdown:tr('Дворники −','Wipers −')
    };
    const templates = new Map();
    if (classic) for (const group of classic.children) {
        for (const el of group.querySelectorAll('[data-action],#k-startstop'))
            templates.set(el.dataset.action || 'startstop',group.cloneNode(true));
    }
    const names = new Map();
    const notice = document.createElement('div');
    notice.className = 'command-notice';
    notice.hidden = true;
    document.body.append(notice);
    let revision = 0, page = 0, count = 1, queue = Promise.resolve(), pending = false;
    let states = {}, received = 0, timeout, generation = 0;
    const label = a => a.title || (Object.hasOwn(labels,a.name) ? labels[a.name] : a.description || a.name);
    const mark = (el,a) => {
        el.dataset.command = a.name;
        el.title = label(a);
        el.ariaLabel = label(a);
        el.classList.add('command-key');
    };

    function render() {
        for (const el of document.querySelectorAll('#advisor [data-signal]')) {
            const action = names.get(el.dataset.signal);
            el.disabled = !action;
            if (action) mark(el,action);
            else el.removeAttribute('data-command');
        }
        if (!box) return;
        const buttons = [];
        const actions = [...names.values()];
        const combined = names.get('startstop')?.mode==='PRESS' && names.get('engine')?.mode==='PRESS'
            && !names.get('engine').title && !names.get('engine').icon;
        const pair = actions.filter(a => ['wiperup','wiperdown'].includes(a.name));
        for (const a of actions) {
            const id = a.name;
            if (combined && id==='engine') continue;
            if (classic && pair.includes(a) && pair[0] !== a) continue;
            const template = templates.get(id);
            if (template) {
                const group = template.cloneNode(true);
                if (pair.includes(a)) {
                    for (const el of group.querySelectorAll('[data-action]')) {
                        const item = names.get(el.dataset.action);
                        if (!item) { el.remove(); continue; }
                        mark(el,item);
                        if (pair.length===1) el.style.height='100%';
                        if (item.icon) el.textContent = item.icon;
                    }
                } else {
                    const el = group.querySelector('[data-action],#k-startstop');
                    mark(el,a);
                    if (a.icon) {
                        const face = el.querySelector('.k-ss-text,.k-pb-icon,.k-tr-icon,span,svg');
                        if (face) face.replaceWith(document.createTextNode(a.icon));
                    }
                }
                const caption = group.querySelector('.k-label');
                caption.textContent = pair.includes(a) ? pair.length===2 && !pair.some(item=>item.title) ? tr('Дворники','Wipers') : pair.map(label).join(' / ') : label(a);
                caption.title = caption.textContent;
                const key = document.createElement('span');
                key.textContent = [a.modifiers&1?'Ctrl':'',a.modifiers&2?'Shift':'',a.modifiers&4?'Alt':'',a.key].filter(Boolean).join('+');
                if (pair.includes(a)) key.textContent=pair.map(item=>item.key).join(' / ');
                caption.append(key);
                buttons.push(group);
            } else {
                const el = document.createElement('button');
                mark(el,a);
                if (Object.hasOwn(labels,id)) el.id = 'k-'+id;
                const icon = document.createElement('b');
                icon.textContent = a.icon || ({engine:'⚙',startstop:'⏻',parkbrake:'Ⓟ',hazard:'△',trailer:'⇄',ok:'✓',wiperup:'+',wiperdown:'−'})[id] || '●';
                el.append(icon,document.createTextNode(label(a)));
                buttons.push(el);
            }
        }
        if (combined) {
            const start = buttons.find(el=>el.id==='k-startstop' || el.querySelector('#k-startstop'));
            const key = start?.querySelector('.k-label span,b');
            if (key) key.textContent=classic ? names.get('startstop').key+tr(' · удерж. ',' · hold ')+names.get('engine').key
                : tr('Удерживать · мотор','Hold · engine');
        }
        const size = classic ? 6 : 8;
        count = Math.max(1,Math.ceil(buttons.length/size));
        page = Math.min(page,count-1);
        box.replaceChildren(...buttons.slice(page*size,(page+1)*size));
        box.dataset.combined=String(combined);
        box.classList.add('command-grid');
        Cluster.keys.state = {};
        let pager = document.querySelector('#command-pages');
        if (!pager) {
            pager = document.createElement('div');
            pager.id = 'command-pages';
            box.after(pager);
        }
        pager.replaceChildren();
        pager.hidden = count===1;
        if (count>1) for (let i=0;i<count;i++) {
            const b = document.createElement('button');
            b.textContent = i===page?'●':'○';
            b.ariaLabel = tr('Страница ','Page ')+(i+1);
            b.onclick = e => { e.stopPropagation(); page=i; render(); };
            pager.append(b);
        }
        controlTab.hidden = !buttons.length;
        document.documentElement.classList.toggle('no-commands',!buttons.length);
        document.dispatchEvent(new Event('controlsvisibilitychange'));
        paint();
    }

    function paint() {
        for (const el of document.querySelectorAll('[data-command]')) {
            const id = el.dataset.command, a = names.get(id);
            const left = Object.hasOwn(states,id) ? states[id] : null;
            el.classList.toggle('command-active',left!==null);
            let timer = el.querySelector('.command-time');
            if (a?.mode!=='TIMER' || left===null) { timer?.remove(); continue; }
            if (!timer) {
                timer = document.createElement('span');
                timer.className='command-time';
                el.append(timer);
            }
            const ms = Math.max(0,left-(performance.now()-received));
            timer.textContent = (ms/1000).toFixed(1)+tr(' с',' s');
            timer.style.setProperty('--remaining',100*ms/a.duration+'%');
        }
    }

    function warn(message,el) {
        if (el) Cluster.keys.flash($(el),'error');
        notice.textContent=message;
        notice.hidden=false;
        clearTimeout(timeout);
        timeout=setTimeout(()=>notice.hidden=true,1700);
    }

    function request(op,id,el) {
        const epoch = generation;
        const sent = revision;
        queue = queue.then(async () => {
            if (epoch!==generation) return;
            const controller = new AbortController();
            const limit = setTimeout(()=>controller.abort(),1500);
            try {
                const r = await fetch('/api/controls',{method:'POST',headers:{'X-Dashboard':'1','Content-Type':'application/json'},
                    body:JSON.stringify({client,op,id,revision:sent}),signal:controller.signal});
                if (!r.ok) {
                    if (op!=='sync') throw new Error('Rejected');
                    return;
                }
                const data = await r.json();
                if (epoch!==generation || !data.revision) return;
                states=data.active;
                received=performance.now();
                if (data.actions && data.revision!==revision) {
                    for (const t of touches.values()) {
                        clearTimeout(t.delay);
                        if (t.held) request('up',t.id,t.el);
                    }
                    touches.clear();
                    revision=data.revision;
                    names.clear();
                    for (const a of data.actions) names.set(a.name,a);
                    if (amber) Amber.syncCommands(data.actions,label,mark);
                    else render();
                }
                paint();
                if (op==='down' && !data.error && (id==='wiperup'||id==='wiperdown')) {
                    const k=Cluster.keys;
                    k.currentWiperSpeedZeroIsOff=Math.max(0,Math.min(k.wiperSpeedCount,
                        k.currentWiperSpeedZeroIsOff+(id==='wiperup'?1:-1)));
                    k.lastWiperPress=Date.now();
                }
                if (data.error) warn(data.error==='busy'?tr('Конфликт клавиш','Key conflict'):
                    tr('Команда недоступна','Command unavailable'),el);
            } finally { clearTimeout(limit); }
        }).catch(() => {
            if (op!=='sync') warn(tr('Нет связи','Connection lost'),el);
            if (op==='up' || op==='down') leave();
        });
        return queue;
    }

    const touches = new Map();
    function finish(e,cancel) {
        const t = touches.get(e.pointerId);
        if (!t) return;
        touches.delete(e.pointerId);
        clearTimeout(t.delay);
        const dx=e.clientX-t.x;
        if (t.held) request('up',t.id,t.el);
        else if (!cancel && !t.fired && Math.abs(dx)>40 && box && count>1) {
            page=Math.max(0,Math.min(count-1,page+(dx<0?1:-1)));
            render();
        } else if (!cancel && !t.moved && !t.fired && t.el.isConnected) {
            request('down',t.id,t.el);
            if (names.get(t.id)?.mode==='HOLD') request('up',t.id,t.el);
        }
    }
    document.addEventListener('pointerdown',e=>{
        const el=e.target.closest('[data-command]');
        if (!el || el.disabled || e.button!==0) return;
        e.stopImmediatePropagation();
        const id=el.dataset.command;
        const t={id,el,x:e.clientX,y:e.clientY};
        touches.set(e.pointerId,t);
        el.setPointerCapture(e.pointerId);
        if (id==='startstop' && box?.dataset.combined==='true') t.delay=setTimeout(()=>{
            if (!t.moved && el.isConnected) { t.fired=true; request('down','engine',el); }
        },700);
        if (names.get(id)?.mode==='HOLD') t.delay=setTimeout(()=>{
            if (!t.moved && el.isConnected) { t.held=true; request('down',id,el); }
        },150);
    },true);
    document.addEventListener('pointermove',e=>{
        const t=touches.get(e.pointerId);
        if (t && Math.hypot(e.clientX-t.x,e.clientY-t.y)>10) t.moved=true;
    },true);
    document.addEventListener('pointerup',e=>finish(e,false),true);
    for (const type of ['pointercancel','lostpointercapture']) document.addEventListener(type,e=>finish(e,true),true);
    document.addEventListener('click',e=>{
        const el=e.target.closest('[data-command]');
        if (!el) return;
        e.stopImmediatePropagation();
        if (!e.detail && !el.disabled) {
            request('down',el.dataset.command,el);
            if (names.get(el.dataset.command)?.mode==='HOLD') request('up',el.dataset.command,el);
        }
    },true);
    function leave() {
        generation++;
        const previous=client;
        client=newClient();
        for (const t of touches.values()) clearTimeout(t.delay);
        touches.clear();
        fetch('/api/controls',{method:'POST',keepalive:true,headers:{'X-Dashboard':'1','Content-Type':'application/json'},
            body:JSON.stringify({op:'leave',client:previous})}).catch(()=>{});
    }
    function sync() {
        if (!pending && !document.hidden) {
            pending=true;
            request('sync').finally(()=>pending=false);
        }
    }
    window.addEventListener('pagehide',leave);
    document.addEventListener('visibilitychange',()=>document.hidden?leave():sync());
    setInterval(sync,500);
    setInterval(()=>{ if (Object.keys(states).length) paint(); },100);
    sync();
}
