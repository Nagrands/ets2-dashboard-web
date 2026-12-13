'use strict';

((K, Ctx, Telemetry) => {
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

    var STATIC_HELPERS_EXPOSED_ON_SKIN_CONTEXT = ['f', 'pad2', 'clamp', 'esc', 'polarFromTopClockwise', 'arcPath',
        'gameDateToTotalMinutes', 'gameDateToClockHHMM', 'minutesToHM', 'icon', 'warningLight', 'icons'];
    STATIC_HELPERS_EXPOSED_ON_SKIN_CONTEXT.forEach(function (n) { Ctx.prototype[n] = K[n]; });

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
})(Cluster, Cluster.Ctx, Funbit.Ets.Telemetry);
