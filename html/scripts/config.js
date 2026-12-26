var Funbit;
(function (Funbit) {
    (function (Ets) {
        (function (Telemetry) {
            var serverPort = 25555;

            var Strings = (function () {
                function Strings() {
                }
                Strings.dashboardHtmlLoadFailed = tr('Ошибка загрузки панели: ', 'Could not load dashboard: ');
                Strings.connecting = tr('Подключение…', 'Connecting…');
                Strings.connected = tr('Подключено', 'Connected');
                Strings.disconnected = tr('Нет подключения', 'Disconnected');
                Strings.enterServerIpMessage = tr('IP или имя игрового компьютера', 'Gaming PC address or hostname');
                Strings.incorrectServerIpFormat = tr('Неверный адрес', 'Invalid address');
                Strings.dayOfTheWeek = tr(
                    ['Воскресенье','Понедельник','Вторник','Среда','Четверг','Пятница','Суббота'],
                    ['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday']);
                Strings.noTimeLeft = tr('Просрочено', 'Overdue');
                Strings.disconnectedFromServer = tr('Связь с сервером потеряна', 'Disconnected from server');
                Strings.couldNotConnectToServer = tr('Сервер недоступен или нет панелей', 'Server unavailable or no dashboards installed');
                Strings.connectedAndWaitingForDrive = tr('Сервер подключён · Ожидание игры', 'Server online · Waiting for game');
                Strings.connectingToServer = tr('Подключение к серверу…', 'Connecting to server…');
                return Strings;
            })();
            Telemetry.Strings = Strings;

            var Configuration = (function () {
                function Configuration() {
                    var _this = this;
                    this.anticacheSeed = Date.now();
                    this.initialized = $.Deferred();
                    this.skins = [];

                    if (!Configuration.isCordovaAvailable()) {
                        this.insomnia = {
                            keepAwake: function () {
                            }
                        };
                        this.prefs = {
                            fetch: function () {
                            },
                            store: function () {
                            }
                        };
                    } else {
                        this.insomnia = plugins.insomnia;
                        this.prefs = plugins.appPreferences;

                        this.insomnia.keepAwake();
                    }

                    var ip = Configuration.getParameter('ip');
                    if (ip) {
                        this.serverIp = ip;
                        this.initialize();
                        return;
                    }
                    this.serverIp = '';
                    if (!Configuration.isCordovaAvailable()) {
                        this.serverIp = window.location.hostname;
                        this.initialize();
                    } else {
                        this.prefs.fetch(function (savedIp) {
                            _this.serverIp = savedIp;
                            _this.initialize();
                        }, function () {
                            _this.initialize();
                        }, 'serverIp');
                    }
                }
                Configuration.getInstance = function () {
                    if (!Configuration.instance) {
                        Configuration.instance = new Configuration();
                    }
                    return Configuration.instance;
                };

                Configuration.getParameter = function (name) {
                    name = name.replace(/[\[]/, "\\[").replace(/[\]]/, "\\]");
                    var regex = new RegExp("[\\?&]" + name + "=([^&#]*)");
                    var results = regex.exec(location.search);
                    return results == null ? "" : decodeURIComponent(results[1].replace(/\+/g, " "));
                };

                Configuration.prototype.getSkinConfiguration = function () {
                    var skinName = canonicalPanel(Configuration.getParameter('skin'));
                    if (skinName) {
                        for (var i = 0; i < this.skins.length; i++) {
                            if (this.skins[i].name == skinName)
                                return this.skins[i];
                        }
                    }
                    return null;
                };

                Configuration.prototype.reload = function (newServerIp, done, fail) {
                    var _this = this;
                    if (typeof done === "undefined") { done = null; }
                    if (typeof fail === "undefined") { fail = null; }
                    if (!newServerIp)
                        return;
                    this.serverIp = newServerIp;
                    this.prefs.store(function () {
                    }, function () {
                    }, 'serverIp', this.serverIp);
                    $.ajax({
                        url: this.getUrlInternal('/config.json?seed=' + this.anticacheSeed++),
                        dataType: 'json',
                        timeout: 3000
                    }).done(function (json) {
                        _this.skins = json.skins.filter(s => canonicalPanel(s.name) === s.name);
                        if (done)
                            done();
                    }).fail(function () {
                        _this.skins = [];
                        if (fail)
                            fail();
                    });
                };

                Configuration.isCordovaAvailable = function () {
                    return document.URL.indexOf('http://') === -1 && document.URL.indexOf('https://') === -1;
                };

                Configuration.prototype.getServerHostWithPort = function () {
                    if (!Configuration.isCordovaAvailable() && this.serverIp === window.location.hostname && window.location.port)
                        return window.location.host;
                    return this.serverIp + ":" + serverPort;
                };

                Configuration.prototype.getUrlInternal = function (path) {
                    return "http://" + this.getServerHostWithPort() + path;
                };

                Configuration.getWsUrl = function (path) {
                    var secure = window.location.protocol === "https:";
                    return (secure ? "wss://" : "ws://") + Configuration.getInstance().getServerHostWithPort() + path;
                };

                Configuration.getUrl = function (path) {
                    return Configuration.getInstance().getUrlInternal(path);
                };

                Configuration.prototype.getSkinResourceUrl = function (skinConfig, name) {
                    return Configuration.getUrl('/skins/' + encodeURIComponent(skinConfig.name) + '/' + name + '?seed=' + this.anticacheSeed++);
                };

                Configuration.prototype.initialize = function () {
                    var _this = this;
                    if (!this.serverIp)
                        this.initialized.resolve(this);
                    this.reload(this.serverIp, function () {
                        return _this.initialized.resolve(_this);
                    }, function () {
                        return _this.initialized.resolve(_this);
                    });
                };
                return Configuration;
            })();
            Telemetry.Configuration = Configuration;
        })(Ets.Telemetry || (Ets.Telemetry = {}));
        var Telemetry = Ets.Telemetry;
    })(Funbit.Ets || (Funbit.Ets = {}));
    var Ets = Funbit.Ets;
})(Funbit || (Funbit = {}));

function canonicalPanel(name) {
    return ['digital','gauges','controls'].includes(name) ? 'premium-digital' : name;
}
