(function () {
    var Y = '#ffcc00', TXT = '#f2f2f2', DIM = '#9a9ea3', BG = '#1a1c1f', LINE = '#2e3236', RED = '#ff4433', GREEN = '#3bd67f', BLUE = '#4d8dff', AMBER = '#ffb020';
    var W = 1920, H = 900;

    var tile = function (s, x, y, w, h, title) {
        s.push('<rect x="' + x + '" y="' + y + '" width="' + w + '" height="' + h + '" rx="14" fill="' + BG + '" stroke="' + LINE + '" stroke-width="2"/>');
        s.push('<rect x="' + x + '" y="' + y + '" width="8" height="' + h + '" rx="4" fill="' + Y + '"/>');
        if (title) s.push('<text x="' + (x + 30) + '" y="' + (y + 40) + '" font-size="22" font-weight="700" letter-spacing="3" fill="' + Y + '">' + title + '</text>');
    };

    var row = function (k, x, y, w, label, id, unit, size) {
        return k.text(x, y, label, { size: 24, fill: DIM }) +
            '<text x="' + (x + w) + '" y="' + y + '" text-anchor="end" font-size="' + (size || 32) + '" fill="' + TXT + '"><tspan id="' + id + '">--</tspan>' +
            (unit ? '<tspan font-size="20" fill="' + DIM + '" dx="6">' + unit + '</tspan>' : '') + '</text>';
    };

    var wear = ['Engine', 'Transmission', 'Cabin', 'Chassis', 'Wheels'];
    var wearPt = { Engine: tr('Мотор', 'Engine'), Transmission: tr('КПП', 'Gearbox'), Cabin: tr('Кабина', 'Cab'), Chassis: tr('Шасси', 'Chassis'), Wheels: tr('Колёса', 'Wheels') };

    var build = function (k) {
        var s = [];
        s.push('<rect width="' + W + '" height="' + H + '" rx="24" fill="#0c0d0f"/>');

        s.push('<rect x="20" y="16" width="1880" height="64" rx="12" fill="#060708" stroke="' + LINE + '" stroke-width="2"/>');
        var lights = [['blinkerL', 'c-blinkL', GREEN], ['parking', 'c-park', GREEN], ['lowBeam', 'c-low', GREEN], ['highBeam', 'c-high', BLUE],
            ['beacon', 'c-beacon', AMBER], ['hazard', 'c-hazard', RED], ['cruise', 'c-cruiseOn', GREEN], ['parkBrake', 'c-pbrake', RED],
            ['brakeWarn', 'c-air', RED], ['oil', 'c-oil', RED], ['water', 'c-water', RED], ['battery', 'c-batt', RED],
            ['fuel', 'c-fuelWarn', AMBER], ['adblue', 'c-adblueWarn', AMBER], ['wipers', 'c-wipersOn', GREEN], ['trailer', 'c-trailerOn', GREEN],
            ['retarder', 'c-ret', '#fff'], ['motorBrake', 'c-mbrake', '#fff'], ['blinkerR', 'c-blinkR', GREEN]];
        lights.forEach(function (r, i) { s.push(k.warningLight(r[0], 70 + i * 98, 48, r[2], r[1], 0.8, 'dim')); });

        tile(s, 20, 100, 620, 250, '');
        s.push('<text x="330" y="270" text-anchor="middle" font-size="170" font-weight="300" fill="' + TXT + '"><tspan id="c-speedVal">0</tspan></text>');
        s.push(k.text(330, 320, k.u.speed, { size: 28, anchor: 'middle', fill: DIM }));
        s.push('<text x="90" y="160" font-size="40" fill="' + Y + '"><tspan id="c-gearMode">A</tspan><tspan id="c-gearNum" dx="6" font-size="56" fill="#fff">N</tspan></text>');
        s.push('<g id="c-limit" class="tt" transform="translate(570,170)"><circle r="44" fill="#fff" stroke="#e1251b" stroke-width="10"/>' +
            k.text(0, 14, '--', { id: 'c-limitVal', size: 38, anchor: 'middle', fill: '#111', weight: 700 }) + '</g>');

        tile(s, 660, 100, 760, 250, tr('МОТОР', 'ENGINE'));
        s.push(k.text(1390, 140, '0', { id: 'c-rpmVal', size: 30, anchor: 'end', fill: TXT }));
        for (var i = 0; i < 30; i++) {
            var c = i < 10 ? '#7a7f85' : (i < 16 ? GREEN : (i < 23 ? Y : RED));
            s.push('<rect id="c-rs' + i + '" class="seg" x="' + (690 + i * 23.5) + '" y="160" width="19" height="56" rx="3" fill="' + c + '"/>');
        }
        s.push(k.text(690, 240, '0', { size: 18, fill: DIM }) + k.text(1395, 240, '3000 rpm', { size: 18, fill: DIM, anchor: 'end' }));
        s.push(k.icon('fuel', 705, 290, DIM, null, 0.7));
        s.push(k.bar({ id: 'fuelBar', x: 735, y: 280, w: 260, h: 20, rx: 10, bg: '#2a2d31', color: Y }));
        s.push(k.text(1035, 300, '--', { id: 'c-fuelPct', size: 28, anchor: 'middle', fill: TXT }));
        s.push(k.icon('adblue', 1085, 290, DIM, null, 0.7));
        s.push(k.bar({ id: 'adBar', x: 1115, y: 280, w: 200, h: 20, rx: 10, bg: '#2a2d31', color: BLUE }));
        s.push(k.text(1390, 300, '--', { id: 'c-adbluePct', size: 28, anchor: 'end', fill: TXT }));

        tile(s, 1440, 100, 460, 250, '');
        s.push(k.text(1670, 215, '--:--', { id: 'c-clock', size: 100, anchor: 'middle', fill: TXT, weight: 300 }));
        s.push(k.text(1670, 255, '', { id: 'c-weekday', size: 28, anchor: 'middle', fill: Y }));
        s.push(k.icon('rest', 1580, 312, DIM, null, 0.75));
        s.push(k.text(1610, 323, '--:--', { id: 'c-rest', size: 30, fill: TXT }));

        tile(s, 20, 370, 940, 250, tr('ДОСТАВКА', 'DELIVERY'));
        s.push(k.icon('flag', 60, 438, GREEN, null, 0.8) + k.text(95, 448, '--', { id: 'c-jobFrom', size: 30, fill: TXT }));
        s.push(k.icon('pin', 60, 490, Y, null, 0.85) + k.text(95, 500, '--', { id: 'c-jobTo', size: 30, fill: TXT }));
        s.push(k.icon('cargo', 60, 542, DIM, null, 0.75) + k.text(95, 552, '--', { id: 'c-cargoName', size: 28, fill: TXT }));
        s.push(row(k, 600, 448, 330, tr('Доход', 'Income'), 'c-income', ''));
        s.push(row(k, 600, 500, 330, tr('Срок', 'Deadline'), 'c-deadline', ''));
        s.push(row(k, 600, 552, 330, tr('Осталось', 'Remaining'), 'c-jobLeft', 'h'));
        s.push(row(k, 600, 600, 330, tr('Масса', 'Weight'), 'c-mass', k.mph ? 'lb' : 't', 28));

        tile(s, 980, 370, 920, 250, tr('МАРШРУТ', 'ROUTE'));
        s.push('<text x="1010" y="490" font-size="90" font-weight="300" fill="' + TXT + '"><tspan id="c-dist">--</tspan><tspan font-size="30" fill="' + DIM + '" dx="10">' + k.u.dist + '</tspan></text>');
        s.push(row(k, 1500, 440, 370, tr('В пути', 'ETA'), 'c-eta', 'h'));
        s.push(row(k, 1500, 490, 370, tr('Круиз', 'Cruise'), 'c-cruise', k.u.speed));
        s.push(k.bar({ id: 'routeBar', x: 1010, y: 560, w: 860, h: 14, rx: 7, bg: '#2a2d31', color: Y }));

        tile(s, 20, 640, 940, 240, tr('ИЗНОС', 'WEAR'));
        wear.forEach(function (w, i) {
            var x = 50 + (i % 3) * 300, y = 725 + Math.floor(i / 3) * 90;
            s.push(k.text(x, y, wearPt[w], { size: 22, fill: DIM }));
            s.push(k.text(x + 260, y, '--', { id: 'c-w' + w, size: 22, anchor: 'end', fill: TXT }));
            s.push(k.bar({ id: 'wb' + w, x: x, y: y + 12, w: 260, h: 10, rx: 5, bg: '#2a2d31', color: GREEN }));
        });
        s.push(k.text(650, 815, tr('Прицеп', 'Trailer'), { size: 22, fill: DIM }) + k.text(910, 815, '--', { id: 'c-wTrailer', size: 22, anchor: 'end', fill: TXT }));
        s.push(k.bar({ id: 'wbTrailer', x: 650, y: 827, w: 260, h: 10, rx: 5, bg: '#2a2d31', color: GREEN }));

        tile(s, 980, 640, 920, 240, tr('ТЯГАЧ', 'TRUCK'));
        s.push(k.text(1010, 720, '--', { id: 'c-truckName', size: 34, fill: TXT, weight: 600 }));
        s.push(row(k, 1010, 772, 400, tr('Средний', 'Average'), 'c-avg', k.u.cons, 28));
        s.push(row(k, 1010, 820, 400, tr('Запас хода', 'Range'), 'c-range', k.u.dist, 28));
        s.push(row(k, 1010, 866, 400, tr('Воздух', 'Air'), 'c-airVal', k.u.press, 28));
        s.push(row(k, 1470, 720, 400, tr('Пробег', 'Odometer'), 'c-odo', k.u.dist, 28));
        s.push('<g class="cl-trip-reset"><rect x="1460" y="740" width="420" height="50" fill="transparent"/>' + row(k, 1470, 772, 400, tr('Рейс T1', 'Trip T1'), 'c-tripVal', k.u.dist, 28) + '</g>');
        s.push(row(k, 1470, 820, 400, tr('Охлаждение', 'Coolant'), 'c-temp', k.u.temp, 28));
        s.push(row(k, 1470, 866, 400, tr('АКБ', 'Battery'), 'c-voltVal', 'V', 28));
        return s.join('');
    };

    var render = function (k, data) {
        var t = data.truck || {}, x = data.derived || {}, trailer = data.trailer1 || data.trailer || {}, c = data.cargo || {};
        var rpm = t.engineRpm || 0;
        k.setText('rpmVal', (Math.round(rpm / 10) * 10) + tr(' об/мин', ' rpm'));
        var n = Math.round(Math.min(rpm, 3000) / 100);
        for (var i = 0; i < 30; i++) k.toggle('rs' + i, i < n);
        k.setBar('fuelBar', k.fuelFrac(t));
        k.setAttr('fuelBar', 'fill', t.fuelWarningOn ? RED : Y);
        k.setBar('adBar', k.adblueFrac(t));
        k.setBar('routeBar', x.routeProgress || 0);
        wear.forEach(function (w) {
            var v = t['wear' + w] || 0;
            k.setText('w' + w, Math.round(v * 100) + '%');
            k.setBar('wb' + w, v);
            k.setAttr('wb' + w, 'fill', v > 0.3 ? RED : (v > 0.1 ? Y : GREEN));
        });
        var tw = trailer.wearChassis !== undefined ? Math.max(trailer.wearChassis || 0, trailer.wearWheels || 0) : (trailer.wear || 0);
        k.setText('wTrailer', trailer.attached ? Math.round(tw * 100) + '%' : '—');
        k.setBar('wbTrailer', trailer.attached ? tw : 0);
        var mass = c.mass || tr.mass || 0;
        k.setText('mass', mass > 0 ? (k.mph ? Math.round(mass * 2.20462).toLocaleString(language) : (mass / 1000).toFixed(1)) : '--');
        k.fillStandardTextsAndWarningLights(data);
    };

    Cluster.create({ width: W, height: H, build: build, render: render });
})();
