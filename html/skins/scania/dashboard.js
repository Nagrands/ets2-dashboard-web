(function () {
    var TXT = '#f4f6fa', DIM = '#8e9bb0', RED = '#e3141b', GREEN = '#2fd27a', AMBER = '#ffb21f', BLUE = '#3f7dff', NAVY = '#0a1428';

    var bezel = function (s, cx, cy, r) {
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + (r + 22) + '" fill="url(#s-silver)" filter="url(#f-shadow)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + (r + 10) + '" fill="#06080c"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + r + '" fill="url(#s-face)"/>');
    };

    var build = function (k) {
        var s = [];
        var vmax = k.mph ? 80 : 125;
        s.push('<defs>' +
            '<linearGradient id="s-bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#142443"/><stop offset="0.6" stop-color="' + NAVY + '"/><stop offset="1" stop-color="#04080f"/></linearGradient>' +
            '<linearGradient id="s-silver" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e9edf2"/><stop offset="0.45" stop-color="#7d8794"/><stop offset="0.55" stop-color="#5a636e"/><stop offset="1" stop-color="#c3cad3"/></linearGradient>' +
            '<radialGradient id="s-face" cx="50%" cy="45%" r="60%"><stop offset="0" stop-color="#171b22"/><stop offset="1" stop-color="#030405"/></radialGradient>' +
            '<linearGradient id="s-lcd" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#161b22"/><stop offset="1" stop-color="#07090c"/></linearGradient>' +
            '</defs>');
        s.push('<rect width="1920" height="720" rx="36" fill="url(#s-bg)"/>');
        s.push('<path d="M40,150 Q960,-40 1880,150" fill="none" stroke="url(#s-silver)" stroke-width="10"/>');
        s.push('<path d="M60,168 Q960,-18 1860,168" fill="none" stroke="' + RED + '" stroke-width="3" opacity="0.8"/>');
        s.push(k.text(960, 92, 'SCANIA', { size: 40, anchor: 'middle', fill: '#e8edf5', weight: 700, ls: 14 }));

        bezel(s, 500, 400, 270);
        s.push('<g class="lit">' + k.dial({
            id: 'rpm', cx: 500, cy: 400, r: 258, min: 0, max: 3000, a0: -130, a1: 130,
            major: 500, minor: 100, label: 500, labelSize: 46, labelR: 190, fmt: function (v) { return v / 100; }, labelWeight: 600,
            majorColor: TXT, minorColor: '#a7b0bd', labelColor: TXT, majorLen: 30, minorLen: 15, majorW: 6,
            zones: [{ from: 1000, to: 1500, color: GREEN, w: 7, r: 224 }, { from: 2200, to: 3000, color: RED, w: 12, r: 252 }]
        }) + '</g>');
        s.push(k.text(500, 320, 'r/min x100', { size: 22, anchor: 'middle', fill: DIM }));
        s.push('<circle cx="500" cy="560" r="78" fill="#0b0d11" stroke="#2a313b" stroke-width="3"/>');
        s.push('<g class="lit">' + k.dial({
            id: 'fuelG', cx: 500, cy: 560, r: 70, min: 0, max: 1, a0: -70, a1: 70, major: 0.25, minor: 0.125,
            majorColor: TXT, minorColor: '#8a95a3', majorLen: 14, minorLen: 8, majorW: 3,
            zones: [{ from: 0, to: 0.15, color: RED, w: 6, r: 66 }]
        }) + '</g>');
        s.push(k.icon('fuel', 500, 598, DIM, null, 0.6));
        s.push(k.needle('fuelG', 500, 560, -70, { color: RED, len: 62, tail: 10, w: 6, tip: 2, hub: 10, hubColor: '#222' }));

        bezel(s, 1420, 400, 270);
        s.push('<g class="lit">' + k.dial({
            id: 'spd', cx: 1420, cy: 400, r: 258, min: 0, max: vmax, a0: -130, a1: 130,
            major: 10, minor: k.mph ? 5 : 5, label: k.mph ? 10 : 20, labelSize: 46, labelR: 190, labelWeight: 600,
            majorColor: TXT, minorColor: '#a7b0bd', labelColor: TXT, majorLen: 30, minorLen: 15, majorW: 6
        }) + '</g>');
        s.push(k.text(1420, 320, k.u.speed, { size: 24, anchor: 'middle', fill: DIM }));
        s.push('<circle cx="1420" cy="560" r="78" fill="#0b0d11" stroke="#2a313b" stroke-width="3"/>');
        s.push('<g class="lit">' + k.dial({
            id: 'tempG', cx: 1420, cy: 560, r: 70, min: 40, max: 120, a0: -70, a1: 70, major: 20, minor: 10,
            majorColor: TXT, minorColor: '#8a95a3', majorLen: 14, minorLen: 8, majorW: 3,
            zones: [{ from: 105, to: 120, color: RED, w: 6, r: 66 }]
        }) + '</g>');
        s.push(k.icon('water', 1420, 600, DIM, null, 0.6));
        s.push(k.needle('tempG', 1420, 560, -70, { color: RED, len: 62, tail: 10, w: 6, tip: 2, hub: 10, hubColor: '#222' }));

        var nd = { color: RED, len: 248, tail: 50, w: 14, tip: 4, hub: 36, hubColor: '#101318', hubStroke: '#6b7584', glow: true };
        s.push(k.needle('rpm', 500, 400, -130, nd));
        s.push(k.needle('spd', 1420, 400, -130, nd));

        s.push('<rect x="810" y="200" width="300" height="400" rx="18" fill="#030406" stroke="url(#s-silver)" stroke-width="4"/>');
        s.push('<g class="lcd"><rect x="822" y="212" width="276" height="376" rx="10" fill="url(#s-lcd)"/>');
        s.push(k.text(840, 250, '--:--', { id: 'c-clock', size: 28, fill: TXT }));
        s.push(k.text(1080, 250, '', { id: 'c-weekday', size: 24, anchor: 'end', fill: DIM }));
        s.push('<text x="960" y="355" text-anchor="middle"><tspan id="c-gearMode" font-size="44" fill="' + RED + '" font-weight="700">A</tspan><tspan id="c-gearNum" dx="8" font-size="100" font-weight="700" fill="#fff">N</tspan></text>');
        s.push(k.text(960, 400, '0', { id: 'c-speedVal', size: 34, anchor: 'middle', fill: DIM }));
        s.push(k.text(840, 440, tr('ВОЗД.', 'AIR'), { size: 20, fill: DIM, weight: 700 }));
        s.push(k.bar({ id: 'air1', x: 880, y: 425, w: 150, h: 10, rx: 5, bg: '#1e2530', color: '#d9e2ee' }));
        s.push(k.bar({ id: 'air2', x: 880, y: 443, w: 150, h: 10, rx: 5, bg: '#1e2530', color: '#d9e2ee' }));
        s.push('<text x="1080" y="452" text-anchor="end" font-size="22" fill="' + TXT + '"><tspan id="c-airVal">--</tspan></text>');
        s.push('<line x1="836" y1="475" x2="1084" y2="475" stroke="#283040" stroke-width="2"/>');
        s.push(k.icon('cruise', 855, 505, DIM, 'c-cruiseIcon', 0.6));
        s.push('<text x="880" y="514" font-size="26" fill="' + TXT + '"><tspan id="c-cruise">--</tspan><tspan font-size="16" fill="' + DIM + '" dx="4">' + k.u.speed + '</tspan></text>');
        s.push('<text x="1084" y="514" text-anchor="end" font-size="26" fill="' + TXT + '"><tspan id="c-dist">--</tspan><tspan font-size="16" fill="' + DIM + '" dx="4">' + k.u.dist + '</tspan></text>');
        s.push('<g class="cl-trip-reset"><rect x="830" y="530" width="140" height="52" fill="transparent"/>' +
            '<text x="840" y="566" font-size="24" fill="' + TXT + '"><tspan font-size="16" fill="' + DIM + '">T1 </tspan><tspan id="c-tripVal">0</tspan></text></g>');
        s.push('<text x="1084" y="566" text-anchor="end" font-size="24" fill="' + TXT + '"><tspan id="c-odo">0</tspan><tspan font-size="16" fill="' + DIM + '" dx="4">' + k.u.dist + '</tspan></text>');
        s.push('</g>');

        s.push('<rect x="760" y="120" width="400" height="60" rx="12" fill="#04060a" stroke="#1d2533" stroke-width="2"/>');
        s.push(k.warningLight('blinkerL', 795, 150, GREEN, 'c-blinkL', 0.8));
        s.push(k.warningLight('blinkerR', 1125, 150, GREEN, 'c-blinkR', 0.8));
        [['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE], ['hazard', 'c-hazard', RED], ['beacon', 'c-beacon', AMBER], ['fuel', 'c-fuelWarn', AMBER]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 860 + i * 40, 150, r[2], r[1], 0.62, 'dim'));
        });
        [['parkBrake', 'c-pbrake', RED], ['brakeWarn', 'c-air', RED], ['oil', 'c-oil', RED]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 230 + i * 70, 105, r[2], r[1], 0.9));
        });
        [['water', 'c-water', RED], ['battery', 'c-batt', RED], ['retarder', 'c-ret', '#fff'], ['motorBrake', 'c-mbrake', '#fff']].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 1500 + i * 70, 105, r[2], r[1], 0.9));
        });
        s.push('<g id="c-limit" class="tt" transform="translate(760,640)"><circle r="38" fill="#fff" stroke="' + RED + '" stroke-width="8"/>' +
            k.text(0, 12, '--', { id: 'c-limitVal', size: 32, anchor: 'middle', fill: '#111', weight: 700 }) + '</g>');
        s.push('<text x="1160" y="652" text-anchor="end" font-size="30" fill="' + TXT + '"><tspan id="c-temp">--</tspan><tspan font-size="18" fill="' + DIM + '">' + k.u.temp + '</tspan></text>');
        s.push('<text x="960" y="652" text-anchor="middle" font-size="30" fill="' + TXT + '"><tspan id="c-fuelPct">--</tspan></text>');
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {};
        k.setDial('rpm', t.engineRpm);
        k.setDial('spd', k.speed(t));
        k.setDial('fuelG', k.fuelFrac(t));
        k.setDial('tempG', t.waterTemperature);
        var air = t.airPressure || 0;
        k.setBar('air1', air / 150);
        k.setBar('air2', (air - 2) / 150);
        k.setAttr('air1', 'fill', t.airPressureWarningOn ? AMBER : '#d9e2ee');
        k.setAttr('air2', 'fill', t.airPressureWarningOn ? AMBER : '#d9e2ee');
        k.setAttr('cruiseIcon', 'opacity', t.cruiseControlOn ? '1' : '0.4');
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: 1920, height: 720, build: build, render: render });
})();
