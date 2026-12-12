(function () {
    var TXT = '#f5f6f7', DIM = '#8f969d', NEEDLE = '#ff6a10', RED = '#ff3b30', GREEN = '#3bd67f', AMBER = '#ffb020', BLUE = '#3f7dff', SILVER = '#dfe4e8';

    var tube = function (s, cx, cy) {
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="306" fill="url(#mb-tube)" filter="url(#f-shadow)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="286" fill="url(#mb-tube2)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="268" fill="url(#mb-face)"/>');
    };

    var lcdWin = function (k, s, cx, y, id, unit) {
        s.push('<rect x="' + (cx - 80) + '" y="' + y + '" width="160" height="50" rx="8" fill="#020203" stroke="#3a3f44" stroke-width="2"/>');
        s.push('<text class="lcd" x="' + (cx + 50) + '" y="' + (y + 36) + '" text-anchor="end" font-size="30" fill="' + SILVER + '"><tspan id="' + id + '">--</tspan></text>');
        s.push(k.text(cx + 56, y + 34, unit, { size: 16, fill: DIM }));
    };

    var build = function (k) {
        var s = [];
        var vmax = k.mph ? 80 : 125;
        s.push('<defs>' +
            '<linearGradient id="mb-bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1f2124"/><stop offset="1" stop-color="#08090a"/></linearGradient>' +
            '<linearGradient id="mb-tube" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="0.25" stop-color="#9aa1a8"/><stop offset="0.5" stop-color="#f0f2f4"/><stop offset="0.75" stop-color="#5f666c"/><stop offset="1" stop-color="#d0d5da"/></linearGradient>' +
            '<linearGradient id="mb-tube2" x1="0" y1="1" x2="0" y2="0"><stop offset="0" stop-color="#2b2e32"/><stop offset="0.6" stop-color="#121315"/><stop offset="1" stop-color="#3b3f44"/></linearGradient>' +
            '<radialGradient id="mb-face" cx="50%" cy="50%" r="55%"><stop offset="0" stop-color="#15171a"/><stop offset="0.85" stop-color="#050506"/><stop offset="1" stop-color="#000"/></radialGradient>' +
            '</defs>');
        s.push('<rect width="1920" height="720" rx="70" fill="url(#mb-bg)"/>');
        s.push('<path d="M120,30 L1800,30" stroke="#3a3e43" stroke-width="2"/>');

        tube(s, 470, 375);
        s.push('<g class="lit">' + k.dial({
            id: 'spd', cx: 470, cy: 375, r: 258, min: 0, max: vmax, a0: -135, a1: 135,
            major: 10, minor: k.mph ? 2 : 2.5, label: k.mph ? 10 : 20, labelSize: 40, labelR: 196,
            majorColor: TXT, minorColor: '#7d848b', labelColor: TXT, majorLen: 24, minorLen: 12, majorW: 4, minorW: 1.5
        }) + '</g>');
        s.push(k.text(470, 300, k.u.speed, { size: 22, anchor: 'middle', fill: DIM }));
        lcdWin(k, s, 470, 470, 'c-cruise', k.u.speed);
        s.push(k.icon('cruise', 470, 560, DIM, 'c-cruiseIcon', 0.6));

        tube(s, 1450, 375);
        s.push('<g class="lit">' + k.dial({
            id: 'rpm', cx: 1450, cy: 375, r: 258, min: 0, max: 2500, a0: -135, a1: 135,
            major: 500, minor: 100, label: 500, labelSize: 40, labelR: 196, fmt: function (v) { return v / 100; },
            majorColor: TXT, minorColor: '#7d848b', labelColor: TXT, majorLen: 24, minorLen: 12, majorW: 4, minorW: 1.5,
            zones: [{ from: 1000, to: 1400, color: GREEN, w: 6, r: 228 }, { from: 2000, to: 2500, color: RED, w: 6, r: 228 }]
        }) + '</g>');
        s.push(k.text(1450, 300, '1/min x100', { size: 22, anchor: 'middle', fill: DIM }));
        lcdWin(k, s, 1450, 470, 'c-fuelPct', '');
        s.push(k.icon('fuel', 1450, 562, DIM, null, 0.6));

        var nd = { color: NEEDLE, len: 250, tail: 36, w: 9, tip: 2.5, hub: 20, hubColor: '#0d0e10', hubStroke: '#4a4f55', glow: true };
        s.push(k.needle('spd', 470, 375, -135, nd));
        s.push(k.needle('rpm', 1450, 375, -135, nd));

        s.push('<rect x="800" y="120" width="320" height="480" rx="30" fill="url(#mb-tube)" />');
        s.push('<rect x="810" y="130" width="300" height="460" rx="24" fill="#020203"/>');
        s.push('<g class="lcd">');
        s.push(k.text(960, 172, 'Mercedes-Benz', { size: 24, anchor: 'middle', fill: SILVER, ls: 2, family: "Georgia, 'Times New Roman', serif" }));
        s.push('<line x1="840" y1="190" x2="1080" y2="190" stroke="#2d3135" stroke-width="2"/>');
        s.push(k.text(840, 230, '--:--', { id: 'c-clock', size: 30, fill: SILVER }));
        s.push('<text x="1080" y="230" text-anchor="end" font-size="30" fill="' + SILVER + '"><tspan id="c-temp">--</tspan><tspan font-size="20" fill="' + DIM + '">' + k.u.temp + '</tspan></text>');
        s.push('<rect x="890" y="255" width="140" height="130" rx="14" fill="none" stroke="' + SILVER + '" stroke-width="2" opacity="0.5"/>');
        s.push('<text x="960" y="355" text-anchor="middle" fill="#fff"><tspan id="c-gearMode" font-size="36" fill="' + DIM + '">A</tspan><tspan id="c-gearNum" dx="6" font-size="84" font-weight="600">N</tspan></text>');
        s.push(k.text(960, 430, '0', { id: 'c-speedVal', size: 40, anchor: 'middle', fill: SILVER }));
        s.push('<line x1="840" y1="455" x2="1080" y2="455" stroke="#2d3135" stroke-width="2"/>');
        s.push(k.icon('road', 855, 490, DIM, null, 0.6));
        s.push('<text x="880" y="500" font-size="26" fill="' + SILVER + '"><tspan id="c-dist">--</tspan><tspan font-size="16" fill="' + DIM + '"> ' + k.u.dist + '</tspan></text>');
        s.push('<text x="1080" y="500" text-anchor="end" font-size="26" fill="' + SILVER + '"><tspan id="c-eta">--:--</tspan><tspan font-size="16" fill="' + DIM + '">' + tr(' ч', ' h') + '</tspan></text>');
        s.push('<g class="cl-trip-reset"><rect x="830" y="515" width="140" height="56" fill="transparent"/>' +
            '<text x="840" y="555" font-size="24" fill="' + SILVER + '"><tspan font-size="16" fill="' + DIM + '">T1 </tspan><tspan id="c-tripVal">0</tspan></text></g>');
        s.push('<text x="1080" y="555" text-anchor="end" font-size="24" fill="' + SILVER + '"><tspan id="c-odo">0</tspan><tspan font-size="16" fill="' + DIM + '"> ' + k.u.dist + '</tspan></text>');
        s.push('</g>');

        s.push(k.warningLight('blinkerL', 760, 70, GREEN, 'c-blinkL', 0.9));
        s.push(k.warningLight('blinkerR', 1160, 70, GREEN, 'c-blinkR', 0.9));
        [['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE], ['hazard', 'c-hazard', RED], ['beacon', 'c-beacon', AMBER], ['fuel', 'c-fuelWarn', AMBER]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 835 + i * 50, 70, r[2], r[1], 0.75));
        });
        [['parkBrake', 'c-pbrake', RED], ['brakeWarn', 'c-air', RED], ['oil', 'c-oil', RED]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 840 + i * 120, 650, r[2], r[1], 0.85));
        });
        [['water', 'c-water', RED], ['battery', 'c-batt', RED]].forEach(function (r, i) {
            s.push(k.warningLight(r[0], 900 + i * 120, 650, r[2], r[1], 0.85));
        });
        s.push(k.warningLight('retarder', 120, 640, '#fff', 'c-ret', 0.9));
        s.push(k.warningLight('motorBrake', 200, 640, '#fff', 'c-mbrake', 0.9));
        s.push('<g id="c-limit" class="tt" transform="translate(1800,90)"><circle r="40" fill="#fff" stroke="#e1251b" stroke-width="9"/>' +
            k.text(0, 13, '--', { id: 'c-limitVal', size: 36, anchor: 'middle', fill: '#111', weight: 700 }) + '</g>');
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {};
        k.setDial('spd', k.speed(t));
        k.setDial('rpm', t.engineRpm);
        k.setAttr('cruiseIcon', 'opacity', t.cruiseControlOn ? '1' : '0.35');
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: 1920, height: 720, build: build, render: render });
})();
