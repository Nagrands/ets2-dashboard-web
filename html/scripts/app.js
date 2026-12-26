var Funbit;
(function (Funbit) {
    (function (Ets) {
        (function (Telemetry) {
            var App = (function () {
                function App() {
                    var _this = this;
                    this.anticacheSeed = Date.now();
                    $.when(Telemetry.Configuration.getInstance().initialized).done(function (config) {
                        _this.config = config;
                        _this.skinConfig = config.getSkinConfiguration();
                        if (!_this.skinConfig) {
                            location.replace('/');
                            return;
                        }
                        _this.initializeViewport();
                        _this.initializeDashboard();
                    });
                }
                App.prototype.initializeViewport = function () {
                    var _this = this;
                    var ie = /Trident/.test(navigator.userAgent);
                    var firefox = /Firefox/i.test(navigator.userAgent);
                    var ios = /iPhone|iPad|iPod/i.test(navigator.userAgent);
                    bindLanguage();
                    if (document.fullscreenEnabled) {
                        const toggle = document.querySelector('#fullscreen');
                        const update = () => {
                            const active = !!document.fullscreenElement;
                            toggle.title = active ? tr('Выйти из полноэкранного режима', 'Exit fullscreen')
                                : tr('На весь экран', 'Enter fullscreen');
                            toggle.setAttribute('aria-label', toggle.title);
                            toggle.querySelector('path').setAttribute('d', active
                                ? 'M9 3v6H3m12-6v6h6m0 6h-6v6M9 21v-6H3'
                                : 'M3 9V3h6m6 0h6v6m0 6v6h-6m-6 0H3v-6');
                        };
                        toggle.hidden = false;
                        update();
                        document.addEventListener('fullscreenchange', update);
                        toggle.onclick = async () => {
                            try {
                                if (document.fullscreenElement) await document.exitFullscreen();
                                else await document.documentElement.requestFullscreen();
                            } catch {
                                alert(tr('Браузер не смог переключить полноэкранный режим.',
                                    'The browser could not switch fullscreen mode.'));
                            }
                        };
                    }
                    document.querySelector('#toolbar a').textContent = tr('‹ Меню', '‹ Menu');
                    const list = document.querySelector('#panel');
                    list.setAttribute('aria-label', tr('Панель', 'Dashboard'));
                    for (const skin of this.config.skins) {
                        list.add(new Option(panelTitle(skin), skin.name));
                    }
                    list.value = this.skinConfig.name;
                    list.onchange = () => DashboardPrefs.open(list.value);
                    document.title = panelTitle(this.skinConfig) + ' · ETS2 Dashboard Web';

                    if (this.skinConfig.width < 1 || this.skinConfig.height < 1) {
                        return;
                    }

                    var dashboardWidth = this.skinConfig.width * 1.0;
                    var dashboardHeight = this.skinConfig.height * 1.0;
                    var windowWidth = $(window).width();
                    var windowHeight = $(window).height();
                    var ratio = windowHeight / dashboardHeight;
                    if ((windowHeight / dashboardHeight) > (windowWidth / dashboardWidth)) {
                        ratio = windowWidth / dashboardWidth;
                    }
                    var scale = 'scale(' + ratio + ')';
                    var $body = $('body');
                    $body.css('transform', scale);
                    if (firefox) {
                        $body.css('-moz-transform', scale);
                    } else if (ie) {
                        $body.css('-ms-transform', scale);
                    } else {
                        $body.css('-webkit-transform', scale);
                    }

                    $(window).on('orientationchange', function () {
                        window.location.reload();
                    });

                    if (!ios) {
                        $(window).resize(function () {
                            clearTimeout(_this.resizeTimer);
                            _this.resizeTimer = setTimeout(function () {
                                window.location.reload();
                            }, 250);
                        });
                    }
                };

                App.prototype.initializeDashboard = function () {
                    var _this = this;
                    // The three modern panels share one renderer and control surface.
                    const resources = this.skinConfig.type === 'modern' ? {name:'modern'} : this.skinConfig;
                    var skinCssUrl = this.config.getSkinResourceUrl(resources, 'dashboard.css');
                    var skinHtmlUrl = this.config.getSkinResourceUrl(resources, 'dashboard.html');
                    var skinJsUrl = this.config.getSkinResourceUrl(resources, 'dashboard.js');

                    $("head link[rel='stylesheet']").last().after('<link rel="stylesheet" href="' + skinCssUrl + '" type="text/css">');

                    $.ajax({
                        url: skinHtmlUrl,
                        dataType: 'html',
                        timeout: 3000
                    }).done(function (html) {
                        html += '<script src="' + skinJsUrl + '"></script>';
                        $('body').append(html);

                        if (_this.skinConfig.width > 0 && _this.skinConfig.height > 0) {
                            $('.dashboard').css({
                                position: 'absolute',
                                left: '0px',
                                top: '0px',
                                width: _this.skinConfig.width + 'px',
                                height: _this.skinConfig.height + 'px'
                            });
                        }
                        _this.dashboard = new Funbit.Ets.Telemetry.Dashboard(Telemetry.Configuration.getUrl('/api/ets2/telemetry'), _this.skinConfig);
                        controlTab.hidden = !document.querySelector('#cl-keys, #switches, #amber');
                        if (!controlTab.hidden || document.querySelector('#advisor')) startCommands();
                        DashboardPrefs.save('panel', _this.skinConfig.name);
                    }).fail(function () {
                        alert(Telemetry.Strings.dashboardHtmlLoadFailed + _this.skinConfig.name);
                    });
                };
                return App;
            })();
            Telemetry.App = App;
        })(Ets.Telemetry || (Ets.Telemetry = {}));
        var Telemetry = Ets.Telemetry;
    })(Funbit.Ets || (Funbit.Ets = {}));
    var Ets = Funbit.Ets;
})(Funbit || (Funbit = {}));

if (Funbit.Ets.Telemetry.Configuration.isCordovaAvailable()) {
    $(document).on('deviceready', function () {
        Funbit.Ets.Telemetry.App.instance = new Funbit.Ets.Telemetry.App();
    });
} else {
    Funbit.Ets.Telemetry.App.instance = new Funbit.Ets.Telemetry.App();
}
