'use strict';

((Telemetry) => {
    const Dashboard = Telemetry.Dashboard;

    // Collect only changed numeric fields once per snapshot. Discrete fields update immediately.
    function prepare(dashboard, current, previous, prefix, bind) {
        for (const key of Object.keys(current)) {
            const value = current[key];
            const before = previous?.[key];
            const path = bind ? prefix + key : '';
            if (value && typeof value === 'object') {
                prepare(dashboard, value, before, path + '.', bind);
            } else if (typeof value === 'number' && Number.isFinite(before) && value !== before) {
                dashboard.changes.push({current, key, before, value, path});
                current[key] = before;
            } else if (bind) {
                dashboard.bindField(path, value);
            }
        }
    }

    Dashboard.prototype.process = function (data, reason = '') {
        if (!data?.game?.connected) {
            if (data?.game) reason = Telemetry.Strings.connectedAndWaitingForDrive;
            data = Dashboard.emptyData();
        }
        if (this.statusReason !== reason) {
            $('.statusMessage').text(reason);
            this.statusReason = reason;
        }
        const next = this.internalFilter(this.filter(data, this.utils));
        // Anchor to the last received sample. Using the last painted frame here
        // accumulates lag when network updates arrive just before every paint.
        const previous = this.latestData;
        const sameGame = previous && previous.game.connected === next.game.connected
            && previous.game.gameName === next.game.gameName;
        const now = performance.now();
        this.frameDuration = Math.min(100, Math.max(1, now - (this.receivedAt ?? now)));
        this.receivedAt = now;
        this.prevData = sameGame ? previous : next;
        this.latestData = next;
        this.frameData = structuredClone(next);
        this.changes = [];
        prepare(this, this.frameData, this.prevData, '', this.skinConfig.autoBind !== false);
    };

    Dashboard.prototype.internalFilter = function (data) {
        data.game.time = this.timeToReadableString(data.game.time);
        data.job.deadlineTime = this.timeToReadableString(data.job.deadlineTime);
        data.job.remainingTime = this.timeDifferenceToReadableString(data.job.remainingTime);
        return data;
    };

    Dashboard.prototype.internalRender = function () {
        const fraction = Math.min(1, (performance.now() - this.receivedAt) / this.frameDuration);
        for (const {current, key, before, value, path} of this.changes) {
            current[key] = before + (value - before) * fraction;
            if (path) this.bindField(path, current[key]);
        }
        if (fraction === 1) this.changes.length = 0;
    };

    Dashboard.prototype.animationLoop = function (now = performance.now()) {
        window.requestAnimationFrame(time => this.animationLoop(time));
        if (this.lastPaint != null && now - this.lastPaint < 1000 / 60 - 0.8) return;
        this.lastPaint = now;
        this.frame++;
        if (this.latestData) {
            this.internalRender();
            this.render(this.frameData, this.utils);
        }
    };
})(Funbit.Ets.Telemetry);
