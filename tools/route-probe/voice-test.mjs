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

voice.reset();
spoken.length=0;
const enter={kind:'circle',ring:7,id:'enter/7/a',number:3};
const exit={kind:'exit',ring:7,id:'exit/7/a',limit:18};
const say=(turn,metres,label)=>voice.prompt({turn,metres},label,30);
say(enter,120,'Кольцо');
voice.reconcile(enter,{...enter,index:12},[]);
say(enter,50,'Кольцо');
say(exit,25,'Съезд');
assert.equal(spoken.length,1);
say(exit,10,'Съезд');
assert.deepEqual(spoken.map(m=>m.text),['Кольцо','Съезд']);
voice.reconcile(exit,exit,[{ring:7,metres:12}]);
say(exit,9,'Съезд');
assert.equal(spoken.length,2);
voice.reconcile(exit,exit,[{ring:7,metres:40},{ring:7,metres:45}]);
say(exit,82,'Съезд');
say(exit,75,'Съезд');
say(exit,10,'Съезд');
assert.deepEqual(spoken.slice(2).map(m=>m.text),['Продолжайте движение по кольцу','Съезд']);
const before=cancelled;
const changed={...exit,id:'exit/7/b'};
voice.reconcile(exit,changed,[]);
assert.equal(cancelled,before+1);
say(changed,7,'Другой съезд');
voice.reset();
assert.equal(cancelled,before+2);
say(enter,100,'Кольцо');
assert.equal(spoken.at(-1).text,'Кольцо');
console.log('Roundabout voice, cancellation and recalculation OK');

import {cue,instructions} from '../../html/skins/route-advisor/guidance.js';
const en=(_,english)=>english;
window.speechSynthesis.getVoices=()=>[{voiceURI:'local',lang:'en-US',localService:true}];
const english=navigationVoice(field,en,{read:key=>key==='gps.output'?'active':null},assert.fail,false);
const prompt=(turn,metres)=>english.prompt({turn,metres},cue(turn,instructions(en),en)[1],25);
spoken.length=0;
prompt({...enter,number:null},100);
prompt(exit,9);
english.reconcile(exit,exit,[{ring:7,metres:23}],true);
prompt(exit,21);
prompt(exit,8);
assert.deepEqual(spoken.map(m=>m.text),['Roundabout ahead','Exit the roundabout',
    'Continue around the roundabout','Exit the roundabout']);
english.reset();
prompt(enter,130);
assert.equal(spoken.at(-1).text,'At the roundabout, take the third exit');
console.log('English instructions and unnumbered exits OK');
