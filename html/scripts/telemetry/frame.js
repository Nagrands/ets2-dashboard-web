'use strict';

((Telemetry) => {
    const Dashboard = Telemetry.Dashboard;

    // Interpolate known continuous instruments only. IDs, gears, switch positions,
    // thresholds and unrecognised skin fields take the newest value immediately.
    const continuous = new Set([
        'truck.speed', 'truck.cruiseControlSpeed', 'truck.engineRpm', 'truck.odometer',
        'truck.airPressure', 'truck.oilPressure', 'truck.batteryVoltage', 'truck.fuel',
        'truck.adblue', 'truck.oilTemperature', 'truck.waterTemperature', 'truck.brakeTemperature',
        'truck.userSteer', 'truck.gameSteer', 'truck.gameThrottle', 'truck.gameBrake', 'truck.gameClutch',
        'truck.userThrottle', 'truck.userBrake', 'truck.userClutch', 'navigation.estimatedDistance',
        'derived.trip', 'derived.routeProgress'
    ]);
    const framePeriod = 1000 / 60;

    // Collect only changed numeric fields once per snapshot.
    function prepare(dashboard, current, previous, prefix, bind) {
        for (const key of Object.keys(current)) {
            const value = current[key];
            const before = previous?.[key];
            const path = prefix + key;
            if (value && typeof value === 'object') {
                prepare(dashboard, value, before, path + '.', bind);
            } else if (typeof value === 'number' && Number.isFinite(before) && value !== before && continuous.has(path)) {
                dashboard.changes.push({current, key, before, value, path: bind ? path : ''});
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
        // Preserve the fractional remainder at 90/144 Hz. Skip missed slots
        // after a suspended tab instead of rendering a burst of catch-up frames.
        const due = this.nextPaint ?? now;
        if (now + 0.8 < due) return;
        this.nextPaint = (now - due >= framePeriod ? now : due) + framePeriod;
        this.frame++;
        if (this.latestData) {
            this.internalRender();
            this.render(this.frameData, this.utils);
        }
    };
})(Funbit.Ets.Telemetry);
