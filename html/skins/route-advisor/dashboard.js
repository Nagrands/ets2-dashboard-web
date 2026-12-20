(() => {
    const proto = Funbit.Ets.Telemetry.Dashboard.prototype;
    let update, last = -Infinity;
    proto.initialize = () => {
        import('/skins/route-advisor/advisor.js').then(({mount}) => {
            update = mount(tr,DashboardPrefs,true);
        }).catch(() => {
            document.querySelector('#welcome h2').textContent = tr('Ошибка загрузки GPS','GPS could not load');
        });
    };
    proto.filter = data => {
        data.hour = Number(data.game.time?.slice(11,13));
        const time = /T(\d{2}):(\d{2})/.exec(data.game.time);
        data.gpsMinute = time ? Number(time[1])*60+Number(time[2]) : null;
        return data;
    };
    proto.render = data => {
        const now = performance.now();
        if (update && now-last > 65) { last = now; update(data); }
    };
})();
