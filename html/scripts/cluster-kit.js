var Cluster = (function () {
    'use strict';

    var K = {};
    var MILES_PER_KM = 0.621371;
    var BAR_PER_PSI = 0.0689476;
    var LEGACY_VOLVO_FH6_TRIP_STORAGE_KEY = 'fh6.tripStart';
    var PRIMARY_MOUSE_BUTTON = 0;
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

    K.icons = {
        blinkerL: function (c) {
            return '<path d="M-22,0 L-2,-20 L-2,-9 L20,-9 L20,9 L-2,9 L-2,20 Z" fill="' + c + '"/>';
        },
        hazard: function (c) {
            var s = 'fill="none" stroke="' + c + '" stroke-width="3.5" stroke-linejoin="round"';
            return '<path d="M0,-20 L22,18 L-22,18 Z" ' + s + ' filter="url(#f-glow)"/>' +
                '<path d="M0,-6 L11,12 L-11,12 Z" ' + s + '/>';
        },
        blinkerR: function (c) {
            return '<path d="M22,0 L2,-20 L2,-9 L-20,-9 L-20,9 L2,9 L2,20 Z" fill="' + c + '"/>';
        },
        parking: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M-6,-10 A10,10 0 0,0 -6,10 Z" ' + s + '/>' +
                '<path d="M6,-10 A10,10 0 0,1 6,10 Z" ' + s + '/>' +
                '<path d="M-12,-8 L-20,-12 M-13,0 L-22,0 M-12,8 L-20,12 M12,-8 L20,-12 M13,0 L22,0 M12,8 L20,12" ' + s + '/>';
        },
        lowBeam: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M4,-13 C20,-13 20,13 4,13 Z" ' + s + '/>' +
                '<path d="M-2,-9 L-20,-3 M-2,-1 L-20,5 M-2,7 L-20,13" ' + s + '/>';
        },
        highBeam: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M4,-13 C20,-13 20,13 4,13 Z" ' + s + '/>' +
                '<path d="M-2,-10 L-20,-10 M-2,-3.5 L-20,-3.5 M-2,3.5 L-20,3.5 M-2,10 L-20,10" ' + s + '/>';
        },
        beacon: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M-10,12 L-10,0 A10,10 0 0,1 10,0 L10,12 Z" ' + s + '/>' +
                '<path d="M-14,16 L14,16 M0,-14 L0,-20 M-13,-8 L-18,-12 M13,-8 L18,-12" ' + s + '/>';
        },
        parkBrake: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none"';
            return '<circle r="13" ' + s + '/>' +
                '<path d="M-17,-11 A20,20 0 0,0 -17,11 M17,-11 A20,20 0 0,1 17,11" ' + s + ' stroke-linecap="round"/>' +
                '<text y="7" text-anchor="middle" font-size="19" font-weight="700" fill="' + c + '">P</text>';
        },
        brakeWarn: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none"';
            return '<circle r="13" ' + s + '/>' +
                '<path d="M-17,-11 A20,20 0 0,0 -17,11 M17,-11 A20,20 0 0,1 17,11" ' + s + ' stroke-linecap="round"/>' +
                '<text y="7" text-anchor="middle" font-size="19" font-weight="700" fill="' + c + '">!</text>';
        },
        retarder: function (c) {
            return '<rect x="-21" y="-15" width="42" height="30" rx="5" fill="none" stroke="' + c + '" stroke-width="3"/>' +
                '<text id="c-retLevel" y="7" text-anchor="middle" font-size="19" font-weight="700" fill="' + c + '">R</text>';
        },
        motorBrake: function (c) {
            return '<rect x="-21" y="-15" width="42" height="30" rx="5" fill="none" stroke="' + c + '" stroke-width="3"/>' +
                '<text y="7" text-anchor="middle" font-size="17" font-weight="700" fill="' + c + '">EB</text>';
        },
        oil: function (c) {
            return '<path d="M-20,-2 L-6,-2 L-2,-8 L6,-8 L10,-4 L20,-9 L8,8 L-20,8 Z" fill="none" stroke="' + c + '" stroke-width="3" stroke-linejoin="round"/>' +
                '<path d="M20,0 Q22,5 20,8 Q18,5 20,0 Z" fill="' + c + '"/>';
        },
        water: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M0,-18 L0,6 M0,-12 L7,-12 M0,-5 L7,-5" ' + s + '/>' +
                '<circle cy="9" r="4" fill="' + c + '"/>' +
                '<path d="M-18,16 Q-13,12 -8,16 T2,16 T12,16 T20,16" ' + s + '/>';
        },
        battery: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none"';
            return '<rect x="-18" y="-9" width="36" height="22" rx="2" ' + s + '/>' +
                '<path d="M-12,-9 L-12,-14 M12,-9 L12,-14 M-15,3 L-7,3 M7,3 L15,3 M11,-1 L11,7" ' + s + '/>';
        },
        fuel: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round"';
            return '<rect x="-14" y="-16" width="18" height="32" rx="2" ' + s + '/>' +
                '<path d="M-10,-10 L0,-10 L0,-3 L-10,-3 Z" fill="' + c + '"/>' +
                '<path d="M4,-8 L10,-8 L12,-4 L12,10 A3,3 0 0,0 18,10 L18,-6 L13,-13" ' + s + '/>';
        },
        adblue: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round"';
            return '<rect x="-14" y="-16" width="18" height="32" rx="2" ' + s + '/>' +
                '<path d="M-5,-10 Q-1,-3 -1,0 A4,4 0 0,1 -9,0 Q-9,-3 -5,-10 Z" fill="' + c + '"/>' +
                '<path d="M4,-8 L10,-8 L12,-4 L12,10 A3,3 0 0,0 18,10 L18,-6 L13,-13" ' + s + '/>';
        },
        cruise: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M-16,10 A17,17 0 1,1 16,10" ' + s + '/>' +
                '<path d="M0,2 L9,-9" ' + s + '/><circle cy="2" r="3" fill="' + c + '"/>' +
                '<path d="M-7,14 L7,14" ' + s + '/>';
        },
        road: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<path d="M-7,-16 L-20,16 M7,-16 L20,16" ' + s + '/>' +
                '<path d="M0,-14 L0,-8 M0,-2 L0,4 M0,10 L0,16" ' + s + '/>';
        },
        pin: function (c, hole) {
            return '<path d="M0,20 C-6,10 -14,2 -14,-6 A14,14 0 0,1 14,-6 C14,2 6,10 0,20 Z" fill="' + c + '"/>' +
                '<circle cy="-6" r="5.5" fill="' + (hole || '#12161b') + '"/>';
        },
        consumption: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round"';
            return K.icons.fuel(c) + '<path d="M-22,18 L-22,-18 M-22,18 L-16,18" ' + s + '/>';
        },
        range: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return K.icons.fuel(c) + '<path d="M-24,20 L22,20 M16,15 L22,20 L16,25" ' + s + '/>';
        },
        rest: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round" stroke-linecap="round"';
            return '<path d="M-14,-6 L8,-6 L6,12 L-12,12 Z" ' + s + '/>' +
                '<path d="M8,-2 A6,6 0 0,1 8,8" ' + s + '/>' +
                '<path d="M-8,-12 Q-6,-15 -8,-18 M-2,-12 Q0,-15 -2,-18" ' + s + '/>';
        },
        trailer: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round"';
            return '<rect x="-22" y="-14" width="30" height="20" rx="2" ' + s + '/>' +
                '<path d="M8,2 L14,2" ' + s + '/>' +
                '<circle cx="-14" cy="12" r="4" fill="' + c + '"/><circle cx="-2" cy="12" r="4" fill="' + c + '"/>' +
                '<path d="M14,-6 L22,-6 L22,10 L12,10" ' + s + '/>';
        },
        engine: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round" stroke-linecap="round"';
            return '<path d="M-16,-6 L-10,-6 L-10,-12 L6,-12 L6,-6 L12,-6 L16,-10 L20,-10 L20,10 L16,10 L12,6 L12,12 L-10,12 L-16,6 Z" ' + s + '/>' +
                '<path d="M-22,-4 L-22,6 M-2,-16 L8,-16 M3,-16 L3,-12" ' + s + '/>';
        },
        clock: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<circle r="17" ' + s + '/><path d="M0,-10 L0,0 L8,5" ' + s + '/>';
        },
        cargo: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linejoin="round"';
            return '<path d="M0,-18 L18,-9 L18,11 L0,20 L-18,11 L-18,-9 Z" ' + s + '/>' +
                '<path d="M-18,-9 L0,0 L18,-9 M0,0 L0,20" ' + s + '/>';
        },
        flag: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"';
            return '<path d="M-12,20 L-12,-18" ' + s + '/>' +
                '<path d="M-12,-18 L16,-18 L10,-9 L16,0 L-12,0" fill="' + c + '" stroke="' + c + '" stroke-width="2" stroke-linejoin="round"/>';
        },
        money: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round"';
            return '<circle r="18" ' + s + '/>' +
                '<path d="M7,-8 Q0,-13 -6,-9 Q-10,-4 -2,-1 L3,1 Q10,5 5,10 Q-1,13 -8,8 M0,-15 L0,15" ' + s + '/>';
        },
        wrench: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"';
            return '<path d="M-16,16 L4,-4 A9,9 0 0,1 14,-16 L8,-10 L10,-4 L16,-2 L22,-8 A9,9 0 0,1 10,2 L-10,22 Z" ' + s + ' transform="translate(-3,-3)"/>';
        },
        wipers: function (c) {
            var s = 'stroke="' + c + '" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"';
            return '<path d="M-20,8 Q0,-6 20,8 L16,16 L-16,16 Z" ' + s + '/>' +
                '<path d="M0,14 L-10,-2" ' + s + '/>' +
                '<path d="M-14,-10 Q-10,-18 -6,-10 M2,-12 Q6,-20 10,-12" ' + s + '/>';
        }
    };

    K.icon = function (name, x, y, color, id, scale) {
        return '<g' + (id ? ' id="' + id + '"' : '') + ' transform="translate(' + x + ',' + y + ')' +
            (scale ? ' scale(' + scale + ')' : '') + '">' + K.icons[name](color) + '</g>';
    };

    K.warningLight = function (name, x, y, color, id, scale, cls) {
        return '<g id="' + id + '" class="tt' + (cls ? ' ' + cls : '') + '" transform="translate(' + x + ',' + y + ')' +
            (scale ? ' scale(' + scale + ')' : '') + '">' + K.icons[name](color) + '</g>';
    };

    K.sharedSvgFilterDefs = function () {
        return '<defs>' +
            '<filter id="f-glow" x="-50%" y="-50%" width="200%" height="200%">' +
            '<feGaussianBlur stdDeviation="5" result="b"/><feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter>' +
            '<filter id="f-soft" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="9"/></filter>' +
            '<filter id="f-shadow" x="-20%" y="-20%" width="140%" height="140%">' +
            '<feDropShadow dx="0" dy="6" stdDeviation="8" flood-color="#000" flood-opacity="0.7"/></filter>' +
            '</defs>';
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

    var STATIC_HELPERS_EXPOSED_ON_SKIN_CONTEXT = ['f', 'pad2', 'clamp', 'esc', 'polarFromTopClockwise', 'arcPath',
        'gameDateToTotalMinutes', 'gameDateToClockHHMM', 'minutesToHM', 'icon', 'warningLight', 'icons'];
    STATIC_HELPERS_EXPOSED_ON_SKIN_CONTEXT.forEach(function (n) { Ctx.prototype[n] = K[n]; });

    Ctx.prototype.setUnits = function () {
        var mph = this.mph;
        this.kmToCurrentUnit = mph ? MILES_PER_KM : 1;
        this.u = {
            speed: mph ? 'mph' : tr('км/ч', 'km/h'),
            dist: mph ? 'mi' : tr('км', 'km'),
            vol: mph ? 'gal' : tr('л', 'L'),
            volLong: mph ? 'gal' : tr('л', 'litres'),
            cons: mph ? 'mpg' : tr('л/100км', 'L/100km'),
            temp: mph ? '°F' : '°C',
            press: mph ? 'psi' : tr('бар', 'bar'),
            mass: mph ? 'lb' : tr('т', 't')
        };
    };

    Ctx.prototype.setText = function (key, value) {
        var e = this.el[key];
        if (!e) return;
        value = String(value);
        if (this.last[key] !== value) {
            this.last[key] = value;
            e.textContent = value;
        }
    };

    Ctx.prototype.setAttr = function (key, attr, value) {
        var e = this.el[key];
        if (!e) return;
        var k = key + '@' + attr;
        if (this.last[k] !== value) {
            this.last[k] = value;
            e.setAttribute(attr, value);
        }
    };

    Ctx.prototype.toggle = function (key, on, cls) {
        var e = this.el[key];
        if (!e) return;
        cls = cls || 'on';
        var k = key + '@' + cls;
        on = !!on;
        if (this.last[k] !== on) {
            this.last[k] = on;
            var re = new RegExp('\\s*\\b' + cls + '\\b', 'g');
            var c = (e.getAttribute('class') || '').replace(re, '');
            e.setAttribute('class', on ? c + ' ' + cls : c);
        }
    };

    Ctx.prototype.text = function (x, y, txt, o) {
        o = o || {};
        return '<text' + (o.id ? ' id="' + o.id + '"' : '') + (o.cls ? ' class="' + o.cls + '"' : '') +
            ' x="' + K.f(x) + '" y="' + K.f(y) + '"' +
            (o.anchor ? ' text-anchor="' + o.anchor + '"' : '') +
            ' font-size="' + (o.size || 30) + '"' +
            (o.weight ? ' font-weight="' + o.weight + '"' : '') +
            (o.family ? ' font-family="' + o.family + '"' : '') +
            (o.ls ? ' letter-spacing="' + o.ls + '"' : '') +
            (o.style ? ' font-style="' + o.style + '"' : '') +
            ' fill="' + (o.fill || '#fff') + '">' + (txt === undefined ? '' : txt) + '</text>';
    };

    Ctx.prototype.dial = function (o) {
        var s = [], i, p, q, a, v;
        var cx = o.cx, cy = o.cy, r = o.r, span = o.max - o.min;
        var ang = function (val) { return o.a0 + (val - o.min) / span * (o.a1 - o.a0); };
        var cls = o.cls ? ' class="' + o.cls + '"' : '';
        this.dials[o.id] = { cx: cx, cy: cy, min: o.min, max: o.max, a0: o.a0, a1: o.a1 };

        (o.zones || []).forEach(function (z) {
            s.push('<path d="' + K.arcPath(cx, cy, z.r || r - (z.w || 10) / 2, ang(z.from), ang(z.to)) +
                '" fill="none" stroke="' + z.color + '" stroke-width="' + (z.w || 10) + '"' + (z.opacity ? ' opacity="' + z.opacity + '"' : '') + '/>');
        });
        var step = o.minor || o.major;
        var eps = span / 10000;
        if (step) {
            for (v = o.min, i = 0; v <= o.max + eps; v = o.min + (++i) * step) {
                var major = o.major && Math.abs(((v - o.min) / o.major) - Math.round((v - o.min) / o.major)) < 1e-6;
                a = ang(v);
                p = K.polarFromTopClockwise(cx, cy, r - (major ? (o.majorLen || 26) : (o.minorLen || 14)), a);
                q = K.polarFromTopClockwise(cx, cy, r, a);
                s.push('<line' + cls + ' x1="' + K.f(p.x) + '" y1="' + K.f(p.y) + '" x2="' + K.f(q.x) + '" y2="' + K.f(q.y) +
                    '" stroke="' + (major ? (o.majorColor || '#fff') : (o.minorColor || o.majorColor || '#aaa')) +
                    '" stroke-width="' + (major ? (o.majorW || 4) : (o.minorW || 2)) + '"/>');
            }
        }
        if (o.label) {
            var lr = o.labelR || r - (o.majorLen || 26) - (o.labelSize || 30) * 0.9;
            for (v = o.min, i = 0; v <= o.max + eps; v = o.min + (++i) * o.label) {
                a = ang(v);
                p = K.polarFromTopClockwise(cx, cy, lr, a);
                s.push('<text' + cls + ' x="' + K.f(p.x) + '" y="' + K.f(p.y + (o.labelSize || 30) * 0.36) + '" text-anchor="middle" font-size="' + (o.labelSize || 30) + '"' +
                    (o.family ? ' font-family="' + o.family + '"' : '') + (o.labelWeight ? ' font-weight="' + o.labelWeight + '"' : '') +
                    ' fill="' + (o.labelColor || '#fff') + '">' + (o.fmt ? o.fmt(v) : Math.round(v)) + '</text>');
            }
        }
        if (o.needle) s.push(this.needle(o.id, cx, cy, o.a0, o.needle));
        return s.join('');
    };

    Ctx.prototype.needle = function (id, cx, cy, a0, n) {
        var s = '<g id="c-' + id + 'N" transform="rotate(' + a0 + ' ' + cx + ' ' + cy + ')">';
        var col = n.color || '#ff3b1f';
        if (n.seg) {
            var y0 = cy - n.seg[0], y1 = cy - n.seg[1];
            if (n.glow !== false) s += '<line x1="' + cx + '" y1="' + y0 + '" x2="' + cx + '" y2="' + y1 + '" stroke="' + col + '" stroke-width="' + ((n.w || 7) * 2) + '" stroke-linecap="round" opacity="0.45" filter="url(#f-soft)"/>';
            s += '<line x1="' + cx + '" y1="' + y0 + '" x2="' + cx + '" y2="' + y1 + '" stroke="' + col + '" stroke-width="' + (n.w || 7) + '" stroke-linecap="round"/>';
        } else {
            var w = n.w || 12, tip = n.tip || 3, len = n.len || 200, tail = n.tail || 30;
            var pts = (cx - w / 2) + ',' + (cy + tail) + ' ' + (cx - tip / 2) + ',' + (cy - len) + ' ' +
                (cx + tip / 2) + ',' + (cy - len) + ' ' + (cx + w / 2) + ',' + (cy + tail);
            if (n.glow) s += '<polygon points="' + pts + '" fill="' + col + '" opacity="0.5" filter="url(#f-soft)"/>';
            s += '<polygon points="' + pts + '" fill="' + col + '"' + (n.stroke ? ' stroke="' + n.stroke + '" stroke-width="1.5"' : '') + '/>';
            if (n.hub !== 0) {
                s += '<circle cx="' + cx + '" cy="' + cy + '" r="' + (n.hub || 22) + '" fill="' + (n.hubColor || '#1a1a1a') + '"' +
                    (n.hubStroke ? ' stroke="' + n.hubStroke + '" stroke-width="3"' : '') + '/>';
            }
        }
        return s + '</g>';
    };

    Ctx.prototype.dialAngle = function (id, value) {
        var d = this.dials[id];
        var v = K.clamp(value || 0, Math.min(d.min, d.max), Math.max(d.min, d.max));
        return d.a0 + (v - d.min) / (d.max - d.min) * (d.a1 - d.a0);
    };

    Ctx.prototype.setDial = function (id, value) {
        var d = this.dials[id];
        if (!d) return;
        this.setAttr(id + 'N', 'transform', 'rotate(' + this.dialAngle(id, value).toFixed(2) + ' ' + d.cx + ' ' + d.cy + ')');
    };

    Ctx.prototype.arcBar = function (o) {
        var d = K.arcPath(o.cx, o.cy, o.r, o.a0, o.a1);
        return (o.bg ? '<path d="' + d + '" fill="none" stroke="' + o.bg + '" stroke-width="' + (o.w || 12) + '"' + (o.cap ? ' stroke-linecap="' + o.cap + '"' : '') + '/>' : '') +
            '<path id="c-' + o.id + '" d="' + d + '" pathLength="100" stroke-dasharray="0 100" fill="none" stroke="' + (o.color || '#3fe08a') +
            '" stroke-width="' + (o.w || 12) + '"' + (o.cap ? ' stroke-linecap="' + o.cap + '"' : '') + '/>';
    };

    Ctx.prototype.setArc = function (id, frac) {
        this.setAttr(id, 'stroke-dasharray', (K.clamp(frac || 0, 0, 1) * 100).toFixed(1) + ' 100');
    };

    Ctx.prototype.bar = function (o) {
        this.bars[o.id] = o;
        var rx = o.rx === undefined ? 0 : o.rx;
        return (o.bg ? '<rect x="' + o.x + '" y="' + o.y + '" width="' + o.w + '" height="' + o.h + '" rx="' + rx + '" fill="' + o.bg + '"/>' : '') +
            '<rect id="c-' + o.id + '" x="' + o.x + '" y="' + (o.vertical ? o.y + o.h : o.y) + '" width="' + (o.vertical ? o.w : 0) +
            '" height="' + (o.vertical ? 0 : o.h) + '" rx="' + rx + '" fill="' + (o.color || '#fff') + '"/>';
    };

    Ctx.prototype.setBar = function (id, frac) {
        var o = this.bars[id];
        if (!o) return;
        frac = K.clamp(frac || 0, 0, 1);
        if (o.vertical) {
            var h = o.h * frac;
            this.setAttr(id, 'y', (o.y + o.h - h).toFixed(1));
            this.setAttr(id, 'height', h.toFixed(1));
        } else {
            this.setAttr(id, 'width', (o.w * frac).toFixed(1));
        }
    };

    Ctx.prototype.speed = function (t) { return Math.abs((t && t.speed) || 0) * this.kmToCurrentUnit; };
    Ctx.prototype.temp = function (c) { c = c || 0; return this.mph ? c * 9 / 5 + 32 : c; };
    Ctx.prototype.vol = function (l) { l = l || 0; return this.mph ? l * 0.264172 : l; };
    Ctx.prototype.dist = function (km) { return (km || 0) * this.kmToCurrentUnit; };
    Ctx.prototype.press = function (psiFromGame) { psiFromGame = psiFromGame || 0; return this.mph ? psiFromGame : psiFromGame * BAR_PER_PSI; };

    Ctx.prototype.averageConsumptionText = function (t) {
        var lpkm = (t && t.fuelAverageConsumption) || 0;
        if (lpkm <= 0) return '--';
        return this.mph ? (2.35215 / lpkm).toFixed(1) : (lpkm * 100).toFixed(1);
    };

    Ctx.prototype.fuelRangeOrNull = function (t) {
        var lpkm = (t && t.fuelAverageConsumption) || 0;
        return lpkm > 0 ? (t.fuel || 0) / lpkm * this.kmToCurrentUnit : null;
    };

    Ctx.prototype.fuelFrac = function (t) {
        return t && t.fuelCapacity > 0 ? K.clamp(t.fuel / t.fuelCapacity, 0, 1) : 0;
    };

    Ctx.prototype.adblueFrac = function (t) {
        return t && t.adblueCapacity > 0 ? K.clamp(t.adblue / t.adblueCapacity, 0, 1) : 0;
    };

    Ctx.prototype.gearDisplay = function (t) {
        t = t || {};
        var g = Math.round(t.displayedGear || 0);
        var sh = t.shifterType || '';
        var mode = sh === 'hshifter' ? '' : (sh === 'manual' ? 'M' : 'A');
        var num = g > 0 ? String(g) : (g < 0 ? 'R' + Math.abs(g) : 'N');
        return { mode: mode, num: num, text: mode + num, value: g };
    };

    Ctx.prototype.routeDistanceText = function (meters) {
        var d = (meters || 0) / 1000 * this.kmToCurrentUnit;
        return d > 0 ? (d < 10 ? d.toFixed(1) : String(Math.round(d))) : '--';
    };

    Ctx.prototype.gameCurrencyText = function (v) {
        v = Math.round(v || 0);
        var s = String(Math.abs(v)).replace(/\B(?=(\d{3})+(?!\d))/g, '.');
        return (this.mph ? '$ ' : '€ ') + (v < 0 ? '-' : '') + s;
    };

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

        if (!ctrl || !keys) {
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

    var KEYS = {
        wiperSpeedCount: 3,
        wiper: 0,
        lastWiperPress: 0,
        busy: {},
        state: {}
    };
    K.keys = KEYS;

    KEYS.baseUrl = function () {
        return Telemetry.Configuration.getUrl('/api/keys');
    };

    KEYS.svg = function (vb, inner) {
        return '<svg viewBox="' + vb + '" xmlns="http://www.w3.org/2000/svg">' + inner + '</svg>';
    };

    KEYS.build = function (ctx) {
        var opt = ctx.def.keys || {};
        if (opt.wiperSpeedCount) KEYS.wiperSpeedCount = opt.wiperSpeedCount;
        var C = 'currentColor';

        var wiperIcon = KEYS.svg('-32 -30 64 56',
            '<path d="M-24,2 Q0,-8 24,2 L19,22 L-19,22 Z" fill="none" stroke="' + C + '" stroke-width="3.5" stroke-linejoin="round"/>' +
            '<path d="M0,19 L-13,1" stroke="' + C + '" stroke-width="4" stroke-linecap="round"/>' +
            '<circle cx="0" cy="19" r="3.5" fill="' + C + '"/>' +
            '<path d="M-18,-12 Q-12,-24 0,-16 Q12,-24 18,-12" fill="none" stroke="' + C + '" stroke-width="3" stroke-dasharray="4 4" stroke-linecap="round"/>' +
            '<path d="M0,-16 L0,0" stroke="' + C + '" stroke-width="3" stroke-dasharray="4 4" stroke-linecap="round"/>');

        var trailerIcon = KEYS.svg('-40 -22 80 40',
            '<rect x="-38" y="-16" width="44" height="22" rx="2" fill="none" stroke="' + C + '" stroke-width="3"/>' +
            '<path d="M10,6 L10,-10 L24,-10 L32,-1 L32,6 Z" fill="none" stroke="' + C + '" stroke-width="3" stroke-linejoin="round"/>' +
            '<path d="M14,-6 L22,-6 L26,-1 L14,-1 Z" fill="' + C + '"/>' +
            '<path d="M6,2 L10,2" stroke="' + C + '" stroke-width="3"/>' +
            '<circle cx="-28" cy="11" r="4.5" fill="' + C + '"/><circle cx="-17" cy="11" r="4.5" fill="' + C + '"/>' +
            '<circle cx="15" cy="11" r="4.5" fill="' + C + '"/><circle cx="27" cy="11" r="4.5" fill="' + C + '"/>');

        var L = opt.labels || {};
        var lbl = function (k, def) { return L[k] || def; };

        var html =
            '<div id="cl-keys" class="k-row"><div class="k-buttons">' +
            '<div class="k-group">' +
            '  <div id="k-startstop" class="k-ss">' +
            '    <div class="k-ss-face">' +
            '      <div class="k-ss-led"></div>' +
            '      <div class="k-ss-text">' + tr('ПУСК<br>СТОП<small>МОТОР</small>', 'START<br>STOP<small>ENGINE</small>') + '</div>' +
            '    </div>' +
            '  </div>' +
            '  <div class="k-label">' + lbl('startstop', tr('ПУСК/СТОП', 'START/STOP')) + ' <span>' + tr('Q · удерж. E', 'Q · hold E') + '</span></div>' +
            '</div>' +

            '<div class="k-group">' +
            '  <div id="k-parkbrake" class="k-pb" data-action="parkbrake">' +
            '    <div class="k-pb-led"></div>' +
            '    <div class="k-pb-icon">' + KEYS.svg('-30 -24 60 48', K.icons.parkBrake(C)) + '</div>' +
            '  </div>' +
            '  <div class="k-label">' + lbl('parkbrake', tr('РУЧНИК', 'PARK BRAKE')) + ' <span>' + tr('Пробел', 'Space') + '</span></div>' +
            '</div>' +

            '<div class="k-group">' +
            '  <div id="k-hazard" class="k-hz" data-action="hazard">' +
            '    <div class="k-hz-window">' + KEYS.svg('-24 -22 48 42',
                '<path d="M0,-17 L19,16 L-19,16 Z" fill="none" stroke="' + C + '" stroke-width="3" stroke-linejoin="round"/>' +
                '<path d="M0,-6 L9.5,10 L-9.5,10 Z" fill="none" stroke="' + C + '" stroke-width="3" stroke-linejoin="round"/>') + '</div>' +
            '    <div class="k-hz-grip"></div>' +
            '  </div>' +
            '  <div class="k-label">' + lbl('hazard', tr('АВАРИЙКА', 'HAZARDS')) + ' <span>F</span></div>' +
            '</div>' +

            '<div class="k-group">' +
            '  <div id="k-wiper" class="k-rocker">' +
            '    <div class="k-rocker-half k-up" data-action="wiperup">' +
            '      <span class="k-sign">+</span>' +
            '      <div class="k-wiper-icon">' + wiperIcon + '</div>' +
            '    </div>' +
            '    <div class="k-rocker-half k-down" data-action="wiperdown">' +
            '      <div class="k-wiper-text">' + tr('СТЕКЛО<br>ОЧИСТИТЕЛЬ', 'WINDSHIELD<br>WIPER') + '</div>' +
            '      <div class="k-wiper-leds"><i></i><i></i><i></i></div>' +
            '      <span class="k-sign">&minus;</span>' +
            '    </div>' +
            '  </div>' +
            '  <div class="k-label">' + lbl('wiper', tr('ДВОРНИКИ', 'WIPERS')) + ' <span>P / C</span></div>' +
            '</div>' +

            '<div class="k-group">' +
            '  <div class="k-tr-bracket">' +
            '    <div class="k-tr-hole"></div>' +
            '    <div id="k-trailer" class="k-tr" data-action="trailer">' +
            '      <div class="k-tr-icon">' + trailerIcon + '</div>' +
            '      <div id="k-trailer-text" class="k-tr-text">' + tr('ВЫКЛ', 'OFF') + '</div>' +
            '    </div>' +
            '    <div class="k-tr-hole"></div>' +
            '  </div>' +
            '  <div class="k-label">' + lbl('trailer', tr('ПРИЦЕП', 'TRAILER')) + ' <span>T</span></div>' +
            '</div>' +

            '<div class="k-group">' +
            '  <div class="k-ok-bezel">' +
            '    <div id="k-ok" class="k-ok" data-action="ok"><span>OK</span></div>' +
            '  </div>' +
            '  <div class="k-label">' + lbl('ok', 'OK') + ' <span>Enter</span></div>' +
            '</div>' +

            '</div>' +
            '<div id="k-status" class="k-status"><i></i><span>' + tr('Поиск сервера…', 'Finding server…') + '</span></div>' +
            '</div>';

        var $c = $('#cl-controls');
        $c.html(html);

        $c.on('click', function (e) { e.stopPropagation(); });
        $c.find('[data-action]').on('click', function (e) {
            e.stopPropagation();
            KEYS.press($(this).attr('data-action'), $(this));
        });
        KEYS.bindStartStop();

        KEYS.ping();
        setInterval(KEYS.ping, 5000);
    };

    KEYS.holdMs = 700;

    KEYS.bindStartStop = function () {
        var el = document.getElementById('k-startstop'), $el = $(el);
        var timer = 0, down = false, held = false;

        var start = function (e) {
            if (e.button > PRIMARY_MOUSE_BUTTON) return;
            e.preventDefault();
            if (down) return;
            down = true; held = false;
            $el.addClass('pressing');
            timer = setTimeout(function () {
                if (!down) return;
                held = true;
                $el.removeClass('pressing').addClass('held');
                if (navigator.vibrate) navigator.vibrate(40);
                KEYS.press('engine', $el);
            }, KEYS.holdMs);
        };
        var end = function (e) {
            if (!down) return;
            if (e) e.preventDefault();
            down = false;
            clearTimeout(timer);
            $el.removeClass('pressing held');
            if (!held) KEYS.press('startstop', $el);
        };
        var cancel = function () {
            down = false;
            clearTimeout(timer);
            $el.removeClass('pressing held');
        };

        var browserSupportsPointerEvents = !!window.PointerEvent;
        if (browserSupportsPointerEvents) {
            el.addEventListener('pointerdown', function (e) {
                try { el.setPointerCapture(e.pointerId); } catch (x) { }
                start(e);
            });
            el.addEventListener('pointerup', end);
            el.addEventListener('pointercancel', cancel);
        } else {
            el.addEventListener('touchstart', start);
            el.addEventListener('touchend', end);
            el.addEventListener('touchcancel', cancel);
            el.addEventListener('mousedown', start);
            el.addEventListener('mouseup', end);
        }
        el.addEventListener('contextmenu', function (e) { e.preventDefault(); });
        el.addEventListener('click', function (e) { e.stopPropagation(); });
    };

    KEYS.msg = {
        ready: tr('Кнопки готовы', 'Controls ready'),
        noFocus: tr('Переключитесь на окно игры на ПК', 'Bring the game to the foreground on the PC'),
        notSent: tr('Клавиша не отправлена. Откройте окно игры', 'Key not sent. Bring the game to the foreground'),
        offline: tr('Запустите ETS2 Dashboard Web на игровом ПК', 'Start ETS2 Dashboard Web on the gaming PC'),
        forbidden: tr('Подключитесь к локальной сети игрового ПК', 'Connect to the local network of the gaming PC'),
        unknown: tr('Неизвестная команда. Обновите сервер', 'Unknown command. Update the server')
    };

    KEYS.setStatus = function (kind, text) {
        var $s = $('#k-status');
        $s.attr('class', 'k-status ' + kind);
        $s.find('span').text(text);
    };

    KEYS.failStatus = function (xhr) {
        var st = xhr && xhr.status;
        if (st === 403) KEYS.setStatus('err', KEYS.msg.forbidden);
        else if (st === 409) KEYS.setStatus('warn', KEYS.msg.notSent);
        else if (st === 404) KEYS.setStatus('err', KEYS.msg.unknown);
        else KEYS.setStatus('err', KEYS.msg.offline);
    };

    KEYS.ping = function () {
        $.ajax({ url: KEYS.baseUrl() + '/ping', dataType: 'json', timeout: 2000, cache: false })
            .done(function (r) {
                if (r && r.jogoEmFoco) KEYS.setStatus('ok', KEYS.msg.ready);
                else KEYS.setStatus('warn', KEYS.msg.noFocus);
            })
            .fail(function (xhr) {
                if (xhr && xhr.status === 403) KEYS.setStatus('err', KEYS.msg.forbidden);
                else KEYS.setStatus('err', KEYS.msg.offline);
            });
    };

    KEYS.press = function (action, $btn) {
        if (KEYS.busy[action]) return;

        if (action === 'wiperup' && KEYS.currentWiperSpeedZeroIsOff >= KEYS.wiperSpeedCount) { KEYS.flash($btn, 'limit'); return; }
        if (action === 'wiperdown' && KEYS.currentWiperSpeedZeroIsOff <= 0) { KEYS.flash($btn, 'limit'); return; }

        KEYS.busy[action] = true;
        $btn.addClass('busy');
        $.ajax({ url: KEYS.baseUrl() + '/' + action, dataType: 'json', timeout: 2500, cache: false })
            .done(function () {
                if (action === 'wiperup') { KEYS.currentWiperSpeedZeroIsOff++; KEYS.lastWiperPress = Date.now(); }
                if (action === 'wiperdown') { KEYS.currentWiperSpeedZeroIsOff--; KEYS.lastWiperPress = Date.now(); }
                KEYS.ping();
            })
            .fail(function (xhr) {
                KEYS.flash($btn, 'error');
                KEYS.failStatus(xhr);
            })
            .always(function () {
                KEYS.busy[action] = false;
                $btn.removeClass('busy');
            });
    };

    KEYS.flash = function ($btn, cls) {
        $btn.addClass(cls);
        setTimeout(function () { $btn.removeClass(cls); }, 600);
    };

    KEYS.set = function (id, cls, on) {
        var k = id + '.' + cls;
        on = !!on;
        if (KEYS.state[k] !== on) {
            KEYS.state[k] = on;
            $('#' + id).toggleClass(cls, on);
        }
    };

    KEYS.syncButtonLightsWithGame = function (data) {
        var t = data.truck || {}, g = data.game || {};
        var connected = !!g.connected;

        KEYS.set('k-parkbrake', 'on', connected && t.parkBrakeOn);

        KEYS.set('k-startstop', 'on', connected && t.engineOn);

        var hz = K.hazard(data);
        KEYS.set('k-hazard', 'active', hz.active);
        KEYS.set('k-hazard', 'on', hz.lit);

        var attached = K.trailerAttached(data);
        KEYS.set('k-trailer', 'on', attached);
        if (KEYS.state.trailerText !== attached) {
            KEYS.state.trailerText = attached;
            $('#k-trailer-text').text(attached ? tr('ВКЛ', 'ON') : tr('ВЫКЛ', 'OFF'));
        }

        if (Date.now() - KEYS.lastWiperPress > 2500) {
            if (!t.wipersOn) KEYS.currentWiperSpeedZeroIsOff = 0;
            else if (KEYS.currentWiperSpeedZeroIsOff === 0) KEYS.currentWiperSpeedZeroIsOff = 1;
        }
        KEYS.set('k-wiper', 'on', KEYS.currentWiperSpeedZeroIsOff > 0);
        for (var i = 1; i <= KEYS.wiperSpeedCount; i++) {
            if (KEYS.state['led' + i] !== (KEYS.currentWiperSpeedZeroIsOff >= i)) {
                KEYS.state['led' + i] = KEYS.currentWiperSpeedZeroIsOff >= i;
                $('#k-wiper .k-wiper-leds i').eq(i - 1).toggleClass('on', KEYS.currentWiperSpeedZeroIsOff >= i);
            }
        }
    };

    return K;
})();
