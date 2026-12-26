'use strict';

window.Amber = (() => {
    const sizes = {S:[1,1], M:[2,1], W:[3,1], L:[2,2], XL:[4,2]};
    const labels = {
        speed:tr('Скорость','Speed'), gear:tr('Передача','Gear'), limit:tr('Лимит','Limit'),
        scale:tr('Шкала оборотов','RPM scale'), rpm:tr('Обороты','Engine speed'),
        fuel:tr('Топливо','Fuel'), range:tr('Запас хода','Range'), route:tr('Маршрут','Route'),
        coolant:tr('Охлаждение','Coolant'), lights:tr('Индикаторы','Lights'),
        cruise:tr('Круиз','Cruise'), air:tr('Воздух','Air pressure'),
        oil:tr('Давление масла','Oil pressure'), battery:tr('Напряжение','Voltage'),
        rest:tr('До отдыха','Rest in'), due:tr('До срока','Due in'),
        cargo:tr('Груз','Cargo'), adblue:'AdBlue'
    };
    const commands = {
        startstop:tr('Зажигание','Ignition'), engine:tr('Двигатель','Engine'),
        hazard:tr('Аварийка','Hazards'), parkbrake:tr('Ручник','Park brake'),
        wiperdown:tr('Дворники −','Wipers −'), wiperup:tr('Дворники +','Wipers +'),
        trailer:tr('Сцепка','Coupling'), ok:'OK'
    };
    const alerts = {
        air:tr('Давление воздуха','Air pressure'), oil:tr('Низкое давление масла','Low oil pressure'),
        coolant:tr('Перегрев двигателя','Engine overheating'), battery:tr('Низкое напряжение','Low voltage'),
        speed:tr('Превышение скорости','Speeding'), fuel:tr('Мало топлива','Low fuel'),
        adblue:tr('Мало AdBlue','Low AdBlue')
    };
    const defaults = [tr('Приборы','Instruments'),tr('Рейс','Trip'),tr('Управление','Controls'),tr('Основная','Main')];
    const pageTitle = page => page.name || defaults[page.preset];
    const layout = 'premium.layout.v2';
    const trip = 'amber.trip.v1';
    const read = key => {
        try { return JSON.parse(DashboardPrefs.read(key)); }
        catch { return null; }
    };
    function store(key, value) {
        const json = JSON.stringify(value);
        DashboardPrefs.save(key, json);
        return DashboardPrefs.read(key) === json;
    }
    function page(preset, entries, portrait = entries) {
        return {preset, name:'', wide:Object.entries(entries), tall:Object.entries(portrait)};
    }
    function legacy() {
        return {muted:[], pages:[
            page(0, {scale:'XL',route:'XL',rpm:'L',speed:'XL',fuel:'L',coolant:'M',gear:'S',limit:'S',lights:'M',range:'M'},
                {scale:'XL',speed:'XL',gear:'S',limit:'S',lights:'M',rpm:'M',fuel:'M',coolant:'M',range:'M',route:'XL'}),
            page(1, {route:'XL',fuel:'XL',cargo:'L',due:'L',rest:'L',cruise:'L',oil:'M',air:'M',battery:'M',adblue:'M'}),
            page(2, Object.fromEntries(Object.keys(commands).map(key => [key,'L'])))
        ]};
    }
    function fresh() {
        const keys = {startstop:'S',engine:'S',parkbrake:'S',hazard:'S',wiperdown:'S',wiperup:'S',trailer:'S',ok:'S'};
        const main = page(3,
            {fuel:'L',speed:'L',rpm:'L',gear:'M',limit:'S',range:'S',route:'M',...keys},
            {speed:'L',rpm:'L',fuel:'M',gear:'M',limit:'S',range:'W',route:'M',...keys});
        main.styles = {rpm:{view:'dial'},fuel:{view:'bar'},route:{view:'line'}};
        return {pages:[main],muted:[]};
    }
    function validPage(p) {
        if (typeof p?.name !== 'string' || (!p.name && (!Number.isInteger(p.preset) || !defaults[p.preset]))) return false;
        if (!Array.isArray(p.wide) || !Array.isArray(p.tall) || p.wide.length !== p.tall.length) return false;
        const names = new Set();
        for (const [index, items] of [p.wide,p.tall].entries()) {
            for (const pair of items) {
                if (!Array.isArray(pair)) return false;
                const [id,size] = pair;
                if (typeof id !== 'string' || typeof size !== 'string' || !Object.hasOwn(sizes,size) ||
                    !id.length) return false;
                if (index ? !names.delete(id) : names.has(id)) return false;
                if (!index) names.add(id);
            }
        }
        return true;
    }
    function valid(v) {
        return Array.isArray(v?.pages) && v.pages.length && v.pages.every(validPage) &&
            Array.isArray(v.muted) && v.muted.every(id => Object.hasOwn(alerts,id));
    }
    function load() {
        const saved = read(layout);
        if (valid(saved)) return saved;
        const old = read('amber.layout.v1');
        const next = fresh();
        if (!valid(old)) return next;
        const defaults = legacy().pages;
        next.muted = old.muted;
        for (const p of old.pages) {
            const base = defaults[p.preset];
            if (p.name || !base || ['wide','tall'].some(key =>
                JSON.stringify(p[key]) !== JSON.stringify(base[key]))) next.pages.push(p);
        }
        store(layout,next);
        return next;
    }

    // Only the remaining distance is available. Preserve a matching baseline across reconnects.
    let saved = read(trip);
    function progress(data) {
        const {game,job,jobEvent:event,navigation,cargo,trailer} = data;
        if (!game.connected) return null;
        if (event?.jobFinished || event?.jobDelivered || event?.jobCancelled) {
            if (saved) {
                saved = null;
                store(trip, null);
            }
            return null;
        }
        const meters = navigation?.estimatedDistance;
        const freight = cargo?.cargoId || cargo?.cargo || trailer?.id;
        if (!(meters > 0) || !job.sourceCity || !job.destinationCity || !job.sourceCompany ||
            !job.destinationCompany || !job.deadlineTime || !freight) return null;
        const id = JSON.stringify([game.gameName || 'ETS2',job.sourceCity,job.sourceCompany,
            job.destinationCity,job.destinationCompany,freight,job.deadlineTime]);
        if (saved?.id !== id || !Number.isFinite(saved.meters) || meters > saved.meters) {
            saved = {id, meters};
            store(trip, saved);
        }
        return 1 - meters / saved.meters;
    }
    return {sizes,labels,commands,alerts,pageTitle,load,fresh,legacy,progress,save:value => store(layout,value)};
})();

Amber.views = id => {
    const icons = {both:tr('Значок и текст','Icon and text'),icon:tr('Значок','Icon')};
    if (!Object.hasOwn(Amber.labels,id)) return {...icons,text:tr('Текст','Text')};
    if (id==='lights') return icons;
    if (id==='gear') return {card:tr('Карточка','Card'),big:tr('Крупно','Large')};
    if (id==='route') return {detail:tr('Подробно','Details'),line:tr('Строка','Line'),progress:tr('Прогресс','Progress')};
    if (id==='cargo') return {name:tr('Название','Name'),detail:tr('Подробно','Details')};
    if (['speed','rpm','fuel','adblue','coolant','air','oil','battery'].includes(id))
        return {number:tr('Цифры','Digits'),dial:tr('Шкала','Dial'),bar:tr('Полоса','Bar')};
    return {};
};
