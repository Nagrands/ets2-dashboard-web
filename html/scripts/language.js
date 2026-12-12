'use strict';

const DashboardPrefs = {
    read(key) {
        try { return localStorage.getItem('ets2.' + key); }
        catch { return null; }
    },
    save(key, value) {
        try { localStorage.setItem('ets2.' + key, value); }
        catch { /* Private browsing can disable storage. */ }
    },
    open(name) {
        const url = new URL('/dashboard-host.html', location.href);
        url.searchParams.set('skin', name);
        location.assign(url);
    }
};
const language = DashboardPrefs.read('language') === 'en' ? 'en' : 'ru';
const tr = (ru, en) => language === 'en' ? en : ru;
document.documentElement.lang = language;
const modernPanels = {
    digital: tr('Цифровая', 'Digital'),
    gauges: tr('Со шкалами', 'Twin gauges'),
    controls: tr('С кнопками', 'Touch controls')
};
function panelTitle(skin) {
    if (Object.hasOwn(modernPanels, skin.name)) return modernPanels[skin.name];
    return skin.title.replace(' (multimarca)', tr(' • все марки', ' • all brands'))
        .replace('Dashboard Skin Template', tr('Шаблон панели', 'Dashboard template'))
        .replace('Generic Dashboard', tr('Универсальная', 'Generic'))
        .replace(' Digital Cluster', tr(' • цифровая', ' Digital Cluster'))
        .replace(' Dashboard', '').replace('KMH', tr('км/ч', 'km/h')).replace('MPH', tr('ми/ч', 'mph'));
}
function bindLanguage() {
    const select = document.querySelector('#language');
    select.value = language;
    select.setAttribute('aria-label', tr('Язык', 'Language'));
    select.onchange = () => {
        DashboardPrefs.save('language', select.value);
        if (DashboardPrefs.read('language') !== select.value) {
            select.value = language;
            alert(tr('Разрешите хранение данных сайта в браузере.', 'Allow site storage in your browser.'));
            return;
        }
        location.reload();
    };
}
