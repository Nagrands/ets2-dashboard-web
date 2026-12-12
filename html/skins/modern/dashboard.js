(() => {
    'use strict';
    const dashboard = Funbit.Ets.Telemetry.Dashboard.prototype;
    const ctx = new Cluster.Ctx({});
    const keys = Cluster.keys;
    const deck = document.querySelector('#deck');
    const instruments = document.querySelector('#instruments');
    const switches = document.querySelector('#switches');
    const fuel = tr('Топливо', 'Fuel');
    const remaining = tr('Осталось', 'Remaining');
    const rpm = tr('об/мин', 'rpm');
    const values = {};
    const put = (id, value) => {
        if (values[id].textContent !== value) values[id].textContent = value;
    };

    function dial(id) {
        return '<svg viewBox="0 0 220 220" aria-hidden="true"><g transform="rotate(135 110 110)">' +
            '<circle cx="110" cy="110" r="95" pathLength="360" stroke-dasharray="270 360"/>' +
            '<circle cx="110" cy="110" r="95" pathLength="360" id="' + id + '" stroke-dasharray="0 360"/>' +
            '</g></svg>';
    }

    dashboard.initialize = function (skin) {
        deck.className = skin.name;
        const gauges = skin.name === 'gauges';
        const speed = '<article class="velocity">' + (gauges ? dial('speedRing') : '') +
            '<strong id="velocity"></strong><small id="unit"></small></article>';
        const gear = '<strong id="gear"></strong>';
        const revs = '<article class="revs">' + (gauges ? dial('rpmRing') : '') +
            '<strong id="rpm"></strong><small>' + rpm + '</small></article>';
        const tank = '<article class="tank"><small>' + fuel + '</small><strong id="fuel"></strong>' +
            '<meter id="level" max="1" aria-label="' + fuel + '"></meter></article>';
        const route = '<article class="route"><small>' + remaining + '</small><strong id="distance"></strong>' +
            '<span id="eta"></span></article>';
        instruments.innerHTML = gauges ? speed + '<div>' + gear + tank + route + '</div>' + revs :
            '<div>' + tank + gear + '</div>' + speed + '<div>' + route + revs + '</div>';
        instruments.querySelectorAll('[id]').forEach(node => { values[node.id] = node; });

        const buttons = [
            ['startstop', tr('Зажигание','Ignition'), tr('Удерживать · мотор','Hold · engine')],
            ['parkbrake', tr('Ручник','Park brake'), 'P'],
            ['hazard', tr('Аварийка','Hazards'), '△'],
            ['wiperdown', tr('Дворники','Wipers'), '−'],
            ['wiperup', tr('Дворники','Wipers'), '+'],
            ['trailer', tr('Прицеп','Trailer'), '⇄'],
            ['ok','OK','↵']
        ];
        for (const [action, label, icon] of buttons) {
            const button = document.createElement('button');
            button.id = 'k-' + action;
            button.innerHTML = '<b>' + icon + '</b>' + label;
            switches.append(button);
            if (action === 'startstop') {
                keys.bindStartStop();
                button.onclick = event => {
                    if (event.detail === 0) keys.press('startstop', $(button));
                };
            } else {
                button.onclick = () => keys.press(action, $(button));
            }
        }
        keys.ping();
        setInterval(keys.ping, 5000);
    };

    dashboard.filter = data => Cluster.filter(ctx, data);
    dashboard.render = data => {
        const truck = data.truck || {};
        const speed = Math.round(ctx.speed(truck));
        const revs = Math.round(truck.engineRpm || 0);
        const level = ctx.fuelFrac(truck);
        const distance = ctx.routeDistanceText(data.navigation?.estimatedDistance);
        put('velocity', String(speed));
        put('unit', ctx.u.speed);
        put('gear', ctx.gearDisplay(truck).text);
        put('fuel', truck.fuelCapacity ? Math.round(level * 100) + '%' : '—');
        put('distance', distance === '--' ? '—' : distance + ' ' + ctx.u.dist);
        put('eta', data.derived?.eta || '--:--');
        put('rpm', String(revs));
        if (values.level.value !== level) values.level.value = level;
        if (values.speedRing) {
            values.speedRing.style.strokeDasharray = Math.min(270, 270 * speed / (ctx.mph ? 100 : 160)) + ' 360';
            values.rpmRing.style.strokeDasharray = Math.min(270, 270 * revs / (truck.engineRpmMax || 2500)) + ' 360';
        }
        keys.syncButtonLightsWithGame(data);
        keys.set('k-wiperup', 'on', truck.wipersOn);
    };
})();
