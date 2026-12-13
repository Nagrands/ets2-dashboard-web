'use strict';

((K, Ctx, Telemetry) => {
    var MILES_PER_KM = 0.621371;
    var BAR_PER_PSI = 0.0689476;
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
})(Cluster, Cluster.Ctx, Funbit.Ets.Telemetry);
