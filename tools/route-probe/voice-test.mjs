import assert from 'node:assert/strict';
import {navigationVoice} from '../../html/skins/route-advisor/voice.js';

const spoken=[];
let cancelled=0;
globalThis.window={speechSynthesis:{
    getVoices:()=>[{voiceURI:'local',lang:'ru-RU',localService:true}],
    speak:msg=>spoken.push(msg),cancel(){ cancelled++; },addEventListener(){}
}};
globalThis.Option=class {};
globalThis.SpeechSynthesisUtterance=class { constructor(text){ this.text=text; } };
const fields={};
const field=name=>fields[name]??={id:name.slice(1),value:'local',previousElementSibling:{},
    classList:{toggle(){}},add(){},replaceChildren(){},setAttribute(){},addEventListener(){}};
const voice=navigationVoice(field,ru=>ru,{read:key=>key==='gps.output'?'active':null},assert.fail,false);
const guide=(id,metres,speed)=>voice.prompt({turn:{id,index:id},metres},id,speed);
guide('A',80,100);
guide('A',75,90);
guide('A',70,85);
assert.equal(spoken.length,1);
guide('B',60,90);
assert.equal(cancelled,0);
spoken[0].onend();
guide('A',66,80);
guide('B',55,90);
assert.deepEqual(spoken.map(m=>m.text),['A','B']);
spoken[1].onend();
guide('A',50,75);
assert.equal(spoken.length,2);
voice.reset();
guide('A',145,80);
spoken[2].onend();
guide('A',70,80);
assert.equal(spoken.length,4);
console.log('Voice stages OK');
