(() => {
    'use strict';
    const dashboard = Funbit.Ets.Telemetry.Dashboard.prototype;
    const ctx = new Cluster.Ctx({});
    const {instrument,warnings,icon,text} = Amber.instruments(ctx);
    const root = document.querySelector('#amber');
    const grid = root.querySelector('#grid');
    const bar = root.querySelector('#alert-bar');
    const sheet = root.querySelector('dialog');
    const clock = root.querySelector('time');
    const viewport = root.querySelector('#viewport');
    const editor = Amber.editor(root,rebuild);
    let renderers = [], latest, speedVisible = false, previousAlert = '', expanded = false;

    const observer = new IntersectionObserver(entries => {
        for (const entry of entries) {
            if (entry.target.isConnected) speedVisible = entry.intersectionRatio >= .75;
        }
    }, {root:viewport,threshold:.75});

    let screen = 0, entries = [];
    function rebuild(items,editing,selected,styles,reset) {
        entries = items;
        if (reset) screen = 0;
        observer.disconnect();
        speedVisible = false;
        grid.replaceChildren();
        root.classList.toggle('separate-range',items.some(([id]) => id === 'range'));
        renderers = items.map(([id,size]) => {
            const action = !Object.hasOwn(Amber.labels,id);
            const missing = action && !Object.hasOwn(Amber.commands,id);
            const style = styles?.[id] || {};
            const el = document.createElement(editing || action ? 'button' : 'article');
            el.dataset.id = id;
            el.dataset.size = size;
            el.className = 'widget' + (selected === id ? ' selected' : '');
            el.ariaLabel = missing ? id : Amber.commands[id] || Amber.labels[id];
            el.dataset.view = style.view || 'default';
            if (/^#[0-9a-f]{6}$/i.test(style.color)) el.style.setProperty('--gold',style.color);
            const [columns,rows] = Amber.sizes[size];
            el.style.gridColumn = 'span ' + columns;
            el.style.gridRow = 'span ' + rows;
            const update = missing ? () => {} : instrument(el,id,size);
            if (missing) {
                el.textContent = id + ' · ' + tr('Недоступно','Unavailable');
                el.classList.add('missing');
                el.disabled = !editing;
            }
            if (editing) editor.bind(el,id);
            else if (action && !missing) {
                Amber.bindCommand?.(el,id);
                el.disabled = true;
                let origin, moved;
                el.onpointerdown = e => {
                    moved = false;
                    origin = [e.clientX,e.clientY];
                };
                el.onpointermove = e => {
                    if (origin && Math.hypot(e.clientX-origin[0], e.clientY-origin[1]) > 10) moved = true;
                };
                el.onpointercancel = () => { moved = true; origin = null; };
                el.onclick = e => {
                    origin = null;
                    if ((!e.detail || !moved) && !editor.editing() && latest?.game.connected && el.isConnected)
                        Cluster.keys.press(id,$(el));
                };
            }
            grid.append(el);
            if (id === 'speed') observer.observe(el);
            return data => {
                if (action && !missing && !editing && el.disabled !== !data.game.connected) el.disabled = !data.game.connected;
                update(data);
            };
        });
        if (!items.length) grid.textContent = tr('Пустая страница. Добавьте виджет.','Empty page. Add a widget.');
        if (latest) paint(latest);
        fit();
    }

    const resize = new ResizeObserver(fit);
    const flip = document.createElement('button');
    flip.id = 'screen';
    root.querySelector('header').insertBefore(flip,root.querySelector('#edit'));
    flip.onclick = () => { screen++; fit(); };
    function fit() {
        const editing = editor.editing();
        const {cols,screens} = Amber.pack(entries,viewport.clientWidth,viewport.clientHeight);
        const selected = grid.querySelector('.selected');
        if (editing && selected && !selected.hidden) {
            const target = screens.findIndex(list => list.some(slot => slot.id===selected.dataset.id));
            if (target>=0 && selected.dataset.placed!=='yes') screen=target;
        }
        screen %= screens.length;
        flip.hidden = screens.length===1;
        flip.textContent = (screen+1)+'/'+screens.length+' ›';
        flip.ariaLabel = tr('Следующий экран','Next screen')+' '+flip.textContent;
        const slots = new Map(screens[screen].map(slot => [slot.id,slot]));
        let rows = 1;
        for (const el of grid.children) {
            const slot = slots.get(el.dataset.id);
            el.hidden = !slot;
            el.dataset.placed='yes';
            if (!slot) continue;
            el.style.gridColumn = (slot.x+1)+' / span '+slot.w;
            el.style.gridRow = (slot.y+1)+' / span '+slot.h;
            rows = Math.max(rows,slot.y+slot.h);
        }
        grid.style.setProperty('--cols',cols);
        grid.style.setProperty('--row',Math.max(1,Math.floor((viewport.clientHeight+6)/rows)-6)+'px');
    }
    function renderWarnings() {
        const list = warnings(latest,editor.muted(),speedVisible);
        const key = JSON.stringify(list) + !!editor.compact();
        if (key === previousAlert) return;
        previousAlert = key;
        bar.hidden = !list.length;
        if (!list.length) {
            if (expanded) sheet.close();
            return;
        }
        const first = list[0];
        bar.classList.toggle('critical',first.critical);
        if (bar.dataset.id !== first.id) {
            bar.dataset.id = first.id;
            bar.innerHTML = icon(first.id) + '<span></span><b></b><small></small>';
        }
        bar.children[1].hidden=!!editor.compact();
        bar.ariaLabel=first.label+' '+first.value;
        text(bar.children[1],first.label);
        text(bar.children[2],first.value);
        text(bar.children[3],list.length > 1 ? '+' + (list.length-1) : '');
        if (expanded) {
            editor.section.replaceChildren();
            for (const alert of list) {
                const row = document.createElement('p');
                row.classList.toggle('critical',alert.critical);
                row.textContent = alert.label + ' · ' + alert.value;
                editor.section.append(row);
            }
        }
    }
    bar.onclick = () => {
        expanded = true;
        previousAlert = '';
        editor.open(tr('Предупреждения','Warnings'));
        renderWarnings();
    };
    sheet.addEventListener('close',() => { expanded = false; });
    dashboard.initialize = () => {
        editor.refresh();
        resize.observe(viewport);
        Cluster.keys.ping();
        setInterval(Cluster.keys.ping,5000);
    };
    dashboard.filter = data => {
        Cluster.filter(ctx,data);
        const x = data.derived, t = data.truck;
        const minutes = Cluster.gameDateToTotalMinutes(data.game.time);
        const travel = Cluster.gameDateToTotalMinutes(data.navigation?.estimatedTime);
        if (minutes != null && travel != null && data.navigation.estimatedDistance > 0) {
            const arrival = minutes%1440 + travel;
            x.arrival = Cluster.minutesToHM(arrival%1440).padStart(5,'0') +
                (arrival >= 1440 ? ' (+' + Math.floor(arrival/1440) + ')' : '');
        }
        x.progress = Amber.progress(data);
        x.limit = Math.round((data.navigation?.speedLimit || 0) * ctx.kmToCurrentUnit);
        x.speed = Math.round(ctx.speed(t));
        const hz = Cluster.hazard(data);
        x.hazard = hz.active;
        x.flash = hz.lit;
        Cluster.keys.syncButtonLightsWithGame(data);
        return data;
    };
    function paint(data) {
        data.derived.warnSpeed = !editor.muted().includes('speed');
        text(clock,data.derived.clock);
        for (const render of renderers) render(data);
    }
    dashboard.render = data => {
        latest = data;
        paint(data);
        renderWarnings();
    };
})();
