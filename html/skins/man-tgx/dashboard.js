(function () {
    var TXT = '#eef0f2', DIM = '#8a9096', AMB = '#ffb000', AMB_DIM = '#4a3300', RED = '#ff3b30', GREEN = '#36d27a', BLUE = '#3f7dff', NEEDLE = '#ff7a00';
    var SEG = 12;

    var bezel = function (s, cx, cy) {
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="318" fill="url(#m-hood)" filter="url(#f-shadow)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="298" fill="url(#m-ring)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="284" fill="url(#m-face)"/>');
    };

    var segmentedArcBar = function (k, s, id, cx, cy, r, a0, a1, color) {
        var step = (a1 - a0) / SEG, pad = step > 0 ? 1.2 : -1.2;
        for (var i = 0; i < SEG; i++) {
            s.push('<path id="c-' + id + i + '" class="seg" d="' + k.arcPath(cx, cy, r, a0 + step * i + pad, a0 + step * (i + 1) - pad) +
                '" fill="none" stroke="' + color + '" stroke-width="16"/>');
        }
    };

    var setSeg = function (k, id, frac) {
        var n = Math.round(Math.max(0, Math.min(1, frac)) * SEG);
        for (var i = 0; i < SEG; i++) k.toggle(id + i, i < n);
    };

    var build = function (k) {
        var s = [];
        var vmax = k.mph ? 80 : 125;
        s.push('<defs>' +
            '<linearGradient id="m-bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3a3e43"/><stop offset="0.35" stop-color="#202326"/><stop offset="1" stop-color="#0d0e10"/></linearGradient>' +
            '<linearGradient id="m-hood" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#4a4f55"/><stop offset="1" stop-color="#141618"/></linearGradient>' +
            '<linearGradient id="m-ring" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#9aa1a8"/><stop offset="0.5" stop-color="#2d3136"/><stop offset="1" stop-color="#7d848b"/></linearGradient>' +
            '<radialGradient id="m-face" cx="50%" cy="40%" r="65%"><stop offset="0" stop-color="#2b2f34"/><stop offset="0.8" stop-color="#121416"/><stop offset="1" stop-color="#08090a"/></radialGradient>' +
            '<linearGradient id="m-lcd" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1a1408"/><stop offset="1" stop-color="#0a0703"/></linearGradient>' +
            '</defs>');
        s.push('<rect width="1920" height="720" rx="30" fill="url(#m-bg)"/>');

        bezel(s, 470, 370);
        s.push('<g class="lit">' + k.dial({
            id: 'spd', cx: 470, cy: 370, r: 272, min: 0, max: vmax, a0: -140, a1: 140,
            major: 10, minor: 5, label: k.mph ? 10 : 20, labelSize: 44, labelR: 200, labelWeight: 500,
            majorColor: TXT, minorColor: '#9aa0a6', labelColor: TXT, majorLen: 28, minorLen: 14, majorW: 5
        }) + '</g>');
        s.push(k.text(470, 290, k.u.speed, { size: 24, anchor: 'middle', fill: DIM }));
        s.push('<rect x="370" y="500" width="200" height="74" rx="8" fill="#050403" stroke="#3a3f45" stroke-width="2"/>');
        s.push('<g class="lcd">');
        s.push('<text x="555" y="532" text-anchor="end" font-size="26" fill="' + AMB + '" font-family="Consolas, monospace"><tspan id="c-odo">0</tspan> ' + k.u.dist + '</text>');
        s.push('<g class="cl-trip-reset"><rect x="372" y="540" width="196" height="32" fill="transparent"/>' +
            '<text x="555" y="564" text-anchor="end" font-size="22" fill="' + AMB + '" font-family="Consolas, monospace">T1 <tspan id="c-tripVal">0</tspan></text></g>');
        s.push('</g>');

        bezel(s, 1450, 370);
        s.push('<g class="lit">' + k.dial({
            id: 'rpm', cx: 1450, cy: 370, r: 272, min: 0, max: 3000, a0: -140, a1: 140,
            major: 500, minor: 100, label: 500, labelSize: 44, labelR: 200, labelWeight: 500, fmt: function (v) { return v / 100; },
            majorColor: TXT, minorColor: '#9aa0a6', labelColor: TXT, majorLen: 28, minorLen: 14, majorW: 5,
            zones: [{ from: 1000, to: 1600, color: GREEN, w: 8, r: 238 }, { from: 2400, to: 3000, color: RED, w: 8, r: 238 }]
        }) + '</g>');
        s.push(k.text(1450, 290, 'x100 1/min', { size: 22, anchor: 'middle', fill: DIM }));
        segmentedArcBar(k, s, 'fuelSeg', 1450, 370, 140, -150, -105, AMB);
        segmentedArcBar(k, s, 'adSeg', 1450, 370, 140, 150, 105, '#3f8cff');
        s.push(k.icon('fuel', 1340, 500, DIM, null, 0.65));
        s.push(k.icon('adblue', 1560, 500, DIM, null, 0.65));

        var nd = { color: NEEDLE, len: 258, tail: 44, w: 12, tip: 3, hub: 32, hubColor: '#1b1d20', hubStroke: '#5b6168', glow: true };
        s.push(k.needle('spd', 470, 370, -140, nd));
        s.push(k.needle('rpm', 1450, 370, -140, nd));

        s.push(k.text(960, 90, 'MAN', { size: 64, anchor: 'middle', fill: '#d8dde2', weight: 900, ls: 10 }));
        s.push('<rect x="800" y="130" width="320" height="460" rx="14" fill="#050403" stroke="#3a3f45" stroke-width="4"/>');
        s.push('<g class="lcd" font-family="Consolas, \'Lucida Console\', monospace">');
        s.push('<rect x="812" y="142" width="296" height="436" rx="8" fill="url(#m-lcd)"/>');
        s.push(k.text(830, 182, '--:--', { id: 'c-clock', size: 28, fill: AMB }));
        s.push('<text x="1090" y="182" text-anchor="end" font-size="28" fill="' + AMB + '"><tspan id="c-temp">--</tspan>' + k.u.temp + '</text>');
        s.push('<line x1="826" y1="198" x2="1094" y2="198" stroke="' + AMB_DIM + '" stroke-width="2"/>');
        s.push('<text x="960" y="300" text-anchor="middle" fill="' + AMB + '"><tspan id="c-gearMode" font-size="44">A</tspan><tspan id="c-gearNum" dx="6" font-size="100" font-weight="700">N</tspan></text>');
        s.push('<text x="960" y="345" text-anchor="middle" font-size="30" fill="' + AMB + '"><tspan id="c-speedVal">0</tspan> ' + k.u.speed + '</text>');
        s.push('<line x1="826" y1="366" x2="1094" y2="366" stroke="' + AMB_DIM + '" stroke-width="2"/>');
        var row = function (y, label, id, unit) {
            return '<text x="830" y="' + y + '" font-size="22" fill="' + AMB + '" opacity="0.7">' + label + '</text>' +
                '<text x="1090" y="' + y + '" text-anchor="end" font-size="26" fill="' + AMB + '"><tspan id="' + id + '">--</tspan> <tspan font-size="18">' + unit + '</tspan></text>';
        };
        s.push(row(402, tr('СРЕДН.', 'AVG'), 'c-avg', k.u.cons));
        s.push(row(442, tr('ЗАПАС', 'RANGE'), 'c-range', k.u.dist));
        s.push(row(482, tr('МАРШРУТ', 'ROUTE'), 'c-dist', k.u.dist));
        s.push(row(522, tr('ВРЕМЯ', 'TIME'), 'c-eta', 'h'));
        s.push(row(562, tr('КРУИЗ', 'CRUISE'), 'c-cruise', k.u.speed));
        s.push('</g>');

        s.push('<rect x="600" y="630" width="720" height="70" rx="14" fill="#08090a" stroke="#2b2f34" stroke-width="2"/>');
        var lights = [['blinkerL', 'c-blinkL', GREEN], ['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE],
            ['hazard', 'c-hazard', RED], ['beacon', 'c-beacon', AMB], ['parkBrake', 'c-pbrake', RED], ['brakeWarn', 'c-air', RED],
            ['oil', 'c-oil', RED], ['water', 'c-water', RED], ['battery', 'c-batt', RED], ['blinkerR', 'c-blinkR', GREEN]];
        lights.forEach(function (r, i) { s.push(k.warningLight(r[0], 635 + i * 59, 665, r[2], r[1], 0.8, 'dim')); });
        s.push(k.warningLight('retarder', 1700, 660, '#fff', 'c-ret', 0.9));
        s.push(k.warningLight('motorBrake', 1770, 660, '#fff', 'c-mbrake', 0.9));
        s.push(k.warningLight('fuel', 220, 660, AMB, 'c-fuelWarn', 0.9));
        s.push('<g id="c-limit" class="tt" transform="translate(140,80)"><circle r="40" fill="#fff" stroke="#e1251b" stroke-width="9"/>' +
            k.text(0, 13, '--', { id: 'c-limitVal', size: 36, anchor: 'middle', fill: '#111', weight: 700 }) + '</g>');
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {};
        k.setDial('spd', k.speed(t));
        k.setDial('rpm', t.engineRpm);
        setSeg(k, 'fuelSeg', k.fuelFrac(t));
        setSeg(k, 'adSeg', k.adblueFrac(t));
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: 1920, height: 720, forceMph: false, build: build, render: render });
})();
