'use strict';

Amber.instruments = function (ctx) {
    const {labels,commands,alerts} = Amber;
    const icons = {
        engine:'M13 6h10M18 6v5M4 15v10M4 20h5M9 12h5l2-2h7l4 5h3v11h-5l-3 3h-8l-3-4H9Z M30 19h3v6h-3',
        hazard:'M18 4L34 31H2Z M18 13L26 26H10Z',
        parkbrake:'M6 6Q-3 18 6 30M30 6Q39 18 30 30M15 24V12h4a4 4 0 0 1 0 8h-4 M30 18a12 12 0 1 1-24 0 12 12 0 1 1 24 0',
        trailer:'M2 12v12h14v-12z M16 20h5v-6h7l6 6v4H16 M10 27a3 3 0 1 1-6 0 3 3 0 1 1 6 0 M31 27a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
        startstop:'M18 3V17M11 7a13 13 0 1 0 14 0',
        ok:'M4 19l9 9L32 8',
        coolant:'M12 20V6a3 3 0 0 1 6 0v14a6 6 0 1 1-6 0 M15 12v12 M22 6h6M22 11h4M22 16h6 M3 32q4-3 8 0t8 0t8 0t6 0'
    };
    const wiper = 'M3 11Q18 1 33 11L27 25Q18 21 9 25Z M18 23L10 12M13 30h10';
    icons.wiperup = wiper + 'M18 25v10';
    icons.wiperdown = wiper;
    function icon(id) {
        return '<svg viewBox="0 0 36 36" aria-hidden="true"><path d="' + (icons[id] || 'M18 4L34 31H2Z M18 14v7M18 25v1') + '"/></svg>';
    }
    const text = (node,value) => {
        if (node.textContent !== value) node.textContent = value;
    };
    const number = (v,unit,digits=0) => Number.isFinite(v) ? v.toFixed(digits) + (unit ? ' ' + unit : '') : '—';
    const temperature = v => number(Number.isFinite(v) ? ctx.temp(v) : null,ctx.u.temp);
    const pressure = v => number(Number.isFinite(v) ? ctx.press(v) : null,ctx.u.press,ctx.mph ? 0 : 1);
    const percent = v => Number.isFinite(v) ? Math.round(v * 100) + '%' : '—';
    const fuel = t => t.fuelCapacity > 0 && Number.isFinite(t.fuel) ? ctx.fuelFrac(t) : null;
    const range = t => Number.isFinite(t.fuel) && t.fuelCapacity > 0 ? ctx.fuelRangeOrNull(t) : null;
    const diff = (speed,limit) => limit > 0 && speed > limit ? '+' + (speed-limit) + ' ' + ctx.u.speed : '';
    const voltage = t => number(t.batteryVoltage,tr('В','V'),1);
    const adblue = t => t.adblueCapacity > 0 ? percent(ctx.adblueFrac(t)) : '—';
    function warnings(data, muted, visible) {
        if (!data?.game.connected) return [];
        const t = data.truck, out = [];
        function add(id,active,value,critical=false,label=alerts[id]) {
            if (active && !muted.includes(id)) out.push({id,label,value,critical});
        }
        add('air',t.airPressureEmergencyOn || t.airPressureWarningOn,pressure(t.airPressure),
            !!t.airPressureEmergencyOn,tr('Низкое давление воздуха','Low air pressure'));
        add('oil',t.oilPressureWarningOn,pressure(t.oilPressure),true);
        add('coolant',t.waterTemperatureWarningOn,temperature(t.waterTemperature),true);
        add('battery',t.batteryVoltageWarningOn,voltage(t));
        const {speed,limit} = data.derived;
        add('speed',!visible && diff(speed,limit),diff(speed,limit),false,
            number(speed,ctx.u.speed) + ' · ' + labels.limit + ' ' + limit);
        add('fuel',t.fuelWarningOn,percent(fuel(t)));
        add('adblue',t.adblueWarningOn,adblue(t));
        return out.sort((a,b) => Number(b.critical) - Number(a.critical));
    }
    function command(el,id) {
        el.classList.add('command');
        el.innerHTML = icon(id) + '<div><b></b><small></small></div>';
        const state = el.querySelector('small');
        text(el.querySelector('b'),commands[id]);
        return data => {
            const t = data.truck;
            const on = {startstop:t.electricOn,engine:t.engineOn,parkbrake:t.parkBrakeOn,
                hazard:data.derived.hazard,trailer:Cluster.trailerAttached(data),
                wiperup:t.wipersOn,wiperdown:t.wipersOn}[id];
            const active = data.game.connected && !!on;
            el.classList.toggle('on',active);
            if (id === 'hazard') el.classList.toggle('lit',data.derived.flash);
            const status = !data.game.connected || on == null ? '' :
                id === 'trailer' ? (active ? tr('Прицеплен','Attached') : tr('Без прицепа','Detached')) :
                active ? tr('Вкл','On') : tr('Выкл','Off');
            text(state,status);
            if (el.getAttribute('aria-label') !== commands[id] + ' ' + status)
                el.setAttribute('aria-label',commands[id] + ' ' + status);
        };
    }
    function scale(el,size) {
        const count = {S:12,M:22,L:28,W:25,XL:48}[size];
        el.innerHTML = '<div class="ticks"></div><small></small>';
        const ticks = el.firstChild;
        for (let i=0; i<count; i++) {
            const bar = document.createElement('i');
            bar.style.height = (55 + i * 45 / count) + '%';
            if (i/count >= .84) bar.className = 'red';
            ticks.append(bar);
        }
        text(el.lastChild,tr('Обороты','RPM'));
        let last = -1;
        return ({truck:t,game}) => {
            const next = game.connected ? Math.round(count * Cluster.clamp((t.engineRpm || 0)/(t.engineRpmMax || 2500),0,1)) : 0;
            if (next === last) return;
            Array.from(ticks.children).forEach((bar,i) => {
                bar.classList.toggle('lit',i < next);
                bar.classList.toggle('tip',i === next-1);
            });
            last = next;
        };
    }
    function instrument(el,id,size) {
        if (commands[id]) return command(el,id);
        if (id === 'scale') return scale(el,size);
        const large = size === 'XL' || size === 'L';
        const full = size === 'XL';
        el.innerHTML = '<small></small><strong></strong><div class="track" hidden><i></i></div><span></span><em></em>';
        const [label,value,track,detail,extra] = el.children;
        text(label,labels[id]);
        const view=el.dataset.view;
        let previousLevel;
        function level(v) {
            if (view==='number') v=null;
            if (v === previousLevel) return;
            previousLevel = v;
            track.hidden = v == null || view==='dial';
            if (view==='dial') el.style.setProperty('--arc',(v || 0)*270+'deg');
            if (v != null) track.firstChild.style.transform = 'scaleX(' + v + ')';
        }
        return data => {
            const {truck:t,game,derived:x,navigation:nav,job} = data;
            const u = ctx.u;
            let main = '—', sub = '', note = '';
            if (game.connected) switch (id) {
                case 'speed':
                    main = String(Math.round(ctx.speed(t)));
                    sub = u.speed;
                    note = x.warnSpeed ? diff(x.speed,x.limit) : '';
                    break;
                case 'limit': main = x.limit > 0 ? String(x.limit) : '—'; break;
                case 'gear': main = ctx.gearDisplay(t).text; break;
                case 'rpm': main = number(t.engineRpm); sub = tr('об/мин','rpm'); break;
                case 'fuel': {
                    const amount = fuel(t);
                    main = percent(amount);
                    if (size !== 'S' && view==='default') level(amount);
                    if (large && amount != null) {
                        sub = number(ctx.vol(t.fuel)) + ' / ' + number(ctx.vol(t.fuelCapacity),u.vol);
                        if (range(t) != null) note = '≈ ' + number(range(t),u.dist);
                        if (full && t.fuelAverageConsumption > 0)
                            sub += ' · ' + ctx.averageConsumptionText(t) + ' ' + u.cons;
                    }
                    break;
                }
                case 'range': main = number(range(t),u.dist); break;
                case 'route':
                    if (nav?.estimatedDistance > 0) {
                        main = ctx.routeDistanceText(nav.estimatedDistance) + ' ' + u.dist;
                        if (size === 'M') sub = x.eta;
                        if (large) {
                            sub = [job.sourceCity,job.destinationCity].filter(Boolean).join(' → ');
                            if (x.arrival) note = tr('Прибытие ','Arrival ') + x.arrival;
                            if (full && view==='default') {
                                note = [x.eta, note, x.progress == null ? '' : '≈ ' + percent(x.progress)].filter(Boolean).join(' · ');
                                level(x.progress);
                            }
                        }
                    } else level(null);
                    break;
                case 'coolant': main = temperature(t.waterTemperature); break;
                case 'oil': main = pressure(t.oilPressure); break;
                case 'air': main = pressure(t.airPressure); break;
                case 'battery': main = voltage(t); break;
                case 'adblue': main = adblue(t); break;
                case 'cruise': if (t.cruiseControlOn) main = number(ctx.dist(t.cruiseControlSpeed),u.speed); break;
                case 'rest': main = x.rest; break;
                case 'due': if (job.destinationCity) main = x.jobLeft; break;
                case 'cargo':
                    main = Cluster.cargoName(data) || '—';
                    if (view==='detail') {
                        sub=job.destinationCompany || '';
                        note=job.destinationCity || '';
                    }
                    break;
                case 'lights':
                    main = (t.blinkerLeftOn ? '◀' : '◁') + ' ' +
                        (t.lightsBeamHighOn ? tr('Дальний','High') : t.lightsBeamLowOn ? tr('Ближний','Low') : '·') +
                        ' ' + (t.blinkerRightOn ? '▶' : '▷');
                    break;
            } else level(null);
            if (game.connected && (view==='dial' || view==='bar')) {
                const ratios = {speed:t.speed/160,rpm:t.engineRpm/(t.engineRpmMax || 2500),
                    coolant:t.waterTemperature/130,oil:t.oilPressure/120,air:t.airPressure/180,
                    battery:t.batteryVoltage/32};
                const v=id==='fuel'?fuel(t):id==='adblue'?(t.adblueCapacity>0?ctx.adblueFrac(t):null):ratios[id];
                level(Number.isFinite(v)?Cluster.clamp(v,0,1):null);
                note=id==='speed'?note:'';
                if (id==='fuel') sub='';
            }
            if (id==='route' && game.connected && nav?.estimatedDistance>0) {
                if (view==='line' || view==='detail') {
                    sub=[job.sourceCity,job.destinationCity].filter(Boolean).join(' → ');
                    note=[x.eta,x.arrival].filter(Boolean).join(' · ');
                    level(null);
                } else if (view==='progress') {
                    level(x.progress);
                    sub=x.progress==null?'':'≈ '+percent(x.progress);
                    note='';
                }
            }
            if (id==='lights' && view==='icon' && game.connected)
                main=(t.blinkerLeftOn?'◀':'◁')+(t.lightsBeamHighOn?' ☀ ':t.lightsBeamLowOn?' ◐ ':' · ')+(t.blinkerRightOn?'▶':'▷');
            if (id === 'speed') el.classList.toggle('over',!!note);
            text(value,main);
            text(detail,sub);
            text(extra,note);
        };
    }
    return {instrument, warnings, icon, text};
};
