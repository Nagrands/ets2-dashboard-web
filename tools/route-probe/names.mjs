// Display metadata is optional. A missing or unreadable translation must not drop a DLC.
export function gameNames(archives) {
    const units={cities:new Map(),companies:new Map()};
    const translations={ru:new Map(),en:new Map()};
    function files(archive,dir,visit) {
        let entries;
        try { entries=archive.has(dir)?archive.list(dir):[]; } catch { return; }
        for (const file of entries) {
            if (!/^[\w.-]+\.s[iu]i$/i.test(file)) continue;
            try { visit(archive.read(dir+'/'+file).toString('utf8')); } catch { /* optional */ }
        }
    }
    for (const archive of [...archives].reverse()) {
        for (const [locale,lang] of [['ru_ru','ru'],['en_us','en'],['en_gb','en']]) {
            files(archive,'locale/'+locale,text=>{
                const keys=[...text.matchAll(/^\s*key\[\d*\]\s*:\s*"([^"]+)"/gm)];
                let i=0;
                for (const [,value] of text.matchAll(/^\s*val\[\d*\]\s*:\s*"([^"]*)"/gm)) {
                    const key=keys[i++]?.[1];
                    if (key && value.trim()) translations[lang].set(key,value);
                }
            });
        }
        for (const dir of ['def/city','def/company']) files(archive,dir,text=>{
            for (const [,type,id,body] of text.matchAll(/\b(city_data|company_permanent)\s*:\s*(?:\w+\.)+(\w+)\s*\{([^{}]*)\}/g)) {
                const group=type==='city_data'?'cities':'companies';
                const original=body.match(/\b(?:city_name|name)\s*:\s*"([^"]+)"/)?.[1];
                const localized=body.match(/\b(?:city_name_localized|name_localized)\s*:\s*"([^"]+)"/)?.[1];
                units[group].set(id,{original,localized});
            }
        });
    }
    const names={cities:{},companies:{}};
    for (const group of Object.keys(units)) {
        for (const [id,{original,localized}] of units[group]) {
            const key=(localized || original)?.match(/^@@(.+)@@$/)?.[1];
            const entry={original:original?.startsWith('@@')?undefined:original};
            for (const lang of ['ru','en']) entry[lang]=translations[lang].get(key);
            names[group][id]=entry;
        }
    }
    return names;
}
