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
        refresh();
    };
    const undo = [], redo = [];
    let snapshot;
    function remember() {
        if (!draft) return;
        const json = JSON.stringify(draft);
        if (snapshot && snapshot.json!==json) {
            undo.push(snapshot);
            if (undo.length>60) undo.shift();
            redo.length=0;
        }
        snapshot={json,index};
    }
    function restore(from,to) {
        to.push(snapshot);
        snapshot=from.pop();
        draft=JSON.parse(snapshot.json);
        index=snapshot.index;
        selected=null;
        refresh(true);
    }
    function fits(list) {
        const area = find('#workspace');
        return Amber.pack(list,area.clientWidth,area.clientHeight-12).screens.length===1;
    }
    function full() {
        open(tr('Нет места','No room'));
        section.textContent=tr('Уменьшите элементы или создайте страницу.','Reduce widget sizes or create a page.');
        button(section,tr('Новая страница','New page'),()=>namePage(true));
    }
    function resizeWidget(id,size) {
        const list=items(), entry=list.find(item=>item[0]===id);
        const old=entry[1];
        entry[1]=size;
        if (Object.keys(sizes).indexOf(size)>Object.keys(sizes).indexOf(old) && !fits(list)) {
            entry[1]=old;
            return full();
        }
        selected=id;
        refresh();
    }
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
        remember();
        if (reset) find('#viewport').scrollTop = 0;
        const pages = find('#pages'), pager = find('#pager');
        pages.replaceChildren();
        pager.replaceChildren();
        const all = current().pages;
        const hidden = !draft && document.documentElement.classList.contains('controls-hidden');
        const visible = all.map((p,i) => i).filter(i => (draft || all[i].preset!==2 || all[i].wide.length) && (!hidden || !all[i].wide.length ||
            all[i].wide.some(([id]) => Object.hasOwn(labels,id))));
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
        rebuild(items().filter(([id]) => !(hidden && !Object.hasOwn(labels,id))),!!draft,selected,page().styles,reset);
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
        const compact = document.createElement('input');
        compact.type='checkbox';
        compact.checked=!!draft.compactAlerts;
        compact.onchange=()=>{
            draft.compactAlerts=compact.checked;
            remember();
            inspect();
        };
        const toggle=document.createElement('label');
        toggle.append(compact,tr('Значки без подписей','Icons without labels'));
        for (const [id,label] of Object.entries(alerts)) {
            const row = document.createElement('label');
            const check = document.createElement('input');
            check.type = 'checkbox';
            check.checked = !draft.muted.includes(id);
            check.onchange = () => {
                draft.muted = draft.muted.filter(x => x !== id);
                if (!check.checked) draft.muted.push(id);
                remember(); inspect();
            };
            row.append(check,label);
            section.append(row);
        }
        section.append(toggle);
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
                    const size=Object.hasOwn(labels,id)?'M':'S';
                    if (!fits([...items(),[id,size]])) return full();
                    for (const layout of [page().wide,page().tall]) layout.push([id,size]);
                    selected = id;
                    close();
                    refresh();
                    find('.selected').scrollIntoView({block:'nearest'});
                }).disabled = present;
            }
        }
    }
    function transfer(target,remove=false) {
        if (target && !fits([...target[orientation.matches?'tall':'wide'],items().find(a=>a[0]===selected)])) return full();
        if (page().styles?.[selected]) {
            if (target) (target.styles ||= {})[selected]=page().styles[selected];
            if (target || remove) delete page().styles[selected];
        }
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
        button(tools,tr('↶ Назад','↶ Undo'),()=>restore(undo,redo)).disabled=!undo.length;
        button(tools,tr('↷ Вперёд','↷ Redo'),()=>restore(redo,undo)).disabled=!redo.length;
        const title = document.createElement('strong');
        title.textContent = selected ? names[selected] || selected : tr('Выберите прибор','Select a widget');
        const mode = document.createElement('small');
        mode.textContent = orientation.matches ? tr('Портретная','Portrait') : tr('Альбомная','Landscape');
        title.append(mode);
        inspector.append(title);
        if (!selected) return;
        const row = document.createElement('div'), actions = document.createElement('div');
        inspector.append(row,actions);
        const pos = items().findIndex(([id]) => id === selected);
        const entry = items()[pos];
        if (!entry) return;
        for (const size of Object.keys(sizes)) button(row,size,() => {
            resizeWidget(selected,size);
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
        button(actions,tr('Удалить','Delete'),() => transfer(null,true));
        if (!known(selected)) {
            button(actions,tr('Заменить','Replace'),()=>{
                open(tr('Выберите команду','Choose command'));
                for (const [id,label] of Object.entries(commands)) {
                    if (items().some(a=>a[0]===id)) continue;
                    button(section,label,()=>{
                        for (const list of [page().wide,page().tall]) list.find(a=>a[0]===selected)[0]=id;
                        if (page().styles?.[selected]) {
                            page().styles[id]=page().styles[selected];
                            delete page().styles[selected];
                        }
                        selected=id; close(); refresh();
                    });
                }
            });
        }
        const formats = document.createElement('div');
        inspector.insertBefore(formats,actions);
        const style = page().styles?.[selected] || {};
        function change(patch) {
            (page().styles ||= {})[selected]={...style,...patch};
            refresh();
        }
        const views = Amber.views(selected);
        for (const [view,label] of Object.entries(views))
            button(formats,label,()=>change({view}),view===(style.view || Object.keys(views)[0]));
        const color=document.createElement('input');
        color.type='color';
        color.ariaLabel=tr('Цвет','Color');
        color.value=style.color || getComputedStyle(find('.selected')).getPropertyValue('--gold').trim();
        color.onchange=()=>change({color:color.value});
        formats.append(color);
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
        const edge=document.createElement('span');
        edge.className='edge';
        edge.textContent='◢';
        el.append(edge);
        edge.onpointerdown=e=>{
            edge.setPointerCapture(e.pointerId);
            edge.onpointerup=end=>{
                const delta=end.clientX-e.clientX+end.clientY-e.clientY;
                const keys=Object.keys(sizes);
                const next=keys[keys.indexOf(el.dataset.size)+Math.sign(delta)];
                if (next && Math.abs(delta)>12) resizeWidget(id,next);
            };
        };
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
        undo.length=redo.length=0; snapshot=null;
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
    return {refresh,bind,compact:()=>current().compactAlerts,muted:() => current().muted,open,section,editing:() => !!draft};
};
