export function navigationVoice($,tr,prefs,note,host) {
    const panel=$('#speech'), synth=window.speechSynthesis, lang=tr('ru','en');
    const output=$('#output'), speaker=$('#speaker'), volume=$('#volume'), frequency=$('#frequency');
    const test=$('#testVoice'), sound=$('#sound');
    const id=Array.from(crypto.getRandomValues(new Uint8Array(16)),b=>b.toString(16).padStart(2,'0')).join('');
    const title=tr('Голосовая навигация','Voice guidance');
    sound.hidden=!host;
    sound.title=title;
    sound.setAttribute('aria-label',title);
    $('#speech strong').textContent=title;
    $('#speech header button').onclick=()=>panel.close();
    for (const [field,label] of [[output,tr('Вывод звука','Audio output')],[speaker,tr('Локальный голос','Offline voice')],
        [volume,tr('Громкость','Volume')],[frequency,tr('Частота подсказок','Prompt frequency')]]) {
        field.previousElementSibling.textContent=label;
    }
    output.add(new Option(tr('Выключено','Off'),'off'));
    output.add(new Option(tr('Это устройство','This device'),'active'));
    output.add(new Option(tr('Резерв при потере связи','Backup on disconnect'),'backup'));
    frequency.add(new Option(tr('Только перед манёвром','Final prompt only'),'1'));
    frequency.add(new Option(tr('Обычная','Normal'),'2'));
    frequency.add(new Option(tr('Заранее и перед манёвром','Extra early warning'),'3'));
    test.textContent=tr('Проверить голос','Test voice');
    const stages=new Map();
    let repeat, activeRing, lastExit;
    const key='gps.speaker.'+lang;
    let voices=[],until=0,serial=0,speech,testing=false,failed=false,shared=false;
    for (const [field,fallback] of [[output,'off'],[volume,85],[frequency,2]]) {
        field.value=prefs.read('gps.'+field.id)||fallback;
        field.onchange=()=>prefs.save('gps.'+field.id,field.value);
    }
    const selected=()=>voices.find(v=>v.voiceURI===speaker.value);
    const enabled=()=>!!selected() && !failed && output.value!=='off';
    function status() {
        const active=enabled() && (!shared || Date.now()<until);
        sound.classList.toggle('active',active);
        $('#speech p').textContent=!selected()?tr('Установите локальный русский голос и откройте панель заново.','Install an offline English voice and reopen the dashboard.'):
            failed?tr('Нажмите «Проверить голос», чтобы разрешить звук.','Press Test voice to enable audio.'):
            active?tr('Подсказки звучат здесь','Playing on this device'):
            enabled()?tr('Ожидание переключения','Waiting for handoff'):
            tr('Для резерва откройте эту панель на игровом ПК и выберите резервный режим.','For backup, open this dashboard on the gaming PC and select backup mode.');
    }
    function cancel() {
        if (speech) { speech=null; synth.cancel(); }
    }
    async function renew(claim=false) {
        const token=++serial, start=Date.now();
        if (!shared) { status(); return; }
        const mode=enabled()?(claim?'claim':output.value):'off';
        try {
            const response=await fetch('/api/route/voice',{method:'POST',headers:{
                'X-Dashboard':'1','X-Voice-Id':id,'X-Voice-Mode':mode}});
            const result=response.ok && await response.json();
            if (token!==serial) return;
            until=result.active?start+4000:0;
        } catch { if (token!==serial) return; until=0; }
        if (Date.now()>=until && !testing) cancel();
        status();
    }
    function refresh() {
        voices=(synth?.getVoices()||[]).filter(v=>v.localService && v.lang.toLowerCase().split(/[-_]/)[0]===lang);
        const preferred=speaker.value||prefs.read(key);
        speaker.replaceChildren(...voices.map(v=>new Option(v.name,v.voiceURI)));
        if (voices.some(v=>v.voiceURI===preferred)) speaker.value=preferred;
        test.disabled=!selected();
        status();
    }
    function play(text,preview=false) {
        cancel();
        testing=preview;
        const msg=new SpeechSynthesisUtterance(text);
        msg.voice=selected(); msg.lang=msg.voice.lang; msg.volume=Number(volume.value)/100;
        speech=msg;
        msg.onend=()=>{ if (speech===msg) speech=null; };
        msg.onerror=()=>{
            if (speech!==msg) return;
            speech=null; failed=true; status(); renew();
            note(tr('Проверьте голос в настройках GPS','Check your GPS voice settings'));
        };
        try { synth.speak(msg); } catch { msg.onerror(); }
    }
    refresh();
    synth?.addEventListener('voiceschanged',refresh);
    sound.onclick=()=>{ refresh(); panel.showModal(); };
    speaker.onchange=()=>{ prefs.save(key,speaker.value); failed=false; status(); };
    test.onclick=()=>{
        failed=false;
        play(tr('Через 150 метров поверните направо','In 150 metres turn right'),true);
        if (enabled()) renew(output.value==='active');
    };
    output.addEventListener('change',()=>{
        cancel(); stages.clear(); failed=false;
        renew(output.value==='active');
    });
    if (host) setInterval(()=>{ if (shared && enabled()) renew(); },1800);
    return {
        share(value) {
            shared=value; until=0; serial++; cancel();
            if (enabled()) renew();
        },
        reset() { cancel(); stages.clear(); repeat=activeRing=lastExit=undefined; },
        reconcile(prior,next,remaining,passedFork=false) {
            if (prior?.id!==next.id) {
                cancel();
                stages.clear();
                repeat=activeRing=lastExit=undefined;
                return;
            }
            // Returning to the same fork from another ring segment after
            // passing it is a new lap. A recalculation alone is insufficient.
            if (next.kind==='exit' && lastExit?.id===next.id && remaining[0]?.ring===next.ring &&
                (passedFork || (lastExit.metres<35 && remaining.length>1 &&
                    remaining.reduce((n,e)=>n+e.metres,0)>lastExit.metres+35))) {
                cancel();
                stages.delete(next.id);
                repeat=next.id;
                lastExit=undefined;
            }
        },
        cancel() { if (!testing) cancel(); },
        prompt({turn,metres},label,speed) {
            if (turn.kind==='exit') lastExit={id:turn.id,metres};
            if (!enabled() || (shared && Date.now()>=until)) return;
            if (turn.ring!=null) {
                if (activeRing!==turn.ring) {
                    activeRing=turn.ring;
                    stages.delete(turn.id);
                }
                if (repeat===turn.id && !speech) {
                    repeat=undefined;
                    play(tr('Продолжайте движение по кольцу','Continue around the roundabout'));
                    return;
                }
                const threshold=turn.kind==='exit' ? Math.min(turn.limit,Math.max(12,speed*2/3.6)) :
                    [0,Math.max(30,speed*4/3.6),150,500][Number(frequency.value)];
                if (metres>threshold || stages.has(turn.id) || testing && speech) return;
                stages.set(turn.id,0);
                play(label);
                return;
            }
            if (activeRing!=null) {
                for (const key of stages.keys()) if (typeof key==='string' && /^(enter|exit)\//.test(key)) stages.delete(key);
                activeRing=undefined;
            }
            if (speech) return;
            // Only the trigger distance changes with speed. Remember the stage
            // by route occurrence, even if matching briefly jumps to another turn.
            const finalDistance=Math.max(30,speed*4/3.6);
            const stage=[finalDistance,150,500].findIndex(d=>metres<=d);
            if (stage<0 || stage>=Number(frequency.value) || stage>=(stages.get(turn.id??turn.index)??Infinity)) return;
            stages.set(turn.id??turn.index,stage);
            const distance=Math.round(metres/10)*10;
            play((stage>0?tr('Через '+distance+' метров. ','In '+distance+' metres. '):'')+label);
        }
    };
}
