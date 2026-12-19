var Cluster = (function () {
    'use strict';

    var K = {};
    var LEGACY_VOLVO_FH6_TRIP_STORAGE_KEY = 'fh6.tripStart';
    var Telemetry = Funbit.Ets.Telemetry;

    K.f = function (n) {
        return (Math.round(n * 10) / 10).toString();
    };

    K.pad2 = function (n) {
        return (n < 10 ? '0' : '') + n;
    };

    K.clamp = function (v, a, b) {
        return Math.max(a, Math.min(b, v));
    };

    K.esc = function (s) {
        return String(s === undefined || s === null ? '' : s)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    };

    K.polarFromTopClockwise = function (cx, cy, r, deg) {
        var a = deg * Math.PI / 180;
        return { x: cx + r * Math.sin(a), y: cy - r * Math.cos(a) };
    };

    K.arcPath = function (cx, cy, r, a0, a1) {
        var p0 = K.polarFromTopClockwise(cx, cy, r, a0), p1 = K.polarFromTopClockwise(cx, cy, r, a1);
        var large = Math.abs(a1 - a0) > 180 ? 1 : 0;
        var sweep = a1 > a0 ? 1 : 0;
        return 'M' + K.f(p0.x) + ',' + K.f(p0.y) +
            ' A' + r + ',' + r + ' 0 ' + large + ',' + sweep + ' ' + K.f(p1.x) + ',' + K.f(p1.y);
    };

    K.gameDateToTotalMinutes = function (iso) {
        var m = /(\d+)-(\d+)-(\d+)T(\d+):(\d+):(\d+)/.exec(iso || '');
        if (!m) return null;
        return (parseInt(m[3], 10) - 1) * 1440 + parseInt(m[4], 10) * 60 + parseInt(m[5], 10);
    };

    K.gameDateToClockHHMM = function (iso) {
        var m = /T(\d+):(\d+)/.exec(iso || '');
        return m ? m[1] + ':' + m[2] : '--:--';
    };

    K.gameDateToWeekdaySundayZero = function (iso) {
        var m = /(\d+)-(\d+)-(\d+)T/.exec(iso || '');
        return m ? (parseInt(m[3], 10)) % 7 : null;
    };

    K.minutesToHM = function (min) {
        if (min === null || min < 0) return '--:--';
        return Math.floor(min / 60) + ':' + K.pad2(min % 60);
    };

    K.hzSeen = 0;
    K.hazard = function (data) {
        var t = data.truck || {}, g = data.game || {}, now = Date.now();
        if (!g.connected) { K.hzSeen = 0; return { active: false, lit: false }; }
        var both = !!(t.blinkerLeftOn && t.blinkerRightOn);
        var lever = !!(t.blinkerLeftActive && t.blinkerRightActive);
        if (both || lever) K.hzSeen = now;
        var active = !!K.hzSeen && now - K.hzSeen < 1200;
        return { active: active, lit: active && both };
    };

    function Ctx(def) {
        this.def = def;
        this.W = def.width || 1920;
        this.H = def.height || 720;
        this.el = {};
        this.last = {};
        this.dials = {};
        this.bars = {};
        this.mph = !!def.forceMph;
        this.on = false;
        this.routeMax = 0;
        this.setUnits();
    }
    K.Ctx = Ctx;

    Ctx.prototype.updateStandardWarningLights = function (data) {
        var t = data.truck || {};
        var ret = Math.round(t.retarderBrake || 0);
        this.toggle('blinkL', t.blinkerLeftOn);
        this.toggle('blinkR', t.blinkerRightOn);
        this.toggle('hazard', K.hazard(data).lit);
        this.toggle('park', t.lightsParkingOn);
        this.toggle('low', t.lightsBeamLowOn);
        this.toggle('high', t.lightsBeamHighOn);
        this.toggle('beacon', t.lightsBeaconOn);
        this.toggle('pbrake', t.parkBrakeOn);
        this.toggle('air', t.airPressureWarningOn || t.airPressureEmergencyOn);
        this.toggle('oil', t.oilPressureWarningOn);
        this.toggle('water', t.waterTemperatureWarningOn);
        this.toggle('batt', t.batteryVoltageWarningOn);
        this.toggle('fuelWarn', t.fuelWarningOn);
        this.toggle('adblueWarn', t.adblueWarningOn);
        this.toggle('ret', ret > 0);
        if (ret > 0) this.setText('retLevel', 'R' + ret);
        this.toggle('mbrake', t.motorBrakeOn);
        this.toggle('cruiseOn', t.cruiseControlOn);
        this.toggle('wipersOn', t.wipersOn);
        this.toggle('engineOn', t.engineOn);
        this.toggle('trailerOn', K.trailerAttached(data));
    };

    K.weekdays = tr(['Вс','Пн','Вт','Ср','Чт','Пт','Сб'], ['Sun','Mon','Tue','Wed','Thu','Fri','Sat']);

    Ctx.prototype.fillStandardTextsAndWarningLights = function (data) {
        var t = data.truck || {}, nav = data.navigation || {}, x = data.derived || {}, job = data.job || {};
        var kmToUnit = this.kmToCurrentUnit, el = this.el, g;
        if (el.speedVal) this.setText('speedVal', Math.round(this.speed(t)));
        if (el.gearText || el.gearNum || el.gearMode) {
            g = this.gearDisplay(t);
            this.setText('gearText', g.text);
            this.setText('gearNum', g.num);
            this.setText('gearMode', g.mode);
        }
        this.setText('odo', Math.floor((t.odometer || 0) * kmToUnit));
        this.setText('tripVal', ((x.trip || 0) * kmToUnit).toFixed(1));
        this.setText('clock', x.clock || '--:--');
        if (el.weekday) this.setText('weekday', x.weekday === null || x.weekday === undefined ? '' : K.weekdays[x.weekday]);
        this.setText('rest', x.rest || '--:--');
        this.setText('eta', x.eta || '--:--');
        this.setText('jobLeft', x.jobLeft || '--:--');
        this.setText('deadline', x.deadline || '--:--');
        this.setText('dist', this.routeDistanceText(nav.estimatedDistance));
        this.setText('cruise', t.cruiseControlOn ? Math.round((t.cruiseControlSpeed || 0) * kmToUnit) : '--');
        this.setText('temp', Math.round(this.temp(t.waterTemperature)));
        this.setText('oilTemp', Math.round(this.temp(t.oilTemperature)));
        this.setText('fuelPct', t.fuelCapacity > 0 ? Math.round(this.fuelFrac(t) * 100) + '%' : '--%');
        this.setText('fuelAmount', Math.round(this.vol(t.fuel)));
        this.setText('avg', this.averageConsumptionText(t));
        var r = this.fuelRangeOrNull(t);
        this.setText('range', r !== null ? Math.round(r) : '--');
        this.setText('adbluePct', t.adblueCapacity > 0 ? Math.round(this.adblueFrac(t) * 100) + '%' : '--%');
        var limit = Math.round((nav.speedLimit || 0) * kmToUnit);
        this.toggle('limit', limit > 0);
        if (limit > 0) this.setText('limitVal', limit);
        var air = this.press(t.airPressure);
        this.setText('airVal', this.mph ? Math.round(air) : air.toFixed(1));
        this.setText('voltVal', (t.batteryVoltage || 0).toFixed(1));
        var oil = this.press(t.oilPressure);
        this.setText('oilPress', this.mph ? Math.round(oil) : oil.toFixed(1));
        if (el.jobFrom || el.jobTo || el.income) {
            var has = !!job.destinationCity;
            this.setText('jobFrom', has ? job.sourceCity + (job.sourceCompany ? ' · ' + job.sourceCompany : '') : tr('Без груза', 'No cargo'));
            this.setText('jobTo', has ? job.destinationCity + (job.destinationCompany ? ' · ' + job.destinationCompany : '') : '—');
            this.setText('income', has ? this.gameCurrencyText(job.income) : '—');
        }
        if (el.cargoName) this.setText('cargoName', K.cargoName(data) || '—');
        if (el.truckName) this.setText('truckName', ((t.make || '') + ' ' + (t.model || '')).trim() || '—');
        this.updateStandardWarningLights(data);
    };

    K.cargoName = function (data) {
        var c = data.cargo || {}, tr = data.trailer1 || data.trailer || {};
        return c.cargo || tr.cargo || tr.name || '';
    };

    K.trailerAttached = function (data) {
        var g = data.game || {};
        return !!g.connected && !!((data.trailer1 && data.trailer1.attached) || (data.trailer && data.trailer.attached));
    };

    K.overrides = null;

    K.create = function (def) {
        var o = K.overrides || {};
        for (var n in o) {
            if (o.hasOwnProperty(n)) def[n] = o[n];
        }
        K.overrides = null;
        var ctx = new Ctx(def);
        K.ctx = ctx;

        var D = Telemetry.Dashboard.prototype;
        D.initialize = function (skinConfig) { K.init(ctx, skinConfig); };
        D.filter = function (data) { return K.filter(ctx, data); };
        D.render = function (data) { K.render(ctx, data); };
        return ctx;
    };

    K.useBaseSkinWithOverrides = function (base, overrides) {
        K.overrides = overrides || {};
        $.ajax({
            url: Telemetry.Configuration.getInstance().getSkinResourceUrl({ name: base }, 'dashboard.js'),
            dataType: 'script',
            async: false
        });
    };

    K.init = function (ctx, skinConfig) {
        document.documentElement.className += ' cl-kit';
        ctx.skinConfig = skinConfig;
        ctx.mph = !!ctx.def.forceMph;
        ctx.setUnits();

        var vp = document.querySelector('meta[name=viewport]');
        if (!vp) {
            vp = document.createElement('meta');
            vp.name = 'viewport';
            document.head.appendChild(vp);
        }
        vp.setAttribute('content', 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no, viewport-fit=contain');

        if (ctx.def.className) $('.dashboard').addClass(ctx.def.className);
        K.rebuild(ctx);
        if (ctx.def.keys !== false) K.keys.build(ctx);
        K.layout(ctx);
        document.addEventListener('controlsvisibilitychange', function () { K.layout(ctx); });
        if (ctx.def.init) ctx.def.init(ctx, skinConfig);

        var relayoutAfterRotateOrResize = function () {
            if (K.layoutRaf) return;
            K.layoutRaf = setTimeout(function () {
                K.layoutRaf = 0;
                K.layout(ctx);
            }, 30);
        };
        $(window).off('resize orientationchange');
        $(window).on('resize orientationchange', function () {
            relayoutAfterRotateOrResize();
            setTimeout(relayoutAfterRotateOrResize, 350);
        });
        if (window.visualViewport) window.visualViewport.addEventListener('resize', relayoutAfterRotateOrResize);
        setInterval(function () {
            var d = document.querySelector('.dashboard'), L = K.layoutInfo;
            if (d && (!L || d.clientWidth !== L.w || d.clientHeight !== L.h)) relayoutAfterRotateOrResize();
        }, 500);

        $('#cl-cluster').on('click', function () {
            location.assign('/');
        });
    };

    K.rebuild = function (ctx) {
        var root = document.getElementById('cl-root');
        if (!root) return;
        ctx.dials = {};
        ctx.bars = {};
        root.innerHTML = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ' + ctx.W + ' ' + ctx.H + '" width="' + ctx.W + '" height="' + ctx.H + '">' +
            K.sharedSvgFilterDefs() + ctx.def.build(ctx) + '</svg>';
        ctx.svg = root.firstChild;
        ctx.el = {};
        ctx.last = {};
        var all = root.querySelectorAll('[id]');
        for (var i = 0; i < all.length; i++) {
            ctx.el[all[i].id.replace(/^c-/, '')] = all[i];
        }
        $(root).find('.cl-trip-reset').on('click', function (e) {
            e.stopPropagation();
            K.tripReset = true;
        });
        if (ctx.def.afterBuild) ctx.def.afterBuild(ctx);
    };

    K.tripKey = 'cl.tripStart';
    K.readTrip = function () {
        var v = NaN;
        try {
            v = parseFloat(localStorage.getItem(K.tripKey));
            if (isNaN(v)) v = parseFloat(localStorage.getItem(LEGACY_VOLVO_FH6_TRIP_STORAGE_KEY));
        } catch (e) { v = K.tripStart; }
        return isNaN(v) ? K.tripStart : v;
    };

    K.filter = function (ctx, data) {
        var t = data.truck || {}, g = data.game || {}, nav = data.navigation || {}, job = data.job || {};
        var x = {};

        var wantMph = !!ctx.def.forceMph || g.gameName === 'ATS';
        if (wantMph !== ctx.mph) {
            ctx.mph = wantMph;
            ctx.setUnits();
            K.rebuild(ctx);
        }

        x.clock = g.connected ? K.gameDateToClockHHMM(g.time) : '--:--';
        x.weekday = g.connected ? K.gameDateToWeekdaySundayZero(g.time) : null;
        x.rest = g.connected ? K.minutesToHM(K.gameDateToTotalMinutes(g.nextRestStopTime)) : '--:--';
        var etaMin = K.gameDateToTotalMinutes(nav.estimatedTime);
        x.eta = (nav.estimatedDistance > 0 && etaMin !== null) ? K.minutesToHM(etaMin) : '--:--';
        var remMin = K.gameDateToTotalMinutes(job.remainingTime);
        x.jobLeft = remMin !== null && job.destinationCity ? K.minutesToHM(remMin) : '--:--';
        x.deadline = job.destinationCity ? K.gameDateToClockHHMM(job.deadlineTime) : '--:--';

        var d = nav.estimatedDistance || 0;
        if (d <= 0) {
            ctx.routeMax = 0;
        } else if (ctx.routeMax === 0 || d > ctx.routeMax * 1.02) {
            ctx.routeMax = d;
        }
        x.routeProgress = ctx.routeMax > 0 ? Math.max(0, Math.min(1, 1 - d / ctx.routeMax)) : 0;

        var odo = t.odometer || 0;
        if (g.connected && odo > 0) {
            var start = K.readTrip();
            if (K.tripReset || isNaN(start) || start > odo) {
                start = odo;
                K.tripStart = odo;
                try { localStorage.setItem(K.tripKey, String(odo)); } catch (e) { }
                K.tripReset = false;
            }
            x.trip = odo - start;
        } else {
            x.trip = 0;
        }

        x.hasJob = !!(job.jobMarket || job.destinationCity);
        data.derived = x;
        if (ctx.def.filter) ctx.def.filter(ctx, data);
        return data;
    };

    K.render = function (ctx, data) {
        if (!ctx.svg) return;
        var t = data.truck || {}, g = data.game || {};
        ctx.on = !!(g.connected && t.electricOn);
        if (ctx.def.keys !== false) K.keys.syncButtonLightsWithGame(data);
        var cls = 'cl-svg' + (ctx.on ? '' : ' cl-off');
        if (ctx.last['@svg'] !== cls) {
            ctx.last['@svg'] = cls;
            ctx.svg.setAttribute('class', cls);
        }
        ctx.def.render(ctx, data);
    };

    K.layout = function (ctx) {
        var dash = document.querySelector('.dashboard');
        var cluster = document.getElementById('cl-cluster');
        var ctrl = document.getElementById('cl-controls');
        var keys = document.getElementById('cl-keys');
        if (!dash || !cluster) return;

        var W = dash.clientWidth || window.innerWidth;
        var H = dash.clientHeight || window.innerHeight;
        var CW = ctx.W, CH = ctx.H;
        var screenMargin = Math.max(4, Math.round(Math.min(W, H) * 0.02));
        var gapBetweenClusterAndKeys = screenMargin;
        var aw = W - 2 * screenMargin, ah = H - 2 * screenMargin;
        var r = function (n) { return Math.round(n) + 'px'; };
        var cs = cluster.style;

        if (!ctrl || !keys || document.documentElement.classList.contains('no-commands') || document.documentElement.classList.contains('controls-hidden')) {
            controlTab.classList.toggle('side', aw / ah > CW / CH);
            var s0 = Math.min(aw / CW, ah / CH);
            cs.left = r((W - CW * s0) / 2); cs.top = r((H - CH * s0) / 2); cs.width = r(CW * s0); cs.height = r(CH * s0);
            document.getElementById('cl-status').style.fontSize = r(Math.max(14, 40 * s0 * CW / 1920));
            dash.className = dash.className.replace(/\s*\bcl-(ready|stack|side)\b/g, '') + ' cl-ready cl-stack';
            K.layoutInfo = { w: W, h: H, mode: 'solo', s: s0, c: 0 };
            return;
        }

        var naturalShapeSize = function (form) {
            keys.className = form;
            return { w: keys.offsetWidth, h: keys.offsetHeight };
        };
        var sz = { row: naturalShapeSize('k-row'), grid3: naturalShapeSize('k-grid3'), grid: naturalShapeSize('k-grid') };

        var cMin = 0.32;
        var cCap = function (s) { return Math.max(s * 1.25 * CW / 1920, 0.6); };

        var plan = function (mode, form) {
            var k = sz[form], side = mode === 'side';
            var s = 0, c = cMin, i;
            for (i = 0; i < 4; i++) {
                c = Math.min(c, side ? ah / k.h : aw / k.w);
                s = side
                    ? Math.min((aw - gapBetweenClusterAndKeys - k.w * c) / CW, ah / CH)
                    : Math.min(aw / CW, (ah - gapBetweenClusterAndKeys - k.h * c) / CH);
                c = Math.max(s * CW / 1920, cMin);
            }
            if (!(s > 0)) return null;
            c = side
                ? Math.min(cCap(s), ah / k.h, (aw - gapBetweenClusterAndKeys - CW * s) / k.w)
                : Math.min(cCap(s), aw / k.w, (ah - gapBetweenClusterAndKeys - CH * s) / k.h);
            if (!(c > 0)) return null;
            return { mode: mode, form: form, k: k, s: s, c: c };
        };

        var best = null, p, i, modes = [
            ['stack', 'row'], ['stack', 'grid3'], ['stack', 'grid'],
            ['side', 'grid'], ['side', 'grid3']
        ];
        for (i = 0; i < modes.length; i++) {
            p = plan(modes[i][0], modes[i][1]);
            if (!p) continue;
            if (!best || p.s > best.s * 1.03 ||
                (p.s >= best.s * 0.97 && p.c > best.c * 1.15)) {
                best = p;
            }
        }
        if (!best) return;

        var s = best.s, c = best.c, k = best.k;
        var cw = CW * s, ch = CH * s, kw = k.w * c, kh = k.h * c;
        var cx, cy, kx, ky;
        if (best.mode === 'side') {
            var tw = cw + gapBetweenClusterAndKeys + kw;
            cx = (W - tw) / 2; kx = cx + cw + gapBetweenClusterAndKeys;
            cy = (H - ch) / 2; ky = (H - kh) / 2;
        } else {
            var th = ch + gapBetweenClusterAndKeys + kh;
            cy = (H - th) / 2; ky = cy + ch + gapBetweenClusterAndKeys;
            cx = (W - cw) / 2; kx = (W - kw) / 2;
        }

        controlTab.classList.toggle('side', best.mode === 'side');
        keys.className = 'k-' + best.form;
        var ks = ctrl.style;
        cs.left = r(cx); cs.top = r(cy); cs.width = r(cw); cs.height = r(ch);
        ks.left = r(kx); ks.top = r(ky); ks.width = r(kw); ks.height = r(kh);
        var tf = 'scale(' + c.toFixed(4) + ')';
        keys.style.webkitTransform = tf;
        keys.style.transform = tf;
        document.getElementById('cl-status').style.fontSize = r(Math.max(14, 40 * s * CW / 1920));

        dash.className = dash.className.replace(/\s*\bcl-(ready|stack|side)\b/g, '') + ' cl-ready cl-' + best.mode;
        K.layoutInfo = { w: W, h: H, mode: best.mode + '/' + best.form, s: s, c: c };
    };

    return K;
})();
