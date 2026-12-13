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

const filters = find('#filters');
const search = find('#search');
const cards = [];
let category = 'all';
function readFavorites() {
    try {
        const saved = JSON.parse(DashboardPrefs.read('favorites'));
        return new Set(Array.isArray(saved) ? saved : []);
    } catch { return new Set(); }
}
const favorites = readFavorites();
const normalize = text => text.toLowerCase().replace(/[-/•]/g, ' ').replace(/\s+/g, ' ').trim();

function filterPanels() {
    const query = normalize(search.value);
    for (const { tile, group, name, keywords, star } of cards) {
        const saved = favorites.has(name);
        star.setAttribute('aria-pressed', saved);
        const matches = category === 'all' || category === group || (category === 'favorites' && saved);
        tile.hidden = !matches || !keywords.includes(query);
    }
    for (const button of filters.children) {
        button.setAttribute('aria-pressed', button.dataset.group === category);
    }
    find('#favorite-count').textContent = cards.filter(card => favorites.has(card.name)).length;
    for (const group of document.querySelectorAll('.cards')) {
        group.parentElement.hidden = !group.querySelector('.tile:not([hidden])');
    }
    find('#empty').hidden = cards.some(card => !card.tile.hidden);
    find('#empty p').textContent = category === 'favorites' && !query
        ? tr('Нажмите звезду на карточке, чтобы добавить панель в избранное.',
            'Tap the star on a dashboard to add it to your favorites.')
        : tr('Панелей не найдено', 'No dashboards found');
}

function setupFilters() {
    filters.setAttribute('aria-label', tr('Фильтр панелей', 'Filter dashboards'));
    const groups = {
        all: tr('Все', 'All'), modern: find('#new-title').textContent,
        classic: find('#old-title').textContent, favorites: tr('Избранное', 'Favorites')
    };
    for (const [group, label] of Object.entries(groups)) {
        const button = document.createElement('button');
        button.dataset.group = group;
        button.textContent = label;
        if (group === 'favorites') {
            button.title = label;
            button.setAttribute('aria-label', label);
            button.textContent = '★ ';
            const count = document.createElement('span');
            count.id = 'favorite-count';
            button.append(count);
        }
        button.onclick = () => { category = group; filterPanels(); };
        filters.append(button);
    }
    search.placeholder = tr('Поиск по названию', 'Search by name');
    search.setAttribute('aria-label', search.placeholder);
    search.oninput = filterPanels;
    find('#reset').textContent = tr('Показать все панели', 'Show all dashboards');
    find('#reset').onclick = () => {
        category = 'all';
        search.value = '';
        filterPanels();
        filters.firstElementChild.focus();
    };
    find('.tools').hidden = false;
    filterPanels();
}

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
        const group = modern ? 'modern' : 'classic';
        const tile = document.createElement('div');
        tile.className = 'tile';
        const star = document.createElement('button');
        star.className = 'star';
        star.title = tr('Избранное', 'Favorites') + ' · ' + title.textContent;
        star.setAttribute('aria-label', star.title);
        star.onclick = () => {
            if (favorites.has(skin.name)) favorites.delete(skin.name);
            else favorites.add(skin.name);
            DashboardPrefs.save('favorites', JSON.stringify([...favorites]));
            filterPanels();
            if (tile.hidden) filters.querySelector('[aria-pressed=true]').focus();
        };
        tile.append(card, star);
        find('#' + group).append(tile);
        cards.push({ tile, group, star, name: skin.name, keywords: normalize(title.textContent + ' ' + skin.name) });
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
    setupFilters();
    checkGame();
}
statusLine.textContent = T.Strings.connecting;
config.initialized.done(load);
