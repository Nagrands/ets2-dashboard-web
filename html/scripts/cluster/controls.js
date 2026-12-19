'use strict';

((K, Ctx, Telemetry) => {
    var PRIMARY_MOUSE_BUTTON = 0;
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

        document.addEventListener('controlsvisibilitychange', cancel);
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
})(Cluster, Cluster.Ctx, Funbit.Ets.Telemetry);
