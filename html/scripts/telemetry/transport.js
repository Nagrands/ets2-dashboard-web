'use strict';

((Telemetry) => {
const Dashboard = Telemetry.Dashboard;

Dashboard.prototype.bindRate = function () {
    const select = document.querySelector('#local-rate');
    if (!select) return;
    const label = tr('Частота телеметрии', 'Telemetry rate');
    select.title = label;
    select.setAttribute('aria-label', label);
    select.add(new Option(tr('Авто', 'Auto'), '0'));
    for (const hz of [20, 30, 60]) select.add(new Option(hz + tr(' Гц', ' Hz'), String(hz)));
    const apply = value => {
        this.localRate = [20, 30, 60].includes(Number(value)) ? Number(value) : 0;
        select.value = String(this.localRate);
    };
    apply(DashboardPrefs.read('rate'));
    select.onchange = () => {
        apply(select.value);
        DashboardPrefs.save('rate', select.value);
    };
    window.addEventListener('storage', event => {
        if (event.key === 'ets2.rate' || event.key === null) apply(DashboardPrefs.read('rate'));
    });
};

Dashboard.prototype.connect = function () {
    var _this = this;
    if (this.unloading)
        return;
    window.onbeforeunload = function () {
        _this.unloading = true;
        _this.closeSocket();
        clearInterval(_this.watchdog);
        _this.stopPolling();
    };
    if (!window.WebSocket) {
        this.startPolling();
        return;
    }
    this.closeSocket();
    var ws;
    try {
        ws = new WebSocket(Telemetry.Configuration.getWsUrl('/api/ws'));
    } catch (e) {
        this.startPolling();
        this.reconnectAfterDelay();
        return;
    }
    this.ws = ws;
    ws.onopen = function () {
        if (_this.ws !== ws)
            return;
        _this.stopPolling();
        _this.requestDataUpdate();
    };
    ws.onmessage = function (e) {
        if (_this.ws !== ws)
            return;
        _this.lastMessageTime = Date.now();
        _this.dataUpdateCallback(e.data);
    };
    ws.onclose = function () {
        if (_this.ws !== ws)
            return;
        clearTimeout(_this.rateTimer);
        _this.ws = null;
        if (_this.unloading)
            return;
        _this.startPolling();
        _this.reconnectAfterDelay();
    };
    ws.onerror = function () {
    };
    if (!this.watchdog) {
        this.watchdog = setInterval(function () {
            var s = _this.ws;
            if (s && s.readyState === 1 && Date.now() - _this.lastMessageTime > Dashboard.staleTimeout) {
                try { s.close(); } catch (e) { }
                s.onclose && s.onclose();
            }
        }, 1000);
    }
    this.lastMessageTime = Date.now();
};

Dashboard.prototype.closeSocket = function () {
    clearTimeout(this.rateTimer);
    var ws = this.ws;
    this.ws = null;
    if (ws) {
        ws.onopen = ws.onmessage = ws.onclose = ws.onerror = null;
        try { ws.close(); } catch (e) { }
    }
};

Dashboard.prototype.reconnectAfterDelay = function () {
    var _this = this;
    this.reconnectTimer = this.setTimer(this.reconnectTimer, function () {
        _this.connect();
    }, Dashboard.reconnectDelay);
};

Dashboard.prototype.startPolling = function () {
    if (this.polling)
        return;
    this.polling = true;
    this.poll();
};

Dashboard.prototype.stopPolling = function () {
    this.polling = false;
    if (this.pollTimer) {
        clearTimeout(this.pollTimer);
        this.pollTimer = 0;
    }
};

Dashboard.prototype.poll = function () {
    var _this = this;
    if (!this.polling || this.pollBusy)
        return;
    this.pollBusy = true;
    this.lastDataRequestFrame = this.frame;
    $.ajax({
        url: this.endpointUrl,
        dataType: 'text',
        cache: false,
        timeout: 3000
    }).done(function (json) {
        _this.pollBusy = false;
        if (!_this.polling)
            return;
        try {
            _this.process(JSON.parse(json));
        } catch (e) {
            _this.process(null, Telemetry.Strings.couldNotConnectToServer);
        }
        _this.pollTimer = setTimeout(function () {
            _this.poll();
        }, Dashboard.pollInterval);
    }).fail(function () {
        _this.pollBusy = false;
        if (!_this.polling)
            return;
        _this.process(null, Telemetry.Strings.couldNotConnectToServer);
        _this.pollTimer = setTimeout(function () {
            _this.poll();
        }, Dashboard.reconnectDelay);
    });
};

Dashboard.prototype.requestDataUpdate = function () {
    this.requestedAt = performance.now();
    this.lastDataRequestFrame = this.frame;
    var ws = this.ws;
    if (ws && ws.readyState === 1) {
        try {
            ws.send('r');
        } catch (e) { }
    }
};

Dashboard.prototype.dataUpdateCallback = function (jsonData) {
    var data;
    try {
        data = JSON.parse(jsonData);
    } catch (e) {
        data = null;
    }
    this.process(data, data ? undefined : Telemetry.Strings.couldNotConnectToServer);
    const limit = this.localRate;
    const wait = limit ? 1000 / limit - (performance.now() - this.requestedAt) : 0;
    if (wait > 0) this.rateTimer = setTimeout(() => this.requestDataUpdate(), Math.ceil(wait));
    else this.requestDataUpdate();
};

})(Funbit.Ets.Telemetry);
