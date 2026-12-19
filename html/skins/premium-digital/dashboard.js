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

    function rebuild(items,editing,selected) {
        observer.disconnect();
        speedVisible = false;
        grid.replaceChildren();
        root.classList.toggle('separate-range',items.some(([id]) => id === 'range'));
        renderers = items.map(([id,size]) => {
            const action = Amber.commands[id];
            const el = document.createElement(editing || action ? 'button' : 'article');
            el.dataset.id = id;
            el.dataset.size = size;
            el.className = 'widget' + (selected === id ? ' selected' : '');
            el.ariaLabel = action || Amber.labels[id];
            const [columns,rows] = Amber.sizes[size];
            el.style.gridColumn = 'span ' + columns;
            el.style.gridRow = 'span ' + rows;
            const update = instrument(el,id,size);
            if (editing) editor.bind(el,id);
            else if (action) {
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
                if (action && !editing && el.disabled !== !data.game.connected) el.disabled = !data.game.connected;
                update(data);
            };
        });
        if (!items.length) grid.textContent = tr('Пустая страница. Добавьте виджет.','Empty page. Add a widget.');
        if (latest) paint(latest);
        fit();
    }

    // Fit whole rows where possible, then allow vertical scrolling at a readable minimum.
    const resize = new ResizeObserver(fit);
    function fit() {
        const columns = viewport.clientWidth >= 700 ? 8 : 4;
        const height = viewport.clientHeight;
        let row = 0, col = 0;
        const used = [];
        for (const tile of grid.children) {
            const [width,depth] = Amber.sizes[tile.dataset.size];
            while (col + width > columns || used.slice(col,col+width).some(end => end > row)) {
                if (++col >= columns) { col = 0; row++; }
            }
            for (let i=0; i<width; ++i) used[col+i] = row + depth;
            col += width;
        }
        const rows = Math.max(1,...used);
        grid.style.setProperty('--cols',columns);
        grid.style.setProperty('--row',Math.max(52,Math.min(190,Math.floor((height+6)/rows)-6)) + 'px');
    }
    function renderWarnings() {
        const list = warnings(latest,editor.muted(),speedVisible);
        const key = JSON.stringify(list);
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
