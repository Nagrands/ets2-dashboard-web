'use strict';

// Legacy dashboards can bind fields to CSS classes, e.g. truck-speed.
((Dashboard) => {
    Dashboard.prototype.bindField = function (path, value) {
        const elements = this.$cache[path] ??= $('.' + CSS.escape(path.replaceAll('.', '-')));
        if (!elements.length) return;
        if (typeof value === 'number') {
            const meters = elements.filter('[data-type="meter"]');
            if (meters.length) {
                const bound = key => {
                    const limit = meters.data(key);
                    return parseFloat(/^[a-z.]+$/i.test(limit)
                        ? this.resolveObjectByPath(this.latestData, limit) : limit);
                };
                this.setMeter(meters, value, bound('min'), bound('max'));
            }
            elements.not('[data-type="meter"]').text(Math.round(value));
        } else if (typeof value === 'boolean') {
            elements.toggleClass('yes', value);
        } else if (typeof value === 'string') {
            elements.text(value);
        }
        elements.attr('data-value', value);
    };

    Dashboard.prototype.setMeter = function ($meter, value, minValue, maxValue) {
        var maxValue = maxValue ? maxValue : $meter.data('max');
        var minAngle = $meter.data('min-angle');
        var maxAngle = $meter.data('max-angle');
        value = Math.min(value, maxValue);
        value = Math.max(value, minValue);
        var offset = (value - minValue) / (maxValue - minValue);
        var angle = (maxAngle - minAngle) * offset + minAngle;
        var updateTransform = function (v) {
            $meter.css({
                'transform': v,
                '-webkit-transform': v,
                '-moz-transform': v,
                '-ms-transform': v
            });
        };
        updateTransform('rotate(' + angle + 'deg)');
    };
})(Funbit.Ets.Telemetry.Dashboard);
