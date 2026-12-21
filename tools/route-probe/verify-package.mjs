// Exercise a disposable copy of the extracted distribution, never the user's settings.
import assert from 'node:assert/strict';
import {spawn} from 'node:child_process';
import {once} from 'node:events';
import fs from 'node:fs';
import {createServer} from 'node:net';
import os from 'node:os';
import {join,resolve} from 'node:path';
import {setTimeout as delay} from 'node:timers/promises';
import {defs,fixture} from './fixtures.mjs';

const original=resolve(process.argv[2]);
const windows=process.platform==='win32';
if (!windows) assert.ok(process.env.JAVA_HOME,'Set JAVA_HOME for a non-Windows JAR check');
const temp=fs.mkdtempSync(join(fs.realpathSync.native(os.tmpdir()),'GPS test '));
const app=join(temp,'app'), game=join(temp,'Игра ETS2'), maps=join(app,'maps','ets2');
const cache=join(maps,'network.local.json'), legacy=join(app,'network.local.json');
const report=()=>JSON.parse(fs.readFileSync(join(maps,'report.json'),'utf8'));
let child,base;

function copyPackage(source,destination) {
    fs.mkdirSync(destination);
    for (const entry of fs.readdirSync(source,{withFileTypes:true})) {
        const from=join(source,entry.name), to=join(destination,entry.name);
        if (entry.isDirectory()) copyPackage(from,to);
        else {
            assert(entry.isFile(),'Unexpected package entry: '+entry.name);
            fs.copyFileSync(from,to);
            assert.equal(fs.statSync(to).size,fs.statSync(from).size,entry.name);
        }
    }
}

async function waitFor(name,condition,timeout=75000) {
    const end=Date.now()+timeout;
    do {
        if (child.exitCode!==null || child.signalCode) throw Error('Server exited during '+name+' ('+(child.exitCode ?? child.signalCode)+')');
        if (await condition()) return;
        await delay(500);
    } while (Date.now()<end);
    throw Error('Timed out during '+name);
}

function api(path,body) {
    return fetch(base+path,{headers:{'X-Dashboard':'1'},signal:AbortSignal.timeout(4000),
        ...(body ? {method:'POST',body:JSON.stringify(body)} : {})});
}
async function plan() {
    const response=await api('plan');
    assert.equal(response.status,200);
    return response.json();
}
async function start() {
    const server=createServer();
    server.listen(0,'127.0.0.1');
    await once(server,'listening');
    const port=server.address().port;
    await new Promise(done=>server.close(done));
    base='http://127.0.0.1:'+port+'/api/route/';
    const args=['--sem-janela','--dados-teste','--porta='+port];
    const env={...process.env};
    for (const key of Object.keys(env)) {
        if (/^(path|java_home|node_options|node_path|java_tool_options|jdk_java_options|_java_options)$/i.test(key))
            delete env[key];
    }
    env.PATH=windows ? join(process.env.SystemRoot,'System32') : '/usr/bin:/bin';
    const exe=windows ? join(app,'ets2-dashboard-web.exe') : join(process.env.JAVA_HOME,'bin/java');
    if (!windows) args.unshift('-cp',join(app,'app/ets2-dashboard-web.jar'),'ets2painelweb.App');
    child=spawn(exe,args,{cwd:app,windowsHide:true,env,stdio:['ignore','inherit','inherit']});
    await once(child,'spawn');
    await waitFor('startup',async()=>{
        try { return (await api('plan')).ok; }
        catch { return false; }
    },30000);
}
async function stop() {
    if (!child || !child.pid || child.exitCode!==null || child.signalCode) return;
    const exited=once(child,'exit');
    child.kill();
    await exited;
}

try {
    for (const item of ['maps','network.local.json','config/settings.json','report.json'])
        assert(!fs.existsSync(join(original,item)),'Unexpected local data: '+item);
    copyPackage(original,app);
    for (const file of ['config/app.properties','config/keys.json','app/ets2-dashboard-web.jar',
            'ets2-dashboard-web.exe','route-probe/node.exe','route-probe/probe.cjs'])
        assert(fs.statSync(join(app,file)).isFile(),file);
    console.log('PASS isolated distribution copy');
    if (!windows) {
        // Only the Windows runner executes the shipped PE binaries.
        const node=join(app,'route-probe/node.exe');
        fs.unlinkSync(node);
        fs.symlinkSync(process.execPath,node);
    }
    fs.mkdirSync(game);
    for (const file of ['base.scs','base_share.scs','def.scs']) fs.writeFileSync(join(game,file),defs);
    fs.writeFileSync(join(game,'base_map.scs'),fixture(907));
    fs.writeFileSync(join(app,'config/settings.json'),JSON.stringify({routeMapPath:game}));
    await start();
    const progress=await api('map');
    assert.equal(progress.status,202);
    assert.deepEqual(Object.keys(await progress.json()).sort(),['processed','stage','total']);
    await waitFor('first map',async()=> (await plan()).mapState==='ready');
    const first=await api('map');
    assert.equal(first.status,200);
    const data=await first.json();
    assert.equal(data.format,3);
    assert.equal(data.edges.length,1);
    assert.equal(report().routing.status,'SAMPLE_FOUND');
    const timestamp=fs.statSync(cache).mtimeMs;
    console.log('PASS clean install and automatic generation');
    await stop();

    await start();
    await waitFor('cache reuse',async()=> (await plan()).mapState==='ready',12000);
    assert.equal(fs.statSync(cache).mtimeMs,timestamp);
    const initial=await plan();
    const save=async (revision,stops)=>{
        const response=await api('plan',{revision,stops,mapVersion:initial.mapVersion});
        assert.equal(response.status,200);
        return response.json();
    };
    const trip=await save(initial.revision,[data.sample.at(-1)[1]]);
    const dlc=join(game,'dlc_balt.scs');
    fs.writeFileSync(dlc,defs);
    await waitFor('deferred update',async()=> (await plan()).mapState==='waiting');
    assert.equal((await plan()).mapVersion,initial.mapVersion);
    assert.equal(fs.statSync(cache).mtimeMs,timestamp);
    assert.deepEqual(report().dlc.loaded,['dlc_balt.scs']);
    await save(trip.revision,[]);
    await waitFor('trip completion',async()=> (await plan()).mapVersion!==initial.mapVersion);
    console.log('PASS cache reuse, DLC detection and deferred switch');

    const before=await plan(), saved=fs.statSync(cache).mtimeMs;
    fs.writeFileSync(dlc,Buffer.alloc(10));
    await waitFor('broken DLC',async()=> (await plan()).mapState==='partial');
    assert.deepEqual((await plan()).failedDlc,['dlc_balt.scs']);
    assert.equal(fs.statSync(cache).mtimeMs,saved);
    assert.equal((await api('map')).status,200);
    fs.unlinkSync(dlc);
    await waitFor('DLC removal',async()=>{
        const current=await plan();
        return current.mapState==='ready' && current.mapVersion!==before.mapVersion;
    });
    assert.deepEqual(report().dlc.loaded,[]);
    console.log('PASS retained map on error and recovered after DLC removal');
    await stop();

    fs.renameSync(maps,join(temp,'previous'));
    const old=JSON.stringify({...data,legacy:true});
    fs.writeFileSync(legacy,old);
    await start();
    await waitFor('legacy fallback',async()=> (await api('map')).status===200,12000);
    assert.equal((await (await api('map')).json()).legacy,true);
    await waitFor('legacy migration',async()=> (await plan()).mapState==='ready');
    assert.equal((await (await api('map')).json()).legacy,undefined);
    assert.equal(fs.readFileSync(legacy,'utf8'),old);
    console.log('PASS legacy fallback and migration without modifying the original');
} catch (error) {
    const log=join(app,'ets2-dashboard-web.log');
    if (fs.existsSync(log)) console.error(fs.readFileSync(log,'utf8').slice(-3000));
    else console.error('Launcher exited before creating the application log');
    throw error;
} finally {
    await stop();
    fs.rmSync(temp,{recursive:true,force:true,maxRetries:5,retryDelay:300});
}
