'use strict';

Amber.editor = function (root, rebuild) {
    const {labels,commands,alerts,pageTitle,sizes} = Amber;
    const names = {...labels,...commands};
    const find = selector => root.querySelector(selector);
    const inspector = find('#inspector'), sheet = find('#sheet'), section = sheet.querySelector('section');
    const orientation = matchMedia('(orientation: portrait)');
    let config = Amber.load(), draft, index = 0, original = 0, selected;
    // A saved layout can refer to commands whose catalogue has not arrived yet.
    const known = id => Object.hasOwn(labels,id) || Object.hasOwn(commands,id);
    Amber.syncCommands = (actions,label,mark) => {
        const previous = Array.isArray(config.commandIds) ? config.commandIds : Object.keys(commands);
        for (const id of Object.keys(commands)) delete commands[id];
        Amber.bindCommand = (el,id) => {
            const a = actions.find(item => item.name===id);
            if (!a) return;
            mark(el,a);
            if (a.icon || id.startsWith('custom-')) {
                const glyph = document.createElement('span');
                glyph.textContent = a.icon || '●';
                el.querySelector('svg')?.replaceWith(glyph);
            }
        };
        for (const a of actions) {
            if (Object.hasOwn(labels,a.name) || a.name in Object.prototype) continue;
            commands[a.name]=names[a.name]=label(a);
        }
        for (const state of [config,draft].filter(Boolean)) {
            const controls = state.pages.find(p => p.preset===2);
            for (const p of state.pages) for (const orientation of ['wide','tall']) {
                p[orientation]=p[orientation].filter(([id])=>known(id));
                if (p===controls) for (const id of Object.keys(commands)) {
                    if (!previous.includes(id) && !p[orientation].some(([key])=>key===id))
                        p[orientation].push([id,'L']);
                }
            }
            state.commandIds=Object.keys(commands);
        }
        if (!known(selected)) selected=null;
        Amber.save(config);
        refresh();
    };
    const current = () => draft || config;
    const page = () => current().pages[index];
    const items = () => page()[orientation.matches ? 'tall' : 'wide'];
    function button(parent,title,action,active) {
        const b = document.createElement('button');
        b.textContent = title;
        b.onclick = action;
        if (active != null) b.setAttribute('aria-pressed',String(active));
        parent.append(b);
        return b;
    }
    function open(title) {
        sheet.querySelector('strong').textContent = title;
        section.replaceChildren();
        if (!sheet.open) sheet.showModal();
        return section;
    }
    const close = () => sheet.close();
    sheet.querySelector('button').onclick = close;
    sheet.querySelector('button').ariaLabel = tr('Закрыть','Close');

    function refresh(reset = false) {
        if (reset) find('#viewport').scrollTop = 0;
        const pages = find('#pages'), pager = find('#pager');
        pages.replaceChildren();
        pager.replaceChildren();
        const all = current().pages;
        const hidden = !draft && document.documentElement.classList.contains('controls-hidden');
        const visible = all.map((p,i) => i).filter(i => (draft || all[i].preset!==2 || all[i].wide.length) && (!hidden || !all[i].wide.length ||
            all[i].wide.some(([id]) => !commands[id])));
        if (visible.length && !visible.includes(index)) {
            index = visible.reduce((a,b) => Math.abs(a-index) <= Math.abs(b-index) ? a : b);
        }
        visible.forEach(i => {
            const p = all[i];
            const go = () => { index = i; selected = null; refresh(true); };
            const tab = button(pages,pageTitle(p),go,index === i);
            tab.title = pageTitle(p);
            const dot = button(pager,i === index ? '●' : '○',go,index === i);
            dot.ariaLabel = pageTitle(p);
        });
        if (draft) button(pages,'＋',() => namePage(true)).ariaLabel = tr('Создать страницу','New page');
        pages.querySelector('[aria-pressed=true]')?.scrollIntoView({block:'nearest',inline:'nearest'});
        root.classList.toggle('editing',!!draft);
        find('#edit').hidden = !!draft;
        find('#save').hidden = find('#cancel').hidden = inspector.hidden = !draft;
        controlTab.hidden = !!draft;
        rebuild(items().filter(([id]) => known(id) && !(hidden && commands[id])),!!draft,selected);
        if (!visible.length) find('#grid').textContent = tr('Управление свёрнуто', 'Controls hidden');
        if (draft) inspect();
    }
    function namePage(create) {
        open(create ? tr('Новая страница','New page') : tr('Название страницы','Page name'));
        const input = document.createElement('input');
        input.value = create ? '' : pageTitle(page());
        input.maxLength = 32;
        input.placeholder = tr('Название','Name');
        input.ariaLabel = input.placeholder;
        section.append(input);
        const apply = button(section,tr('Готово','Done'),() => {
            const name = input.value.trim();
            if (!name) return input.focus();
            if (create) {
                index = draft.pages.push({name,wide:[],tall:[]}) - 1;
                selected = null;
            } else page().name = name;
            close();
            refresh(true);
        });
        input.onkeydown = e => { if (e.key === 'Enter') apply.click(); };
        input.focus();
    }
    function manage() {
        open(pageTitle(page()));
        button(section,tr('Переименовать','Rename'),() => namePage(false));
        button(section,tr('Дублировать','Duplicate'),() => {
            const copy = structuredClone(page());
            copy.name = pageTitle(copy) + ' · 2';
            draft.pages.splice(++index,0,copy);
            close();
            refresh(true);
        });
        for (const step of [-1,1]) {
            if (!draft.pages[index + step]) continue;
            button(section,step < 0 ? tr('← Левее','← Move left') : tr('Правее →','Move right →'),() => {
                const [p] = draft.pages.splice(index,1);
                draft.pages.splice(index += step,0,p);
                close();
                refresh();
            });
        }
        if (draft.pages.length > 1) button(section,tr('Удалить страницу','Delete page'),() => {
            draft.pages.splice(index,1);
            index = Math.min(index,draft.pages.length-1);
            selected = null;
            close();
            refresh(true);
        });
        button(section,tr('Вернуть исходные страницы','Restore default pages'),() => {
            open(tr('Заменить все страницы в черновике?','Replace all draft pages?'));
            button(section,tr('Восстановить','Restore'),() => {
                draft.pages = Amber.fresh().pages;
                index = 0;
                selected = null;
                close();
                refresh(true);
            });
        });
    }
    function alertSettings() {
        open(tr('Предупреждения','Warnings'));
        for (const [id,label] of Object.entries(alerts)) {
            const row = document.createElement('label');
            const check = document.createElement('input');
            check.type = 'checkbox';
            check.checked = !draft.muted.includes(id);
            check.onchange = () => {
                draft.muted = draft.muted.filter(x => x !== id);
                if (!check.checked) draft.muted.push(id);
            };
            row.append(check,label);
            section.append(row);
        }
    }
    function add() {
        open(tr('Добавить виджет','Add widget'));
        for (const [group,entries] of [[tr('Приборы','Instruments'),labels],[tr('Кнопки','Controls'),commands]]) {
            const h = document.createElement('b');
            h.textContent = group;
            section.append(h);
            for (const [id,label] of Object.entries(entries)) {
                const present = items().some(([key]) => key === id);
                button(section,label,() => {
                    for (const layout of [page().wide,page().tall]) layout.push([id,'M']);
                    selected = id;
                    close();
                    refresh();
                    find('.selected').scrollIntoView({block:'nearest'});
                }).disabled = present;
            }
        }
    }
    function transfer(target) {
        for (const key of ['wide','tall']) {
            const list = page()[key];
            const [entry] = list.splice(list.findIndex(([id]) => id === selected),1);
            if (target) target[key].push(entry);
        }
        selected = null;
        refresh();
    }
    function reorder(from,to) {
        const list = items();
        if (from < 0 || !list[to] || from === to) return;
        const [item] = list.splice(from,1);
        list.splice(to,0,item);
        selected = item[0];
        refresh();
        find('.selected').scrollIntoView({block:'nearest'});
    }
    function inspect() {
        inspector.replaceChildren();
        const tools = document.createElement('div');
        inspector.append(tools);
        button(tools,tr('＋ Виджет','＋ Widget'),add);
        button(tools,tr('Страница','Page'),manage);
        button(tools,tr('Сигналы','Alerts'),alertSettings);
        const title = document.createElement('strong');
        title.textContent = selected ? names[selected] : tr('Выберите прибор','Select a widget');
        const mode = document.createElement('small');
        mode.textContent = orientation.matches ? tr('Портретная','Portrait') : tr('Альбомная','Landscape');
        title.append(mode);
        inspector.append(title);
        if (!selected) return;
        const row = document.createElement('div'), actions = document.createElement('div');
        inspector.append(row,actions);
        const pos = items().findIndex(([id]) => id === selected);
        const entry = items()[pos];
        for (const size of Object.keys(sizes)) button(row,size,() => {
            entry[1] = size;
            refresh();
            find('.selected').scrollIntoView({block:'nearest'});
        },entry[1] === size);
        button(actions,'↑',() => reorder(pos,pos-1)).disabled = pos === 0;
        button(actions,'↓',() => reorder(pos,pos+1)).disabled = pos === items().length-1;
        if (draft.pages.length > 1) button(actions,tr('Перенести','Move to'),() => {
            open(tr('На страницу','Move to page'));
            for (const p of draft.pages) {
                if (p === page()) continue;
                button(section,pageTitle(p),() => { close(); transfer(p); })
                    .disabled = p.wide.some(([id]) => id === selected);
            }
        });
        button(actions,tr('Скрыть','Hide'),() => transfer(null));
    }
    // Only the handle captures touches. The rest of the tile can scroll naturally.
    function bind(el,id) {
        el.onclick = () => {
            selected = id;
            find('.selected')?.classList.remove('selected');
            el.classList.add('selected');
            inspect();
        };
        const handle = document.createElement('span');
        handle.className = 'handle';
        handle.textContent = '⠿';
        el.append(handle);
        handle.onpointerdown = e => {
            if (!e.isPrimary || e.button !== 0) return;
            handle.setPointerCapture(e.pointerId);
            let target;
            const viewport = find('#viewport');
            handle.onpointermove = move => {
                const rect = viewport.getBoundingClientRect();
                if (move.clientY < rect.top+30) viewport.scrollTop -= 14;
                if (move.clientY > rect.bottom-30) viewport.scrollTop += 14;
                target?.classList.remove('drop');
                target = document.elementFromPoint(move.clientX,move.clientY)?.closest('#grid .widget');
                target?.classList.add('drop');
            };
            handle.onpointercancel = handle.onpointerup = end => {
                handle.onpointermove = null;
                target?.classList.remove('drop');
                if (target && end.type === 'pointerup') {
                    const order = items().map(([key]) => key);
                    reorder(order.indexOf(id),order.indexOf(target.dataset.id));
                }
            };
        };
    }
    const edit = find('#edit'), save = find('#save'), cancel = find('#cancel');
    edit.textContent = tr('Настроить','Edit');
    cancel.textContent = tr('Отмена','Cancel');
    save.textContent = tr('Готово','Done');
    edit.onclick = () => {
        draft = structuredClone(config);
        original = index;
        selected = null;
        refresh();
    };
    save.onclick = cancel.onclick = e => {
        if (e.currentTarget === save) {
            config = draft;
            find('#notice').textContent = Amber.save(config) ? '' :
                tr('Хранилище недоступно. Изменения действуют до перезагрузки.',
                    'Storage unavailable. Changes last until reload.');
        } else index = original;
        selected = draft = null;
        refresh(true);
    };
    document.addEventListener('controlsvisibilitychange', () => {
        if (!draft) refresh(true);
    });
    orientation.addEventListener('change',() => refresh(true));
    return {refresh,bind,muted:() => current().muted,open,section,editing:() => !!draft};
};
