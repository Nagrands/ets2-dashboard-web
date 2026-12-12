'use strict';

const find = selector => document.querySelector(selector);
const T = Funbit.Ets.Telemetry;
const config = T.Configuration.getInstance();
const statusLine = find('#status');
const dialog = find('dialog');
bindLanguage();
find('h1').textContent = tr('Приборные панели', 'Dashboards');
find('#new-title').textContent = tr('Современные', 'Modern');
find('#old-title').textContent = tr('Классические', 'Classic');
find('label').textContent = T.Strings.enterServerIpMessage;
find('#connect').textContent = tr('Подключиться', 'Connect');
find('#cancel').textContent = tr('Отмена', 'Cancel');
find('#cancel').onclick = () => dialog.close();
find('#server').textContent = location.host;
find('#server').onclick = () => {
    find('#host').value = location.hostname;
    dialog.showModal();
};
find('form').onsubmit = event => {
    event.preventDefault();
    const host = find('#host').value.trim();
    if (host === location.hostname) dialog.close();
    else location.assign('http://' + host + ':25555/');
};

function showPanels(skins) {
    for (const skin of skins) {
        const modern = Object.hasOwn(modernPanels, skin.name);
        const card = document.createElement('button');
        card.className = 'card';
        const img = new Image();
        img.alt = '';
        img.loading = 'lazy';
        img.src = '/skins/' + encodeURIComponent(skin.name) + (language === 'en' ? '/dashboard.en.jpg' : '/dashboard.jpg');
        img.onerror = () => { img.onerror = null; img.src = img.src.replace('.en.jpg', '.jpg'); };
        const title = document.createElement('strong');
        title.textContent = panelTitle(skin);
        const credit = document.createElement('small');
        credit.textContent = modern ? {
            digital: tr('Скорость и запас топлива', 'Speed and fuel level'),
            gauges: tr('Спидометр и тахометр', 'Speedometer and tachometer'),
            controls: tr('Крупные сенсорные кнопки', 'Large touch controls')
        }[skin.name] : skin.author.replace('redesenho SVG', tr('обновление SVG', 'SVG redesign'))
            .replace('modelo do cluster-kit', tr('шаблон cluster-kit', 'cluster-kit template'));
        card.append(img, title, credit);
        card.onclick = () => DashboardPrefs.open(skin.name);
        find(modern ? '#modern' : '#classic').append(card);
        if (skin.name === DashboardPrefs.read('panel')) {
            const resume = find('#resume');
            resume.hidden = false;
            resume.textContent = tr('Открыть снова · ', 'Resume · ') + title.textContent;
            resume.onclick = card.onclick;
        }
    }
}

async function checkGame() {
    try {
        const response = await fetch('/api/ets2/telemetry', {cache:'no-store', signal: AbortSignal.timeout(4000)});
        if (!response.ok) throw Error();
        const active = (await response.json()).game?.connected;
        statusLine.classList.toggle('live', !!active);
        statusLine.textContent = active ? tr('Игра подключена', 'Game connected') : T.Strings.connectedAndWaitingForDrive;
    } catch {
        statusLine.classList.remove('live');
        statusLine.textContent = T.Strings.disconnectedFromServer;
    }
    setTimeout(checkGame, 5000);
}

function load() {
    if (!config.skins.length) {
        statusLine.textContent = T.Strings.couldNotConnectToServer;
        setTimeout(() => config.reload(location.hostname, load, load), 3000);
        return;
    }
    showPanels(config.skins);
    checkGame();
}
statusLine.textContent = T.Strings.connecting;
config.initialized.done(load);
