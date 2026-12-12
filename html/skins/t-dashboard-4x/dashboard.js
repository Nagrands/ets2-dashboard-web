(function () {
    var TXT = '#f4f6f8', DIM = '#8b939c', CARD = '#121518', LINE = '#22272d', RED = '#ff4433', GREEN = '#3bd67f', BLUE = '#4d8dff', AMBER = '#ffb020';

    var BRANDS = {
        volvo: '#2f7fe0', scania: '#e0262f', man: '#e4003d', daf: '#2d6fd6', mercedes: '#c7cdd3',
        renault: '#ffcc00', iveco: '#1f7fd6', peterbilt: '#e8261e', kenworth: '#e33b2f', freightliner: '#2f9be0',
        mack: '#d8b23a', intnational: '#f47a20', international: '#f47a20', westernstar: '#c0392b', western: '#c0392b'
    };
    var DEFAULT = '#21c7a8';

    var brandOf = function (t) {
        var keys = [(t.id || '').toLowerCase(), (t.make || '').toLowerCase().replace(/[^a-z]/g, '')];
        for (var i = 0; i < keys.length; i++) {
            for (var b in BRANDS) {
                if (keys[i] && keys[i].indexOf(b) === 0) return BRANDS[b];
            }
        }
        return DEFAULT;
    };

    var card = function (s, x, y, w, h, title, icon, k) {
        s.push('<rect x="' + x + '" y="' + y + '" width="' + w + '" height="' + h + '" rx="18" fill="' + CARD + '" stroke="' + LINE + '" stroke-width="2"/>');
        s.push('<g class="acc-c">' + k.icon(icon, x + 36, y + 38, 'currentColor', null, 0.7) + '</g>');
        s.push(k.text(x + 66, y + 46, title, { size: 22, fill: DIM, weight: 600, ls: 2 }));
    };

    var big = function (x, y, id, unit, size) {
        return '<text x="' + x + '" y="' + y + '" font-size="' + (size || 54) + '" fill="' + TXT + '" font-weight="300"><tspan id="' + id + '">--</tspan>' +
            (unit ? '<tspan font-size="22" fill="' + DIM + '" dx="8">' + unit + '</tspan>' : '') + '</text>';
    };

    var build = function (k) {
        var s = [];
        var vmax = k.mph ? 90 : 140;
        s.push('<defs><linearGradient id="t-band" x1="0" y1="0" x2="1" y2="0"><stop offset="0" class="acc-stop" stop-opacity="0.35"/><stop offset="1" class="acc-stop" stop-opacity="0"/></linearGradient></defs>');
        s.push('<rect width="1920" height="720" rx="36" fill="#07080a"/>');
        s.push('<path d="M0,0 L760,0 L520,720 L0,720 Z" fill="url(#t-band)"/>');

        var cx = 320, cy = 360;
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="290" fill="#0b0d10" stroke="' + LINE + '" stroke-width="2"/>');
        s.push('<path d="' + k.arcPath(cx, cy, 255, -135, 135) + '" fill="none" stroke="#1d2228" stroke-width="30" stroke-linecap="round"/>');
        s.push('<path id="c-spdRing" class="acc-s" d="' + k.arcPath(cx, cy, 255, -135, 135) + '" pathLength="100" stroke-dasharray="0 100" fill="none" stroke-width="30" stroke-linecap="round"/>');
        s.push('<g class="lit">' + k.dial({
            id: 'spdScale', cx: cx, cy: cy, r: 225, min: 0, max: vmax, a0: -135, a1: 135, major: k.mph ? 10 : 20, minor: k.mph ? 5 : 10,
            label: k.mph ? 10 : 20, labelSize: 24, labelR: 196, majorColor: '#5d6670', minorColor: '#2e353d', labelColor: DIM, majorLen: 12, minorLen: 6, majorW: 3
        }) + '</g>');
        s.push(k.text(cx, cy + 50, '0', { id: 'c-speedVal', size: 170, anchor: 'middle', fill: TXT, weight: 200 }));
        s.push(k.text(cx, cy + 95, k.u.speed, { size: 30, anchor: 'middle', fill: DIM }));
        s.push('<text x="' + cx + '" y="' + (cy + 200) + '" text-anchor="middle"><tspan id="c-gearMode" class="acc-f" font-size="44" font-weight="700">A</tspan><tspan id="c-gearNum" dx="8" font-size="64" fill="' + TXT + '" font-weight="600">N</tspan></text>');
        s.push('<g id="c-limit" class="tt" transform="translate(' + cx + ',' + (cy - 140) + ')"><circle r="38" fill="#fff" stroke="#e1251b" stroke-width="8"/>' +
            k.text(0, 12, '--', { id: 'c-limitVal', size: 32, anchor: 'middle', fill: '#111', weight: 700 }) + '</g>');

        s.push(k.text(680, 92, '--', { id: 'c-truckName', size: 56, fill: TXT, weight: 800, cls: 'acc-f' }));
        s.push('<text x="1880" y="92" text-anchor="end" font-size="44" fill="' + TXT + '" font-weight="300"><tspan id="c-clock">--:--</tspan> <tspan id="c-weekday" font-size="26" fill="' + DIM + '"></tspan></text>');
        s.push('<rect x="680" y="125" width="1200" height="34" rx="17" fill="#15191d"/>');
        s.push('<rect id="c-rpmBar" class="acc-f" x="680" y="125" width="0" height="34" rx="17"/>');
        s.push('<rect x="' + (680 + 1200 * 2300 / 3000) + '" y="125" width="' + (1200 * 700 / 3000) + '" height="34" rx="0" fill="' + RED + '" opacity="0.25"/>');
        s.push('<text x="1880" y="196" text-anchor="end" font-size="28" fill="' + TXT + '"><tspan id="c-rpmVal">0</tspan><tspan fill="' + DIM + '" font-size="20">' + tr(' об/мин', ' rpm') + '</tspan></text>');

        var lights = [['blinkerL', 'c-blinkL', GREEN], ['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE],
            ['beacon', 'c-beacon', AMBER], ['hazard', 'c-hazard', RED], ['parkBrake', 'c-pbrake', RED], ['brakeWarn', 'c-air', RED],
            ['oil', 'c-oil', RED], ['water', 'c-water', RED], ['battery', 'c-batt', RED], ['fuel', 'c-fuelWarn', AMBER],
            ['retarder', 'c-ret', '#fff'], ['motorBrake', 'c-mbrake', '#fff'], ['blinkerR', 'c-blinkR', GREEN]];
        lights.forEach(function (r, i) { s.push(k.warningLight(r[0], 700 + i * 52, 186, r[2], r[1], 0.7, 'dim')); });

        var cw = 386, ch = 225, x0 = 680, y0 = 225, g = 21;
        card(s, x0, y0, cw, ch, tr('ТОПЛИВО', tr('ТОПЛИВО', 'FUEL')), 'fuel', k);
        s.push(big(x0 + 30, y0 + 125, 'c-fuelPct', ''));
        s.push('<text x="' + (x0 + cw - 30) + '" y="' + (y0 + 125) + '" text-anchor="end" font-size="28" fill="' + TXT + '"><tspan id="c-range">--</tspan><tspan font-size="18" fill="' + DIM + '"> ' + k.u.dist + '</tspan></text>');
        s.push(k.bar({ id: 'fuelBar', x: x0 + 30, y: y0 + 150, w: cw - 60, h: 14, rx: 7, bg: '#20252b', color: '#fff' }));
        s.push('<text x="' + (x0 + 30) + '" y="' + (y0 + 200) + '" font-size="22" fill="' + DIM + '">' + k.u.cons + ' <tspan id="c-avg" fill="' + TXT + '">--</tspan></text>');

        card(s, x0 + cw + g, y0, cw, ch, tr('МАРШРУТ', 'ROUTE'), 'road', k);
        s.push(big(x0 + cw + g + 30, y0 + 125, 'c-dist', k.u.dist));
        s.push(k.bar({ id: 'routeBar', x: x0 + cw + g + 30, y: y0 + 150, w: cw - 60, h: 14, rx: 7, bg: '#20252b', color: '#fff' }));
        s.push('<text x="' + (x0 + cw + g + 30) + '" y="' + (y0 + 200) + '" font-size="22" fill="' + DIM + '">' + tr('прибытие ', 'arrival ') + '<tspan id="c-eta" fill="' + TXT + '">--:--</tspan>' + tr(' ч', ' h') + '</text>');

        card(s, x0 + 2 * (cw + g), y0, cw, ch, tr('ДОСТАВКА', 'DELIVERY'), 'flag', k);
        s.push(k.text(x0 + 2 * (cw + g) + 30, y0 + 105, '--', { id: 'c-jobTo', size: 30, fill: TXT }));
        s.push(k.text(x0 + 2 * (cw + g) + 30, y0 + 145, '--', { id: 'c-cargoName', size: 24, fill: DIM }));
        s.push('<text x="' + (x0 + 2 * (cw + g) + 30) + '" y="' + (y0 + 200) + '" font-size="26" fill="' + TXT + '"><tspan id="c-income">--</tspan><tspan fill="' + DIM + '" font-size="20" dx="14">' + tr('осталось ', 'left ') + '</tspan><tspan id="c-jobLeft">--:--</tspan></text>');

        var y1 = y0 + ch + g;
        card(s, x0, y1, cw, ch, tr('КРУИЗ-КОНТРОЛЬ', 'CRUISE CONTROL'), 'cruise', k);
        s.push(big(x0 + 30, y1 + 135, 'c-cruise', k.u.speed, 64));
        s.push('<text x="' + (x0 + 30) + '" y="' + (y1 + 195) + '" font-size="22" fill="' + DIM + '">' + tr('воздух ', 'air ') + '<tspan id="c-airVal" fill="' + TXT + '">--</tspan> ' + k.u.press + '</text>');

        card(s, x0 + cw + g, y1, cw, ch, tr('МОТОР', 'ENGINE'), 'engine', k);
        s.push('<text x="' + (x0 + cw + g + 30) + '" y="' + (y1 + 120) + '" font-size="48" fill="' + TXT + '" font-weight="300"><tspan id="c-temp">--</tspan><tspan font-size="22" fill="' + DIM + '">' + k.u.temp + tr(' ОЖ', ' coolant') + '</tspan></text>');
        s.push('<text x="' + (x0 + cw + g + 30) + '" y="' + (y1 + 175) + '" font-size="30" fill="' + TXT + '" font-weight="300"><tspan id="c-oilTemp">--</tspan><tspan font-size="20" fill="' + DIM + '">' + k.u.temp + tr(' масло', ' oil') + '</tspan></text>');
        s.push('<text x="' + (x0 + 2 * cw + g - 30) + '" y="' + (y1 + 175) + '" text-anchor="end" font-size="30" fill="' + TXT + '" font-weight="300"><tspan id="c-voltVal">--</tspan><tspan font-size="20" fill="' + DIM + '"> V</tspan></text>');

        card(s, x0 + 2 * (cw + g), y1, cw, ch, tr('РЕЙС', 'TRIP'), 'clock', k);
        s.push('<text x="' + (x0 + 2 * (cw + g) + 30) + '" y="' + (y1 + 110) + '" font-size="26" fill="' + DIM + '">' + tr('отдых ', 'rest ') + '<tspan id="c-rest" fill="' + TXT + '" font-size="34">--:--</tspan></text>');
        s.push('<g class="cl-trip-reset"><rect x="' + (x0 + 2 * (cw + g) + 20) + '" y="' + (y1 + 125) + '" width="' + (cw - 40) + '" height="44" fill="transparent"/>' +
            '<text x="' + (x0 + 2 * (cw + g) + 30) + '" y="' + (y1 + 158) + '" font-size="26" fill="' + DIM + '">T1 <tspan id="c-tripVal" fill="' + TXT + '" font-size="34">0</tspan> ' + k.u.dist + '</text></g>');
        s.push('<text x="' + (x0 + 2 * (cw + g) + 30) + '" y="' + (y1 + 205) + '" font-size="22" fill="' + DIM + '">odo <tspan id="c-odo" fill="' + TXT + '">0</tspan> ' + k.u.dist + '</text>');
        return s.join('');
    };

    var current = null;
    var render = function (k, data) {
        var t = data.truck || {};
        var brand = brandOf(t);
        if (brand !== current) {
            current = brand;
            var d = document.querySelector('.dashboard');
            if (d) d.style.setProperty('--brand', brand);
        }
        k.setArc('spdRing', k.speed(t) / (k.mph ? 90 : 140));
        k.setAttr('rpmBar', 'width', (1200 * Math.max(0, Math.min(1, (t.engineRpm || 0) / 3000))).toFixed(1));
        k.setText('rpmVal', Math.round((t.engineRpm || 0) / 10) * 10);
        k.setBar('fuelBar', k.fuelFrac(t));
        k.setAttr('fuelBar', 'fill', t.fuelWarningOn ? AMBER : '#fff');
        k.setBar('routeBar', (data.derived || {}).routeProgress || 0);
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: 1920, height: 720, build: build, render: render });
})();
