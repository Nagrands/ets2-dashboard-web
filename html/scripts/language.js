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
function panelTitle(skin) {
    return skin.titles?.[language] || skin.title || skin.name;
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
