'use strict';

const find = selector => document.querySelector(selector);
const T = Funbit.Ets.Telemetry;
const config = T.Configuration.getInstance();
const statusLine = find('#status');
const dialog = find('dialog');
bindLanguage();
find('h1').textContent = tr('Приборные панели', 'Dashboards');
find('.heading p').textContent = tr('Выберите интерфейс для второго экрана или планшета.', 'Choose a dashboard for your second screen or tablet.');
find('#all-brands').textContent = tr('Все марки →', 'All brands →');
find('#all-brands').onclick = () => filters.querySelector('[data-group=classic]').click();
find('#new-title').textContent = tr('Современные', 'Modern');
find('#old-title').textContent = tr('Классические', 'Classic');
find('#custom-title').textContent = tr('Пользовательские', 'Custom');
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
// Keep the pressed target in place when an empty search loses focus on pointerdown.
const toolbar = find('.tools');
function releaseToolbar() {
    toolbar.classList.remove('keep-space');
}
document.addEventListener('pointerdown', event => {
    if (event.isPrimary && document.activeElement === search && !search.value && event.target !== search)
        toolbar.classList.add('keep-space');
}, true);
document.addEventListener('pointerup', () => {
    if (toolbar.classList.contains('keep-space')) requestAnimationFrame(releaseToolbar);
}, true);
document.addEventListener('pointercancel', releaseToolbar, true);
window.addEventListener('blur', releaseToolbar);
const cards = [];
let category = 'all';
function readSet(key) {
    try {
        const saved = JSON.parse(DashboardPrefs.read(key));
        return new Set(Array.isArray(saved) ? saved : []);
    } catch { return new Set(); }
}
const favorites = new Set([...readSet('favorites')].map(canonicalPanel));
const collapsed = readSet('collapsedGroups');
const collections = new Map();

function collection(group, skin) {
    const brand = typeof skin.brand === 'string' ? skin.brand.trim() : '';
    const kind = brand ? 'brand' : group === 'custom' ? 'unknown' :
        skin.name === 'template' ? 'template' : 'universal';
    const key = group + '/' + kind + '/' + brand;
    if (!collections.has(key)) {
        const label = brand || {
            unknown: tr('Без марки', 'No brand'), template: tr('Шаблоны', 'Templates'),
            universal: tr('Универсальные', 'Universal')
        }[kind];
        const header = document.createElement('button');
        header.className = 'collection';
        const grid = document.createElement('div');
        grid.className = 'cards';
        grid.id = 'cards-' + collections.size;
        header.setAttribute('aria-controls', grid.id);
        header.onclick = () => {
            if (normalize(search.value)) {
                grid.hidden = !grid.hidden;
                header.setAttribute('aria-expanded', !grid.hidden);
                return;
            }
            if (!collapsed.delete(key)) collapsed.add(key);
            DashboardPrefs.save('collapsedGroups', JSON.stringify([...collapsed]));
            filterPanels();
        };
        collections.set(key, {key, label, header, grid, group, kind});
    }
    return collections.get(key).grid;
}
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
    for (const {key, label, header, grid} of collections.values()) {
        const count = grid.querySelectorAll('.tile:not([hidden])').length;
        header.hidden = !count;
        header.textContent = label;
        header.dataset.count = count;
        grid.hidden = !count || (!query && collapsed.has(key));
        header.setAttribute('aria-expanded', !grid.hidden);
    }
    const overview = category === 'all' && !query && find('#brands').childElementCount > 0;
    find('#brands').hidden = !overview;
    find('#all-brands').hidden = !overview;
    find('#classic').hidden = overview;
    for (const group of document.querySelectorAll('.collections')) {
        const count = group.querySelectorAll('.tile:not([hidden])').length;
        group.parentElement.hidden = !count;
        group.parentElement.querySelector('h2').dataset.count = count;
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
        all: tr('Все панели', 'All dashboards'), modern: find('#new-title').textContent,
        classic: find('#old-title').textContent, custom: find('#custom-title').textContent,
        favorites: tr('Избранное', 'Favorites')
    };
    for (const [group, label] of Object.entries(groups)) {
        if (!['all', 'favorites'].includes(group) && !cards.some(card => card.group === group)) continue;
        const button = document.createElement('button');
        button.dataset.group = group;
        button.textContent = label;
        if (group === 'favorites') {
            button.title = label;
            button.setAttribute('aria-label', label);
            button.textContent = label + ' ';
            const count = document.createElement('span');
            count.id = 'favorite-count';
            button.append(count);
        }
        button.onclick = () => { category = group; filterPanels(); };
        filters.append(button);
    }
    search.placeholder = tr('Найти панель…', 'Find a dashboard…');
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
    const badges = new Map([
        ['premium-digital', tr('Настраиваемая', 'Customizable')],
        ['route-advisor', tr('Навигация', 'Navigation')]
    ]);
    for (const skin of [...skins].sort((a,b) => (a.order ?? Infinity) - (b.order ?? Infinity))) {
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
        credit.className = 'credit';
        const author = skin.credits?.[language] || skin.author;
        const description = skin.descriptions?.[language];
        const info = document.createElement('span');
        info.className = 'info';
        info.append(title);
        card.append(img, info);
        if (description && description !== author) {
            const summary = document.createElement('small');
            summary.textContent = description;
            info.append(summary);
        }
        if (author) {
            credit.textContent = author;
            info.append(credit);
        }
        card.onclick = () => DashboardPrefs.open(skin.name);
        const group = ['modern','classic'].includes(skin.category) ? skin.category : 'custom';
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
        if (badges.has(skin.name)) {
            tile.dataset.skin = skin.name;
            const badge = document.createElement('span');
            badge.className = 'badge';
            badge.setAttribute('aria-hidden', 'true');
            badge.textContent = badges.get(skin.name);
            tile.append(badge);
        }
        tile.append(card, star);
        collection(group, skin).append(tile);
        cards.push({ tile, group, star, name: skin.name, keywords: normalize(title.textContent + ' ' + skin.name + ' ' + (skin.brand || '')) });
        if (skin.name === canonicalPanel(DashboardPrefs.read('panel'))) {
            const resume = find('#resume');
            resume.hidden = false;
            const caption = document.createElement('span');
            const last = document.createElement('small');
            last.textContent = tr('Последняя панель', 'Last dashboard');
            caption.append(last, title.textContent);
            const action = document.createElement('b');
            action.textContent = tr('Продолжить', 'Resume');
            resume.append(img.cloneNode(), caption, action);
            resume.onclick = card.onclick;
        }
    }
    const rank = {brand:0, universal:1, unknown:1, template:2};
    const sorted = [...collections.values()].sort((a,b) =>
        rank[a.kind] - rank[b.kind] || a.label.localeCompare(b.label, language));
    for (const {group, header, grid, kind} of sorted) {
        if (group === 'modern' && kind === 'universal') {
            header.classList.add('universal');
            grid.classList.add('featured');
        }
        find('#' + group).append(header, grid);
    }
    for (const brand of ['DAF', 'Scania', 'Volvo']) {
        const entry = sorted.find(item => item.group === 'classic' && item.label === brand);
        if (!entry) continue;
        const shortcut = document.createElement('button');
        const caption = document.createElement('span');
        const hint = document.createElement('small');
        hint.textContent = tr('Панели по марке', 'Dashboards by brand');
        caption.append(brand, hint);
        shortcut.append(entry.grid.querySelector('img').cloneNode(), caption);
        shortcut.onclick = () => {
            search.value = brand;
            filters.querySelector('[data-group=classic]').click();
            entry.header.focus();
        };
        find('#brands').append(shortcut);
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
