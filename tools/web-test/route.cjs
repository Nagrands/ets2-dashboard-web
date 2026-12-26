const assert = require('node:assert/strict');

function fixture() {
    const nodes=[],edges=[],sample=[];
    const id=(x,y)=>(1000+x+100*y).toString(16);
    for(let y=0;y<20;y++) for(let x=0;x<26;x++) {
        const a=id(x,y);
        nodes.push([a,[x*140+Math.round(75*Math.sin(y*.5+x*.4)),y*115+Math.round(65*Math.cos(x*.4)),y*3]]);
        for (const [i,j] of [[x+1,y],[x,y+1]]) {
            if (i>=26 || j>=20 || (i===x && x%3 && y%4===0)) continue;
            const source=edges.length,b=id(i,j);
            edges.push({a,b,seconds:10,metres:130,source},{a:b,b:a,seconds:10,metres:130,source});
        }
    }
    const depots=[[6,14,'berlin'],[15,5,'hamburg'],[18,11,'lubeck']].map(([x,y,city])=>({city,company:'cargo',ids:[id(x,y)]}));
    sample.push([id(6,14),id(15,5)]);
    return {nodes,edges,sample,depots,format:3};
}

async function test(page,lang) {
    await page.locator('#welcome button').waitFor();
    const file=page.locator('#open-map input');
    const data=fixture();
    const result=await page.evaluate(async lang=>{
        const {itinerary,instructions,cue}=await import('/skins/route-advisor/guidance.js');
        const {roadLookup}=await import('/skins/route-advisor/path.js');
        const tr=(ru,en)=>lang==='en'?en:ru;
        const nodes=new Map([[0,[0,100,0]],[1,[0,50,0]],[2,[50,0,0]],[3,[100,0,0]]]);
        const path=[0,1,2].map(a=>({a,b:a+1,source:a,metres:70,seconds:6}));
        Object.assign(path[1],{ring:1,shape:[[15,15,0]]});
        const match=roadLookup(path,nodes)([15,15,0,0,0]);
        const progress=itinerary(path,{nodes,adj:new Map(path.map(e=>[e.a,[e]])),depots:[]},[3]);
        return [cue(progress().turn,instructions(tr),tr)[1],progress(1,match.fraction).metres];
    },lang);
    assert.deepEqual(result,[lang==='en'?'At the roundabout, take the first exit':'На кольце сверните на первый съезд',35]);
    data.names={cities:{hamburg:{ru:'Гамбург',en:'Hamburg'}},companies:{cargo:{ru:'Груз',en:'Cargo'}}};
    const destination=lang==='en'?'Hamburg · Cargo':'Гамбург · Груз';
    await file.setInputFiles({name:'network.local.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify(data))});
    await page.waitForSelector('#advisor footer');
    assert.equal(await page.textContent('#advisor footer strong'),destination);
    await page.click('#sound');
    await page.waitForSelector('#speech');
    assert.equal(await page.textContent('#testVoice'),lang==='en'?'Test voice':'Проверить голос');
    await page.click('#speech header button');
    await page.click('#find');
    await page.fill('#advisor dialog input[type=search]','lub');
    await page.click('#advisor dialog section button');
    await page.click('#advisor dialog section button:first-child');
    assert.match(await page.textContent('#advisor footer strong'),/Lubeck/);
    await page.click('#tilt');
    assert.equal(await page.textContent('#tilt'),'2D');
    await page.click('#clear');
    assert.equal(await page.locator('#advisor footer').isVisible(),false);
    if (!process.env.PREVIEWS) {
        const map='**/api/route/map', plan='**/api/route/plan';
        let mapVersion='first', downloads=0, checks=0;
        const serveMap=r=>{
            checks++;
            if (checks===1) return r.fulfill({status:202,json:{stage:'assets',processed:0,total:0}});
            if (checks===2) return r.fulfill({status:202,json:{stage:'sectors',processed:200,total:400}});
            downloads++;
            return r.fulfill({headers:{'X-Map-Version':mapVersion},json:data});
        };
        const servePlan=r=>r.fulfill({json:{revision:0,mapVersion,
            stops:mapVersion==='first'?[]:[data.depots[1].ids[0]],
            failedDlc:mapVersion==='first'?['dlc_east.scs']:[]}});
        const commands=['turnleft','hazard','turnright'], sent=[];
        const controls=r=>{
            const {op,id}=r.request().postDataJSON();
            if (op==='down') sent.push(id);
            return r.fulfill({json:{revision:1,active:{},actions:commands.map(name=>({name,mode:'PRESS'}))}});
        };
        await page.route('**/api/controls',controls);
        await page.route(map,serveMap);
        await page.route(plan,servePlan);
        await page.reload();
        await page.waitForSelector('#welcome progress:indeterminate');
        assert.match(await page.textContent('#welcome p'),lang==='en'?/lanes and junctions/:/полосы и развязки/);
        await page.waitForSelector('#welcome progress[value="50"]');
        assert.match(await page.textContent('#welcome p'),/50% · 200 \/ 400/);
        assert.ok(await page.locator('#welcome').evaluate(el=>el.scrollWidth<=el.clientWidth));
        await page.waitForSelector('#advisor output:visible');
        const warning=await page.textContent('#advisor output');
        assert.match(warning,/dlc_east[.]scs/);
        assert.match(warning,lang==='en'?/retry automatically/:/Повторим автоматически/);
        mapVersion='second';
        await page.waitForSelector('#advisor footer');
        assert.equal(await page.textContent('#advisor footer strong'),destination);
        assert.equal(downloads,2);
        await page.click('#signal-menu');
        for (const id of commands) await page.click('[data-signal='+id+']');
        await page.waitForTimeout(150);
        assert.deepEqual(sent,commands);
        await page.keyboard.press('Escape');
        assert.equal(await page.locator('#lamps svg:visible').count(),0);
        const sample=structuredClone(require('../../Ets2TestTelemetry.json'));
        sample.job={destinationCityId:'hamburg',destinationCompanyId:'cargo',
            destinationCity:'Hamburg (game)',destinationCompany:'Cargo (game)'};
        const feed=r=>r.fulfill({json:sample});
        await page.route('**/api/ets2/telemetry*',feed);
        sample.truck.blinkerLeftActive=true;
        await page.waitForSelector('#lamps svg:first-child');
        sample.truck.blinkerLeftOn=true;
        await page.waitForSelector('#lamps svg:first-child.lit');
        sample.truck.blinkerLeftOn=false;
        await page.waitForSelector('#lamps svg:first-child:not(.lit)');
        sample.truck.blinkerLeftActive=false;
        sample.truck.blinkerRightActive=true;
        await page.waitForSelector('#lamps svg:last-child');
        assert.equal(await page.locator('#lamps svg:visible').count(),1);
        sample.truck.blinkerLeftActive=true;
        await page.waitForSelector('#lamps svg:nth-child(2)');
        const size=page.viewportSize();
        for (const [width,height] of [[320,568],[390,844],[568,320],[960,540],[800,601],[1280,720]]) {
            await page.setViewportSize({width,height});
            assert.ok(await page.evaluate(()=>{
                const rects=Array.from(document.querySelectorAll('#advisor>header>*,#advisor aside,#turn,#pace,#advisor footer'),
                    el=>el.getBoundingClientRect()).filter(r=>r.width);
                return rects.every((a,i)=>a.left>=0 && a.right<=innerWidth && a.bottom<=innerHeight &&
                    rects.slice(i+1).every(b=>a.right<=b.left || a.left>=b.right || a.top>=b.bottom || a.bottom<=b.top));
            }),width+'x'+height);
        }
        await page.setViewportSize(size);
        sample.truck.blinkerLeftActive=sample.truck.blinkerRightActive=false;
        sample.truck.blinkerLeftOn=sample.truck.blinkerRightOn=true;
        await page.waitForTimeout(300);
        sample.truck.blinkerLeftOn=sample.truck.blinkerRightOn=false;
        await page.waitForTimeout(400);
        assert.equal(await page.locator('#lamps svg:visible').count(),3);
        await page.waitForSelector('#lamps svg:visible',{state:'hidden'});
        sample.truck.blinkerLeftActive=true;
        await page.waitForSelector('#lamps svg:first-child');
        sample.game.connected=false;
        await page.waitForSelector('#lamps svg:visible',{state:'hidden'});
        await page.unroute('**/api/ets2/telemetry*',feed);
        await page.unroute('**/api/controls',controls);
        await page.unroute(map,serveMap);
        await page.unroute(plan,servePlan);
    }
    if (process.env.PREVIEWS==='route-advisor' && process.env.ROUTE_NETWORK)
        await preview(page,lang,process.env.ROUTE_NETWORK);
}
// Use a local RouteProbe 3 network. Never overwrite the previews with the test grid.
async function preview(page,lang,file) {
    const network=JSON.parse(require('node:fs').readFileSync(file,'utf8'));
    const nodes=new Map(network.nodes);
    const [a,b]=network.sample[Math.round(network.sample.length*.39)].map(id=>nodes.get(id));
    const [x,z,y]=a.map((v,k)=>(v+b[k])/2);
    const heading=Math.atan2(a[0]-b[0],a[1]-b[1])/(Math.PI*2);
    const sample=structuredClone(require('../../Ets2TestTelemetry.json'));
    sample.truck.placement={x,y,z,heading};
    sample.job.destinationCityId='';
    const size=page.viewportSize();
    const routes=[
        ['**/api/route/map',r=>r.fulfill({path:file,contentType:'application/json'})],
        ['**/api/route/plan',r=>r.fulfill({json:{revision:1,stops:[network.sample.at(-1)[1]]}})],
        ['**/api/ets2/telemetry*',r=>r.fulfill({json:sample})]
    ];
    try {
        for (const args of routes) await page.route(...args);
        await page.setViewportSize({width:860,height:540});
        await page.reload();
        await page.waitForSelector('#turn',{timeout:15000});
        if (await page.textContent('#tilt')==='3D') await page.click('#tilt');
        await page.waitForSelector('#pace');
        await page.locator('#advisor').screenshot({path:'html/skins/route-advisor/dashboard'+(lang==='en'?'.en':'')+'.jpg',quality:94});
    } finally {
        for (const args of routes) await page.unroute(...args);
        await page.setViewportSize(size);
    }
}
module.exports={fixture,test,preview};

module.exports.syncTest = async (browser,origin) => {
    const pages = [await browser.newPage(), await browser.newPage({viewport:{width:390,height:844}})];
    const network = fixture();
    const [x,y,z] = new Map(network.nodes).get(network.sample[0][0]);
    const telemetry = structuredClone(require('../../Ets2TestTelemetry.json'));
    telemetry.truck.placement = {x,y:z,z:y,heading:0};
    const errors=[];
    for (const page of pages) {
        page.setDefaultTimeout(6000);
        page.on('pageerror', e=>errors.push(e.message));
        await page.addInitScript(()=>{
            window.WebSocket=undefined;
            window.spoken=[];
            window.SpeechSynthesisUtterance=class { constructor(text){this.text=text;} };
            Object.defineProperty(window,'speechSynthesis',{value:{
                getVoices:()=>[true,false].map(localService=>({name:'Test',voiceURI:String(localService),localService,lang:'ru-RU'})),
                speak:msg=>window.spoken.push(msg.text),cancel(){},addEventListener(){}
            }});
        });
        let polls=0;
        await page.route('**/api/route/map', r=>r.fulfill(++polls===1 ? {status:202,json:{stage:'sectors',processed:125,total:500}} : {json:network}));
        await page.route('**/api/ets2/telemetry*', r=>r.fulfill({json:telemetry}));
        await page.goto(origin+'/dashboard-host.html?skin=route-advisor');
        await page.waitForSelector('#welcome h2:has-text("Подготовка карты ETS2")');
        assert.equal(await page.locator('#welcome progress').getAttribute('value'),'25');
        assert.match(await page.textContent('#welcome p'),/125 \/ 500/);
        await page.waitForSelector('#welcome',{state:'hidden'});
        await page.waitForSelector('#pace');
    }
    const [first,second]=pages;
    await first.click('#find');
    await first.fill('dialog input[type=search]','Hamburg');
    await first.click('dialog section button');
    await first.click('dialog section button:first-child');
    for (const page of pages) {
        await page.waitForSelector('#advisor footer');
        assert.match(await page.textContent('#advisor footer strong'),/Hamburg/);
        assert.match(await page.textContent('#advisor footer span'),/км · Прибытие \d\d:\d\d/);
    }
    for (const [page,mode] of [[first,'backup'],[second,'active']]) {
        await page.waitForSelector('#turn');
        await page.click('#sound');
        assert.equal(await page.locator('#speaker option').count(),1);
        await page.selectOption('#frequency','3');
        await page.selectOption('#output',mode);
        await page.click('#speech header button');
        await page.waitForSelector('#sound.active');
        assert.deepEqual(await page.evaluate(()=>window.spoken),[]); // paused
    }
    await first.waitForSelector('#sound.active',{state:'detached'});
    telemetry.game.paused=false;
    await second.waitForFunction(()=>window.spoken.length===1);
    await second.waitForTimeout(600);
    assert.equal(await second.evaluate(()=>window.spoken.length),1);
    assert.deepEqual(await first.evaluate(()=>window.spoken),[]);
    await second.close();
    await first.waitForSelector('#sound.active',{timeout:9500});
    await first.waitForFunction(()=>window.spoken.length===1);
    const [tx,ty,tz]=new Map(network.nodes).get(network.depots[1].ids[0]);
    telemetry.truck.placement={x:tx,y:tz,z:ty,heading:0};
    await first.waitForSelector('#advisor footer',{state:'hidden'});
    telemetry.job.destinationCity='Hamburg Hafen';
    telemetry.job.destinationCompany='Cargo GmbH';
    telemetry.job.destinationCityId='hamburg';
    telemetry.job.destinationCompanyId='cargo';
    await first.waitForSelector('#advisor footer');
    await first.waitForTimeout(800);
    assert.equal(await first.textContent('#advisor footer strong'),'Hamburg Hafen · Cargo GmbH');
    assert.ok(await first.locator('#advisor footer').isVisible()); // still awaiting delivery
    telemetry.jobEvent={jobDelivered:true};
    await first.waitForSelector('#advisor footer',{state:'hidden'});
    // Two clients keep their existing map through a stop and a disconnect.
    let version='old', stops=[network.depots[2].ids[0],network.depots[1].ids[0]], revision=1;
    const peers=[first,await browser.newPage({viewport:{width:360,height:720}})];
    const requests=[[],[]];
    for (const [i,page] of peers.entries()) {
        await page.addInitScript(()=>{ window.WebSocket=undefined; });
        await page.route('**/api/ets2/telemetry*',r=>r.fulfill({json:{...telemetry,game:{...telemetry.game,connected:false}}}));
        await page.route('**/api/route/map',r=>{
            requests[i].push(version);
            return r.fulfill({headers:{'X-Map-Version':version},json:network});
        });
        await page.route('**/api/route/plan',r=>r.fulfill({json:{revision,stops,mapVersion:version,
            mapState:version==='old'?'waiting':'ready',delivery:version==='old'}}));
        await page.goto(origin+'/dashboard-host.html?skin=route-advisor');
        await page.waitForSelector('#advisor footer',{timeout:6000});
    }
    stops=stops.slice(1);
    revision++;
    await Promise.all(peers.map(page=>page.waitForFunction(()=>!document.querySelector('#advisor footer span').textContent.includes('Остановки'))));
    assert.deepEqual(requests,[['old'],['old']]);
    stops=[];
    revision++;
    version='new';
    await Promise.all(peers.map(page=>page.waitForSelector('#advisor footer',{state:'hidden',timeout:6000})));
    assert.deepEqual(requests,[['old','new'],['old','new']]);
    assert.deepEqual(errors,[]);
};
