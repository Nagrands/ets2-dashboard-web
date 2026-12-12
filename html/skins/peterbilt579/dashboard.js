(function () {
    var TXT = '#f6f6f6', DIM = '#9a9a9a', RED = '#e8261e', GREEN = '#3bd67f', AMBER = '#ffb347', BLUE = '#3f7dff';

    var chrome = function (s, cx, cy, r) {
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + (r + 20) + '" fill="url(#p-chrome)" filter="url(#f-shadow)"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + (r + 6) + '" fill="#111"/>');
        s.push('<circle cx="' + cx + '" cy="' + cy + '" r="' + r + '" fill="url(#p-face)"/>');
    };

    var small = function (k, s, o) {
        chrome(s, o.cx, o.cy, 100);
        s.push('<g class="lit">' + k.dial({
            id: o.id, cx: o.cx, cy: o.cy, r: 92, min: o.min, max: o.max, a0: -120, a1: 120,
            major: o.major, minor: o.minor, label: o.label, labelSize: 22, labelR: 62, labelWeight: 600,
            majorColor: TXT, minorColor: '#9a9a9a', labelColor: TXT, majorLen: 14, minorLen: 8, majorW: 3, minorW: 1.5,
            fmt: o.fmt, zones: o.zones
        }) + '</g>');
        s.push(k.text(o.cx, o.cy + 52, o.title, { size: 16, anchor: 'middle', fill: DIM, weight: 700, ls: 1 }));
        s.push(k.needle(o.id, o.cx, o.cy, -120, { color: RED, len: 86, tail: 16, w: 7, tip: 2, hub: 12, hubColor: '#151515', hubStroke: '#777' }));
    };

    var build = function (k) {
        var s = [];
        s.push('<defs>' +
            '<linearGradient id="p-bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#232323"/><stop offset="1" stop-color="#0b0b0b"/></linearGradient>' +
            '<pattern id="p-grain" width="6" height="6" patternUnits="userSpaceOnUse"><rect width="6" height="6" fill="#141414"/><circle cx="2" cy="2" r="0.8" fill="#1c1c1c"/></pattern>' +
            '<linearGradient id="p-chrome" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="0.3" stop-color="#8e8e8e"/><stop offset="0.5" stop-color="#f2f2f2"/><stop offset="0.75" stop-color="#5a5a5a"/><stop offset="1" stop-color="#d6d6d6"/></linearGradient>' +
            '<radialGradient id="p-face" cx="50%" cy="40%" r="65%"><stop offset="0" stop-color="#1d1d1d"/><stop offset="1" stop-color="#030303"/></radialGradient>' +
            '</defs>');
        s.push('<rect width="1920" height="720" rx="30" fill="url(#p-grain)"/>');
        s.push('<rect width="1920" height="720" rx="30" fill="url(#p-bg)" opacity="0.6"/>');

        small(k, s, { id: 'oilG', cx: 175, cy: 210, min: 0, max: 100, major: 20, minor: 10, label: 20, title: tr('МАСЛО PSI', 'OIL PSI'), zones: [{ from: 0, to: 10, color: RED, w: 6, r: 89 }] });
        small(k, s, { id: 'waterG', cx: 175, cy: 490, min: 100, max: 250, major: 50, minor: 10, label: 50, title: 'WATER °F', zones: [{ from: 220, to: 250, color: RED, w: 6, r: 89 }] });
        small(k, s, { id: 'fuelG', cx: 1745, cy: 210, min: 0, max: 1, major: 0.25, minor: 0.125, label: 0.5, title: tr('ТОПЛИВО', 'FUEL'), fmt: function (v) { return v === 0 ? 'E' : (v === 1 ? 'F' : '½'); }, zones: [{ from: 0, to: 0.15, color: RED, w: 6, r: 89 }] });
        small(k, s, { id: 'airG', cx: 1745, cy: 490, min: 0, max: 150, major: 50, minor: 10, label: 50, title: tr('ВОЗДУХ PSI', 'AIR PSI'), zones: [{ from: 0, to: 65, color: RED, w: 6, r: 89 }] });

        chrome(s, 540, 330, 236);
        s.push('<g class="lit">' + k.dial({
            id: 'rpm', cx: 540, cy: 330, r: 226, min: 0, max: 3000, a0: -135, a1: 135,
            major: 500, minor: 100, label: 500, labelSize: 40, labelR: 160, labelWeight: 700, fmt: function (v) { return v / 100; },
            majorColor: TXT, minorColor: '#a0a0a0', labelColor: TXT, majorLen: 26, minorLen: 13, majorW: 5,
            zones: [{ from: 2100, to: 3000, color: RED, w: 9, r: 220 }]
        }) + '</g>');
        s.push(k.text(540, 270, 'RPM x100', { size: 20, anchor: 'middle', fill: DIM, weight: 700 }));
        s.push(k.text(540, 430, '0', { id: 'c-rpmVal', size: 30, anchor: 'middle', fill: AMBER, family: 'Consolas, monospace', cls: 'lit' }));

        chrome(s, 1380, 330, 236);
        s.push('<g class="lit">' + k.dial({
            id: 'spd', cx: 1380, cy: 330, r: 226, min: 0, max: 90, a0: -135, a1: 135,
            major: 10, minor: 2, label: 10, labelSize: 40, labelR: 170, labelWeight: 700,
            majorColor: TXT, minorColor: '#a0a0a0', labelColor: TXT, majorLen: 26, minorLen: 13, majorW: 5
        }) + '</g>');
        s.push('<g class="lit">' + k.dial({
            id: 'kmhScale', cx: 1380, cy: 330, r: 126, min: 0, max: 90 / 0.621371, a0: -135, a1: 135,
            major: 20, minor: 10, label: 20, labelSize: 20, labelR: 104,
            majorColor: RED, minorColor: '#7a2a26', labelColor: RED, majorLen: 10, minorLen: 6, majorW: 2
        }) + '</g>');
        s.push(k.text(1380, 270, 'MPH', { size: 22, anchor: 'middle', fill: DIM, weight: 700 }));
        s.push(k.text(1380, 292, tr('км/ч', 'km/h'), { size: 16, anchor: 'middle', fill: RED }));
        s.push(k.text(1380, 430, '0', { id: 'c-speedVal', size: 30, anchor: 'middle', fill: AMBER, family: 'Consolas, monospace', cls: 'lit' }));

        var nd = { color: RED, len: 214, tail: 40, w: 12, tip: 3, hub: 28, hubColor: '#151515', hubStroke: '#8a8a8a', glow: true };
        s.push(k.needle('rpm', 540, 330, -135, nd));
        s.push(k.needle('spd', 1380, 330, -135, nd));

        s.push('<rect x="820" y="140" width="280" height="390" rx="16" fill="#050505" stroke="url(#p-chrome)" stroke-width="5"/>');
        s.push('<g class="lcd" font-family="Consolas, \'Lucida Console\', monospace">');
        s.push('<text x="960" y="190" text-anchor="middle" font-family="Georgia, serif" font-style="italic" font-weight="700" font-size="34" fill="' + RED + '" letter-spacing="2">PETERBILT</text>');
        s.push(k.text(845, 235, '--:--', { id: 'c-clock', size: 26, fill: AMBER }));
        s.push('<text x="1075" y="235" text-anchor="end" font-size="26" fill="' + AMBER + '"><tspan id="c-voltVal">--</tspan>V</text>');
        s.push('<text x="960" y="330" text-anchor="middle" fill="' + AMBER + '"><tspan id="c-gearMode" font-size="36">A</tspan><tspan id="c-gearNum" dx="6" font-size="80" font-weight="700">N</tspan></text>');
        s.push('<text x="845" y="380" font-size="22" fill="' + AMBER + '">' + tr('КРУИЗ', 'CRUISE') + '</text><text x="1075" y="380" text-anchor="end" font-size="26" fill="' + AMBER + '"><tspan id="c-cruise">--</tspan></text>');
        s.push('<text x="845" y="415" font-size="22" fill="' + AMBER + '">' + tr('МИЛИ', 'MILES') + '</text><text x="1075" y="415" text-anchor="end" font-size="26" fill="' + AMBER + '"><tspan id="c-dist">--</tspan></text>');
        s.push('<text x="845" y="450" font-size="22" fill="' + AMBER + '">MPG</text><text x="1075" y="450" text-anchor="end" font-size="26" fill="' + AMBER + '"><tspan id="c-avg">--</tspan></text>');
        s.push('<g class="cl-trip-reset"><rect x="830" y="460" width="260" height="64" fill="transparent"/>' +
            '<text x="845" y="492" font-size="22" fill="' + AMBER + '">' + tr('РЕЙС', 'TRIP') + '</text><text x="1075" y="492" text-anchor="end" font-size="26" fill="' + AMBER + '"><tspan id="c-tripVal">0</tspan></text></g>');
        s.push('<text x="1075" y="520" text-anchor="end" font-size="20" fill="' + AMBER + '" opacity="0.8">ODO <tspan id="c-odo">0</tspan></text>');
        s.push('</g>');

        s.push('<rect x="440" y="610" width="1040" height="76" rx="14" fill="#060606" stroke="#2a2a2a" stroke-width="2"/>');
        var lights = [['blinkerL', 'c-blinkL', GREEN], ['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE],
            ['beacon', 'c-beacon', AMBER], ['hazard', 'c-hazard', RED], ['cruise', 'c-cruiseOn', GREEN], ['parkBrake', 'c-pbrake', RED],
            ['brakeWarn', 'c-air', RED], ['oil', 'c-oil', RED], ['water', 'c-water', RED], ['battery', 'c-batt', RED],
            ['fuel', 'c-fuelWarn', AMBER], ['retarder', 'c-ret', '#fff'], ['motorBrake', 'c-mbrake', '#fff'], ['blinkerR', 'c-blinkR', GREEN]];
        lights.forEach(function (r, i) { s.push(k.warningLight(r[0], 480 + i * 64, 648, r[2], r[1], 0.8, 'dim')); });
        s.push('<g id="c-limit" class="tt" transform="translate(960,80)"><rect x="-38" y="-46" width="76" height="92" rx="8" fill="#fff" stroke="#111" stroke-width="4"/>' +
            k.text(0, -22, tr('СКОРОСТЬ', 'SPEED'), { size: 14, anchor: 'middle', fill: '#111', weight: 700 }) + k.text(0, -6, tr('ЛИМИТ', 'LIMIT'), { size: 14, anchor: 'middle', fill: '#111', weight: 700 }) +
            k.text(0, 32, '--', { id: 'c-limitVal', size: 34, anchor: 'middle', fill: '#111', weight: 800 }) + '</g>');
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {};
        k.setDial('rpm', t.engineRpm);
        k.setDial('spd', k.speed(t));
        k.setText('rpmVal', Math.round((t.engineRpm || 0) / 10) * 10);
        k.setDial('oilG', t.oilPressure);
        k.setDial('waterG', (t.waterTemperature || 0) * 9 / 5 + 32);
        k.setDial('fuelG', k.fuelFrac(t));
        k.setDial('airG', t.airPressure);
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: 1920, height: 720, forceMph: true, build: build, render: render });
})();
