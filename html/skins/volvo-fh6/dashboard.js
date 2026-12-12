(function () {
    var FH6 = {
        greenEconomyBandRpmFrom: 1000,
        greenEconomyBandRpmTo: 1500,

        speedoCenterX: 960,
        speedoCenterY: 470,
        speedoSweepDegreesEachSideOfTop: 119,
        rpmScaleMin: 300,
        rpmScaleMax: 2700,
        rpmScaleXAtMin: 730,
        rpmScaleXAtMax: 1190
    };

    var pol = function (k, r, deg) { return k.polarFromTopClockwise(FH6.speedoCenterX, FH6.speedoCenterY, r, deg); };
    var arc = function (k, r, a0, a1) { return k.arcPath(FH6.speedoCenterX, FH6.speedoCenterY, r, a0, a1); };
    var rpmToScaleX = function (rpm) { return FH6.rpmScaleXAtMin + (rpm - FH6.rpmScaleMin) / (FH6.rpmScaleMax - FH6.rpmScaleMin) * (FH6.rpmScaleXAtMax - FH6.rpmScaleXAtMin); };

    var build = function (k) {
        var cx = FH6.speedoCenterX, cy = FH6.speedoCenterY, i, p, q, s = [], f = k.f;
        var GREEN = '#35d06a', BLUE = '#3f7dff', RED = '#ff3b30', AMBER = '#ffad1f', WHITE = '#e9eef3', GREY = '#8c97a3';
        var vmax = k.mph ? 100 : 140;
        FH6.vmax = vmax;

        s.push('<defs>' +
            '<radialGradient id="g-bg" cx="50%" cy="45%" r="65%">' +
            '<stop offset="0" stop-color="#151a21"/><stop offset="0.55" stop-color="#0b0e12"/><stop offset="1" stop-color="#030405"/></radialGradient>' +
            '<radialGradient id="g-center" cx="50%" cy="50%" r="50%">' +
            '<stop offset="0" stop-color="#1c232c" stop-opacity="0.9"/><stop offset="1" stop-color="#0b0e12" stop-opacity="0"/></radialGradient>' +
            '<linearGradient id="g-accentL" x1="0" y1="1" x2="1" y2="0">' +
            '<stop offset="0" stop-color="#ff6a00" stop-opacity="0"/><stop offset="0.55" stop-color="#ff7a1a"/><stop offset="1" stop-color="#ffb070" stop-opacity="0.15"/></linearGradient>' +
            '<linearGradient id="g-accentR" x1="1" y1="1" x2="0" y2="0">' +
            '<stop offset="0" stop-color="#ff6a00" stop-opacity="0"/><stop offset="0.55" stop-color="#ff7a1a"/><stop offset="1" stop-color="#ffb070" stop-opacity="0.15"/></linearGradient>' +
            '<linearGradient id="g-fuel" x1="0" y1="1" x2="0" y2="0">' +
            '<stop offset="0" stop-color="#1aa35a"/><stop offset="1" stop-color="#3fe08a"/></linearGradient>' +
            '<linearGradient id="g-adblue" x1="0" y1="1" x2="0" y2="0">' +
            '<stop offset="0" stop-color="#1f56d8"/><stop offset="1" stop-color="#4f93ff"/></linearGradient>' +
            '<linearGradient id="g-card" x1="0" y1="0" x2="0" y2="1">' +
            '<stop offset="0" stop-color="#1b2128"/><stop offset="1" stop-color="#11151a"/></linearGradient>' +
            '</defs>');

        s.push('<rect width="1920" height="720" fill="#000"/>');
        s.push('<rect x="20" y="20" width="1880" height="680" rx="34" fill="url(#g-bg)" stroke="#1d232a" stroke-width="2"/>');

        s.push('<g id="c-display">');

        s.push('<circle cx="' + cx + '" cy="' + (cy - 40) + '" r="360" fill="url(#g-center)"/>');

        s.push('<path d="' + arc(k, 447, -FH6.speedoSweepDegreesEachSideOfTop, FH6.speedoSweepDegreesEachSideOfTop) + '" fill="none" stroke="#2a323c" stroke-width="2"/>');
        FH6.ticks = [];
        for (i = 0; i <= vmax; i += 5) {
            var a = -FH6.speedoSweepDegreesEachSideOfTop + (i / vmax) * 2 * FH6.speedoSweepDegreesEachSideOfTop;
            var major = i % 10 === 0;
            p = pol(k, major ? 412 : 428, a);
            q = pol(k, 445, a);
            s.push('<line id="c-tk' + i + '" x1="' + f(p.x) + '" y1="' + f(p.y) + '" x2="' + f(q.x) + '" y2="' + f(q.y) +
                '" stroke="' + (major ? '#d9e0e7' : '#8a95a1') + '" stroke-width="' + (major ? 4 : 2.5) + '" stroke-linecap="round"/>');
            FH6.ticks.push({ id: 'tk' + i, v: i, a: a });
        }
        FH6.nums = [];
        for (i = 0; i <= vmax; i += 10) {
            var an = -FH6.speedoSweepDegreesEachSideOfTop + (i / vmax) * 2 * FH6.speedoSweepDegreesEachSideOfTop;
            p = pol(k, 370, an);
            s.push('<text id="c-n' + i + '" x="' + f(p.x) + '" y="' + f(p.y + 14) + '" text-anchor="middle" font-size="40" font-weight="400" fill="#dfe5eb">' + i + '</text>');
            FH6.nums.push({ id: 'n' + i, v: i, a: an });
        }
        s.push('<g id="c-needle" transform="rotate(' + (-FH6.speedoSweepDegreesEachSideOfTop) + ' ' + cx + ' ' + cy + ')">' +
            '<line x1="' + cx + '" y1="' + (cy - 392) + '" x2="' + cx + '" y2="' + (cy - 472) + '" stroke="#ff2d1a" stroke-width="14" stroke-linecap="round" opacity="0.45" filter="url(#f-soft)"/>' +
            '<line x1="' + cx + '" y1="' + (cy - 392) + '" x2="' + cx + '" y2="' + (cy - 472) + '" stroke="#ff3a24" stroke-width="7" stroke-linecap="round"/>' +
            '</g>');

        s.push('<text id="c-speed" x="' + cx + '" y="268" text-anchor="middle" font-size="128" font-weight="400" fill="#ffffff">0</text>');
        s.push('<text id="c-speedUnit" x="' + (cx + 6) + '" y="306" text-anchor="middle" font-size="26" fill="' + GREY + '">' + k.u.speed + '</text>');

        s.push('<g filter="url(#f-glow)">' +
            '<line x1="600" y1="548" x2="808" y2="352" stroke="url(#g-accentL)" stroke-width="6" stroke-linecap="round"/>' +
            '<line x1="1320" y1="548" x2="1112" y2="352" stroke="url(#g-accentR)" stroke-width="6" stroke-linecap="round"/>' +
            '</g>');
        s.push('<text x="' + (cx + 11) + '" y="396" text-anchor="middle" font-family="Georgia, \'Times New Roman\', serif" font-size="50" letter-spacing="22" fill="#e8ecf0">VOLVO</text>');

        s.push('<text id="c-gear" x="' + cx + '" y="522" text-anchor="middle" fill="#ffffff">' +
            '<tspan id="c-gearMode" font-size="38" fill="#c9d1d9">A</tspan>' +
            '<tspan id="c-gearNum" dx="16" font-size="58">N</tspan></text>');
        s.push('<text id="c-mode" x="805" y="518" text-anchor="middle" font-size="30" font-weight="600" fill="' + GREY + '"></text>');

        for (i = 500; i <= 2500; i += 500) {
            s.push('<text x="' + f(rpmToScaleX(i)) + '" y="584" text-anchor="middle" font-size="34" fill="#d5dce3">' + (i / 100) + '</text>');
        }
        s.push('<rect id="c-eco" x="' + f(rpmToScaleX(FH6.greenEconomyBandRpmFrom)) + '" y="608" width="' + f(rpmToScaleX(FH6.greenEconomyBandRpmTo) - rpmToScaleX(FH6.greenEconomyBandRpmFrom)) + '" height="5" fill="' + GREEN + '" opacity="0.85"/>');
        s.push('<rect id="c-redzone" x="' + f(rpmToScaleX(2300)) + '" y="608" width="' + f(rpmToScaleX(FH6.rpmScaleMax) - rpmToScaleX(2300)) + '" height="5" fill="' + RED + '" opacity="0.8"/>');
        for (i = FH6.rpmScaleMin; i <= FH6.rpmScaleMax; i += 100) {
            var big = i % 500 === 0;
            s.push('<line x1="' + f(rpmToScaleX(i)) + '" y1="' + (big ? 616 : 620) + '" x2="' + f(rpmToScaleX(i)) + '" y2="630" stroke="' + (big ? '#c9d1d9' : '#5b6672') + '" stroke-width="' + (big ? 3 : 2) + '"/>');
        }
        s.push('<g id="c-rpmMarker" transform="translate(' + f(rpmToScaleX(FH6.rpmScaleMin)) + ',0)">' +
            '<rect x="-6" y="592" width="12" height="46" rx="3" fill="#ff2d1a" opacity="0.45" filter="url(#f-soft)"/>' +
            '<rect x="-3" y="594" width="6" height="42" rx="2" fill="#ff3a24"/></g>');

        var fa0 = -110, fa1 = -80;
        s.push('<path d="' + arc(k, 500, fa0, fa1) + '" fill="none" stroke="#1f262e" stroke-width="12" stroke-linecap="butt"/>');
        s.push('<path id="c-fuelArc" d="' + arc(k, 500, fa0, fa1) + '" pathLength="100" stroke-dasharray="0 100" fill="none" stroke="url(#g-fuel)" stroke-width="12"/>');
        s.push('<path d="' + arc(k, 500, -fa0, -fa1) + '" fill="none" stroke="#1f262e" stroke-width="12"/>');
        s.push('<path id="c-adblueArc" d="' + arc(k, 500, -fa0, -fa1) + '" pathLength="100" stroke-dasharray="0 100" fill="none" stroke="url(#g-adblue)" stroke-width="12"/>');
        for (i = 0; i <= 4; i++) {
            var ta = fa0 + (fa1 - fa0) * i / 4;
            p = pol(k, 510, ta); q = pol(k, 522, ta);
            s.push('<line x1="' + f(p.x) + '" y1="' + f(p.y) + '" x2="' + f(q.x) + '" y2="' + f(q.y) + '" stroke="#6d7884" stroke-width="2"/>');
            p = pol(k, 510, -ta); q = pol(k, 522, -ta);
            s.push('<line x1="' + f(p.x) + '" y1="' + f(p.y) + '" x2="' + f(q.x) + '" y2="' + f(q.y) + '" stroke="#6d7884" stroke-width="2"/>');
        }
        s.push('<text id="c-fuelPct" x="408" y="612" text-anchor="end" font-size="34" fill="#e3e8ed">--%</text>');
        s.push(k.icon('fuel', 438, 600, GREY, 'c-fuelIcon', 0.8));
        s.push('<text x="438" y="636" text-anchor="middle" font-size="15" fill="' + GREY + '">' + tr('Дизель', 'Diesel') + '</text>');
        s.push(k.icon('adblue', 1482, 600, GREY, null, 0.8));
        s.push('<text x="1482" y="636" text-anchor="middle" font-size="15" fill="' + GREY + '">AdBlue</text>');
        s.push('<text id="c-adbluePct" x="1512" y="612" text-anchor="start" font-size="34" fill="#e3e8ed">--%</text>');

        s.push('<rect x="95" y="190" width="320" height="350" rx="14" fill="url(#g-card)" stroke="#252c34" stroke-width="2"/>');
        s.push(k.icon('consumption', 145, 258, GREY, null, 0.9));
        s.push('<text x="190" y="272" font-size="44" fill="#eef2f5"><tspan id="c-avg">--</tspan><tspan font-size="20" fill="' + GREY + '" dx="8">' + k.u.cons + '</tspan></text>');
        s.push('<line x1="120" y1="310" x2="390" y2="310" stroke="#252c34" stroke-width="2"/>');
        s.push(k.icon('fuel', 145, 365, GREY, null, 0.9));
        s.push('<text x="190" y="380" font-size="44" fill="#eef2f5"><tspan id="c-fuelAmount">--</tspan><tspan font-size="20" fill="' + GREY + '" dx="8">' + k.u.volLong + '</tspan></text>');
        s.push('<line x1="120" y1="418" x2="390" y2="418" stroke="#252c34" stroke-width="2"/>');
        s.push(k.icon('range', 145, 472, GREY, null, 0.9));
        s.push('<text x="190" y="488" font-size="44" fill="#eef2f5"><tspan id="c-range">--</tspan><tspan font-size="20" fill="' + GREY + '" dx="8">' + k.u.dist + '</tspan></text>');

        s.push('<rect x="1505" y="190" width="320" height="350" rx="14" fill="url(#g-card)" stroke="#252c34" stroke-width="2"/>');
        s.push(k.icon('road', 1555, 245, GREY, null, 0.9));
        s.push('<text x="1600" y="260" font-size="40" fill="#eef2f5"><tspan id="c-dist">--</tspan><tspan font-size="20" fill="' + GREY + '" dx="8">' + k.u.dist + '</tspan></text>');
        s.push('<rect x="1540" y="283" width="250" height="6" rx="3" fill="#2a323b"/>');
        s.push('<rect id="c-routeBar" x="1540" y="283" width="0" height="6" rx="3" fill="#e9eef3"/>');
        s.push('<path id="c-routeTri" d="M0,-8 L7,4 L-7,4 Z" transform="translate(1540,274) rotate(180)" fill="#e9eef3"/>');
        s.push('<line x1="1530" y1="310" x2="1800" y2="310" stroke="#252c34" stroke-width="2"/>');
        s.push(k.icon('cruise', 1555, 362, GREY, 'c-cruiseIcon', 0.9));
        s.push('<text x="1600" y="380" font-size="48" fill="#eef2f5"><tspan id="c-cruise">--</tspan><tspan font-size="20" fill="' + GREY + '" dx="8">' + k.u.speed + '</tspan></text>');
        s.push('<line x1="1530" y1="418" x2="1800" y2="418" stroke="#252c34" stroke-width="2"/>');
        s.push(k.icon('pin', 1555, 470, GREEN, null, 0.95));
        s.push('<text x="1600" y="462" font-size="20" fill="' + GREY + '">ETA</text>');
        s.push('<text x="1600" y="500" font-size="40" fill="#eef2f5"><tspan id="c-eta">--:--</tspan><tspan font-size="20" fill="' + GREY + '" dx="8">h</tspan></text>');

        s.push('<text x="70" y="110" font-size="36" fill="#e3e8ed"><tspan id="c-temp">--</tspan><tspan font-size="24" fill="' + GREY + '">' + k.u.temp + '</tspan></text>');
        s.push(k.warningLight('blinkerL', 235, 98, GREEN, 'c-blinkL'));
        s.push(k.warningLight('parking', 300, 98, GREEN, 'c-park'));
        s.push(k.warningLight('lowBeam', 362, 98, GREEN, 'c-low'));
        s.push(k.warningLight('highBeam', 424, 98, BLUE, 'c-high'));
        s.push(k.warningLight('beacon', 486, 98, AMBER, 'c-beacon'));
        s.push(k.warningLight('hazard', 552, 98, RED, 'c-hazard'));

        s.push('<g id="c-limit" class="tt" transform="translate(1290,98)">' +
            '<circle r="36" fill="#0b0d10" stroke="#e1251b" stroke-width="7"/>' +
            '<text id="c-limitVal" y="12" text-anchor="middle" font-size="32" font-weight="700" fill="#ffffff">--</text></g>');

        s.push(k.warningLight('parkBrake', 1390, 98, RED, 'c-pbrake'));
        s.push(k.warningLight('brakeWarn', 1452, 98, RED, 'c-air'));
        s.push(k.warningLight('oil', 1514, 98, RED, 'c-oil'));
        s.push(k.warningLight('water', 1576, 98, RED, 'c-water'));
        s.push(k.warningLight('battery', 1638, 98, RED, 'c-batt'));
        s.push(k.warningLight('fuel', 1698, 98, AMBER, 'c-fuelWarn'));
        s.push(k.warningLight('retarder', 1756, 98, WHITE, 'c-ret'));
        s.push(k.warningLight('blinkerR', 1840, 98, GREEN, 'c-blinkR'));
        s.push(k.warningLight('motorBrake', 1756, 150, WHITE, 'c-mbrake'));

        s.push(k.icon('rest', 112, 666, GREY, null, 0.85));
        s.push('<text id="c-rest" x="140" y="678" font-size="32" fill="#e3e8ed">--:--</text>');
        s.push('<text id="c-clock" x="300" y="678" font-size="32" fill="#e3e8ed">--:--</text>');
        s.push('<g id="c-trip" class="cl-trip-reset"><rect x="1470" y="640" width="200" height="56" fill="transparent"/>' +
            '<text x="1650" y="678" text-anchor="end" font-size="32" fill="#e3e8ed"><tspan id="c-tripVal">0</tspan>' +
            '<tspan font-size="18" fill="' + GREY + '" dx="4">' + k.u.dist + '</tspan>' +
            '<tspan font-size="18" fill="' + GREY + '" dx="6">T1</tspan></text></g>');
        s.push('<text x="1855" y="678" text-anchor="end" font-size="32" fill="#e3e8ed"><tspan id="c-odo">0</tspan>' +
            '<tspan font-size="18" fill="' + GREY + '" dx="4">' + k.u.dist + '</tspan></text>');

        s.push('</g>');
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {}, nav = data.navigation || {}, x = data.derived || {};
        var kmToUnit = k.kmToCurrentUnit;

        k.setAttr('display', 'class', k.on ? '' : 'off');
        if (!k.on) return;

        var speed = k.speed(t);
        var a = -FH6.speedoSweepDegreesEachSideOfTop + Math.min(speed, FH6.vmax) / FH6.vmax * 2 * FH6.speedoSweepDegreesEachSideOfTop;
        k.setAttr('needle', 'transform', 'rotate(' + a.toFixed(2) + ' ' + FH6.speedoCenterX + ' ' + FH6.speedoCenterY + ')');
        k.setText('speed', String(Math.round(speed)));

        var i, o, it;
        for (i = 0; i < FH6.nums.length; i++) {
            it = FH6.nums[i];
            o = Math.max(0.16, 1 - Math.abs(it.v - speed) / (FH6.vmax * 0.32));
            k.setAttr(it.id, 'opacity', o.toFixed(2));
        }
        for (i = 0; i < FH6.ticks.length; i++) {
            it = FH6.ticks[i];
            o = Math.max(0.22, 1 - Math.abs(it.v - speed) / (FH6.vmax * 0.4));
            k.setAttr(it.id, 'opacity', o.toFixed(2));
        }

        var limit = Math.round((nav.speedLimit || 0) * kmToUnit);
        k.toggle('limit', limit > 0);
        if (limit > 0) k.setText('limitVal', String(limit));
        k.setAttr('speed', 'fill', (limit > 0 && speed > limit + 2) ? '#ffad1f' : '#ffffff');

        var g = k.gearDisplay(t);
        k.setText('gearMode', g.mode);
        k.setText('gearNum', g.num);
        var ret = Math.round(t.retarderBrake || 0);
        k.setText('mode', ret > 0 ? 'R' + ret : (t.motorBrakeOn ? 'EB' : ''));

        var rpm = Math.max(FH6.rpmScaleMin, Math.min(FH6.rpmScaleMax, t.engineRpm || 0));
        k.setAttr('rpmMarker', 'transform', 'translate(' + rpmToScaleX(rpm).toFixed(1) + ',0)');
        if (t.engineRpmMax > 0) {
            var rz = Math.min(FH6.rpmScaleMax, t.engineRpmMax * 0.92);
            k.setAttr('redzone', 'x', rpmToScaleX(rz).toFixed(1));
            k.setAttr('redzone', 'width', Math.max(0, rpmToScaleX(FH6.rpmScaleMax) - rpmToScaleX(rz)).toFixed(1));
        }

        var fuelFrac = k.fuelFrac(t);
        k.setArc('fuelArc', fuelFrac);
        k.setAttr('fuelArc', 'stroke', t.fuelWarningOn ? '#ffad1f' : 'url(#g-fuel)');
        k.setText('fuelPct', t.fuelCapacity > 0 ? Math.round(fuelFrac * 100) + '%' : '--%');
        var adFrac = k.adblueFrac(t);
        k.setArc('adblueArc', adFrac);
        k.setText('adbluePct', t.adblueCapacity > 0 ? Math.round(adFrac * 100) + '%' : '--%');

        k.setText('avg', k.averageConsumptionText(t));
        k.setText('fuelAmount', String(Math.round(k.vol(t.fuel))));
        var range = k.fuelRangeOrNull(t);
        k.setText('range', range !== null ? String(Math.round(range)) : '--');

        k.setText('dist', k.routeDistanceText(nav.estimatedDistance));
        var prog = x.routeProgress || 0;
        k.setAttr('routeBar', 'width', (250 * prog).toFixed(1));
        k.setAttr('routeTri', 'transform', 'translate(' + (1540 + 250 * prog).toFixed(1) + ',274) rotate(180)');
        k.setText('cruise', t.cruiseControlOn ? String(Math.round((t.cruiseControlSpeed || 0) * kmToUnit)) : '--');
        k.setAttr('cruiseIcon', 'opacity', t.cruiseControlOn ? '1' : '0.45');
        k.setText('eta', x.eta || '--:--');

        k.setText('temp', String(Math.round(k.temp(t.waterTemperature))));
        k.updateStandardWarningLights(data);

        k.setText('rest', x.rest || '--:--');
        k.setText('clock', x.clock || '--:--');
        k.setText('tripVal', String(Math.round((x.trip || 0) * kmToUnit)));
        k.setText('odo', String(Math.floor((t.odometer || 0) * kmToUnit)));
    };

    Cluster.create({
        width: 1920,
        height: 720,
        forceMph: false,
        build: build,
        render: render
    });
})();
