// Bundle a standalone offline viewer with the same renderer as the Java host.
import fs from 'node:fs';
import {execFileSync} from 'node:child_process';
const base='html/skins/route-advisor/';
const code=execFileSync(process.argv[2] || 'esbuild',[base+'advisor.js','--bundle','--global-name=Advisor','--format=iife'],{encoding:'utf8'});
const read=file=>fs.readFileSync(base+'dashboard.'+file,'utf8');
fs.mkdirSync('dist',{recursive:true});
fs.writeFileSync('dist/RouteAdvisor.html',`<!doctype html>
<html lang="ru"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Route Advisor • ETS2</title><style>
body{margin:0;background:#09121c;color:white;font:600 14px system-ui}
nav{display:flex;align-items:center;justify-content:space-between;padding:0 16px;height:44px}
nav a{color:#69e4cd}
${read('css')}</style>
<nav>Route Advisor · ETS2 <a href="?en">English</a></nav>
${read('html')}
<script>${code}
const en=location.search==='?en';
if(en){document.documentElement.lang='en';document.querySelector('a').textContent='Русский';document.querySelector('a').href='?ru';}
Advisor.mount((ru,english)=>en?english:ru,{
 read(k){try{return localStorage.getItem(k)}catch{}},
 save(k,v){try{localStorage.setItem(k,v)}catch{}}
},false);
</script></html>`);
