(function () {
    var TXT = '#f2f4f6', DIM = '#8d98a4', NEEDLE = '#ff5b1a', GREEN = '#35d06a', RED = '#ff3b30', AMBER = '#ffad1f', BLUE = '#3f7dff';

    var gauge = function (k, s, cx, cy) {
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="300" fill="url(#v-chrome)" filter="url(#f-shadow)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="284" fill="#0d0f12"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="276" fill="url(#v-face)"/>');
    };

    var build = function (k) {
        var s = [];
        var vmax = k.mph ? 80 : 125;
        s.push('<defs>' +
            '<linearGradient id="v-bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2a2e33"/><stop offset="0.5" stop-color="#16191c"/><stop offset="1" stop-color="#0b0c0e"/></linearGradient>' +
            '<linearGradient id="v-chrome" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#f4f6f8"/><stop offset="0.3" stop-color="#8b939b"/><stop offset="0.55" stop-color="#e3e7ea"/><stop offset="0.8" stop-color="#5d646b"/><stop offset="1" stop-color="#c9ced3"/></linearGradient>' +
            '<radialGradient id="v-face" cx="50%" cy="35%" r="70%"><stop offset="0" stop-color="#22262b"/><stop offset="0.7" stop-color="#0b0d0f"/><stop offset="1" stop-color="#050506"/></radialGradient>' +
            '<linearGradient id="v-tft" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1d2a3a"/><stop offset="0.6" stop-color="#0c1420"/><stop offset="1" stop-color="#060a10"/></linearGradient>' +
            '</defs>');
        s.push('<rect x="0" y="0" width="1920" height="720" rx="60" fill="url(#v-bg)"/>');
        s.push('<path d="M60,40 Q960,-10 1860,40" fill="none" stroke="#3a4047" stroke-width="3"/>');

        gauge(k, s, 470, 380);
        s.push('<g class="lit">' + k.dial({
            id: 'rpm', cx: 470, cy: 380, r: 262, min: 0, max: 3000, a0: -125, a1: 125,
            major: 500, minor: 100, label: 500, labelSize: 44, labelR: 192, fmt: function (v) { return v / 100; },
            majorColor: TXT, minorColor: '#9aa3ab', labelColor: TXT, majorLen: 32, minorLen: 16, majorW: 5,
            zones: [{ from: 1100, to: 1500, color: GREEN, w: 8, r: 230 }, { from: 2300, to: 3000, color: RED, w: 8, r: 230 }]
        }) + '</g>');
        s.push(k.text(470, 300, 'x100 r/min', { size: 22, anchor: 'middle', fill: DIM }));
        s.push(k.arcBar({ id: 'fuelArc', cx: 470, cy: 380, r: 175, a0: 215, a1: 145, w: 14, color: GREEN, bg: '#23272c' }));
        s.push(k.icon('fuel', 470, 520, DIM, null, 0.75));
        s.push(k.text(380, 548, '0', { size: 22, anchor: 'middle', fill: DIM }) + k.text(560, 548, '1/1', { size: 22, anchor: 'middle', fill: DIM }));

        gauge(k, s, 1450, 380);
        s.push('<g class="lit">' + k.dial({
            id: 'spd', cx: 1450, cy: 380, r: 262, min: 0, max: vmax, a0: -125, a1: 125,
            major: k.mph ? 10 : 10, minor: k.mph ? 2 : 5, label: k.mph ? 10 : 20, labelSize: 44, labelR: 192,
            majorColor: TXT, minorColor: '#9aa3ab', labelColor: TXT, majorLen: 32, minorLen: 16, majorW: 5
        }) + '</g>');
        s.push(k.text(1450, 300, k.u.speed, { size: 24, anchor: 'middle', fill: DIM }));
        s.push(k.arcBar({ id: 'tempArc', cx: 1450, cy: 380, r: 175, a0: 215, a1: 145, w: 14, color: '#d9dee3', bg: '#23272c' }));
        s.push(k.icon('water', 1450, 522, DIM, null, 0.75));
        s.push(k.text(1360, 548, 'C', { size: 22, anchor: 'middle', fill: DIM }) + k.text(1540, 548, 'H', { size: 22, anchor: 'middle', fill: RED }));

        var nd = { color: NEEDLE, len: 250, tail: 46, w: 13, tip: 4, hub: 34, hubColor: '#15171a', hubStroke: '#6d747b', glow: true };
        s.push(k.needle('rpm', 470, 380, -125, nd));
        s.push(k.needle('spd', 1450, 380, -125, nd));

        s.push('<rect x="790" y="110" width="340" height="520" rx="22" fill="#050608" stroke="url(#v-chrome)" stroke-width="5"/>');
        s.push('<g class="lcd"><rect x="806" y="126" width="308" height="488" rx="12" fill="url(#v-tft)"/>');
        s.push(k.text(960, 172, 'VOLVO', { size: 30, anchor: 'middle', fill: '#cfd8e2', family: "Georgia, 'Times New Roman', serif", ls: 12 }));
        s.push(k.text(830, 218, '--:--', { id: 'c-clock', size: 30, fill: TXT }));
        s.push('<text x="1090" y="218" text-anchor="end" font-size="30" fill="' + TXT + '"><tspan id="c-temp">--</tspan><tspan font-size="20" fill="' + DIM + '">' + k.u.temp + '</tspan></text>');
        s.push('<line x1="826" y1="236" x2="1094" y2="236" stroke="#2c3e55" stroke-width="2"/>');
        s.push('<text x="960" y="345" text-anchor="middle"><tspan id="c-gearMode" font-size="50" fill="#7fb2ff">A</tspan><tspan id="c-gearNum" dx="10" font-size="110" fill="#fff">N</tspan></text>');
        s.push(k.text(960, 392, '0', { id: 'c-speedVal', size: 38, anchor: 'middle', fill: '#9fc3ff' }));
        s.push('<line x1="826" y1="412" x2="1094" y2="412" stroke="#2c3e55" stroke-width="2"/>');
        s.push(k.icon('cruise', 850, 450, DIM, 'c-cruiseIcon', 0.7));
        s.push('<text x="880" y="461" font-size="30" fill="' + TXT + '"><tspan id="c-cruise">--</tspan><tspan font-size="18" fill="' + DIM + '" dx="6">' + k.u.speed + '</tspan></text>');
        s.push(k.icon('road', 850, 500, DIM, null, 0.7));
        s.push('<text x="880" y="511" font-size="30" fill="' + TXT + '"><tspan id="c-dist">--</tspan><tspan font-size="18" fill="' + DIM + '" dx="6">' + k.u.dist + '</tspan></text>');
        s.push('<text x="1090" y="511" text-anchor="end" font-size="26" fill="' + TXT + '"><tspan id="c-eta">--:--</tspan><tspan font-size="18" fill="' + DIM + '">' + tr(' ч', ' h') + '</tspan></text>');
        s.push('<line x1="826" y1="535" x2="1094" y2="535" stroke="#2c3e55" stroke-width="2"/>');
        s.push('<g class="cl-trip-reset"><rect x="820" y="545" width="150" height="56" fill="transparent"/>' +
            '<text x="830" y="585" font-size="26" fill="' + TXT + '"><tspan font-size="18" fill="' + DIM + '">T1 </tspan><tspan id="c-tripVal">0</tspan></text></g>');
        s.push('<text x="1090" y="585" text-anchor="end" font-size="26" fill="' + TXT + '"><tspan id="c-odo">0</tspan><tspan font-size="18" fill="' + DIM + '" dx="4">' + k.u.dist + '</tspan></text>');
        s.push('</g>');

        s.push(k.warningLight('blinkerL', 720, 70, GREEN, 'c-blinkL'));
        s.push(k.warningLight('blinkerR', 1200, 70, GREEN, 'c-blinkR'));
        s.push(k.warningLight('hazard', 960, 70, RED, 'c-hazard'));
        [['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 810 + i * 50, 70, r[2], r[1], 0.8));
        });
        [['beacon', 'c-beacon', AMBER], ['fuel', 'c-fuelWarn', AMBER], ['retarder', 'c-ret', '#fff']].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 1010 + i * 50, 70, r[2], r[1], 0.8));
        });
        [['parkBrake', 'c-pbrake', RED], ['brakeWarn', 'c-air', RED], ['oil', 'c-oil', RED]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 740, 300 + i * 70, r[2], r[1], 0.9));
        });
        [['water', 'c-water', RED], ['battery', 'c-batt', RED], ['motorBrake', 'c-mbrake', '#fff']].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 1180, 300 + i * 70, r[2], r[1], 0.9));
        });
        s.push('<g id="c-limit" class="tt" transform="translate(1720,110)"><circle r="40" fill="#fff" stroke="#e1251b" stroke-width="9"/>' +
            k.text(0, 13, '--', { id: 'c-limitVal', size: 36, anchor: 'middle', fill: '#111', weight: 700 }) + '</g>');
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {};
        k.setDial('rpm', t.engineRpm);
        k.setDial('spd', k.speed(t));
        k.setArc('fuelArc', k.fuelFrac(t));
        k.setAttr('fuelArc', 'stroke', t.fuelWarningOn ? AMBER : GREEN);
        k.setArc('tempArc', ((t.waterTemperature || 0) - 40) / 80);
        k.setAttr('tempArc', 'stroke', t.waterTemperatureWarningOn ? RED : '#d9dee3');
        k.setAttr('cruiseIcon', 'opacity', t.cruiseControlOn ? '1' : '0.4');
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: 1920, height: 720, build: build, render: render });
})();
