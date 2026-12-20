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
    await file.setInputFiles({name:'network.local.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify(data))});
    await page.waitForSelector('#advisor footer');
    assert.match(await page.textContent('#advisor footer strong'),/Hamburg/);
    if (process.env.PREVIEWS==='route-advisor') {
        const size=page.viewportSize();
        await page.setViewportSize({width:960,height:540});
        await page.click('#fit');
        await page.locator('#advisor').screenshot({path:'html/skins/route-advisor/dashboard'+(lang==='en'?'.en':'')+'.jpg',quality:90});
        await page.setViewportSize(size);
    }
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
}
module.exports={fixture,test};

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
        await page.route('**/api/route/map', r=>r.fulfill({json:network}));
        await page.route('**/api/ets2/telemetry*', r=>r.fulfill({json:telemetry}));
        await page.goto(origin+'/dashboard-host.html?skin=route-advisor');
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
    await first.click('#clear');
    await first.waitForSelector('#advisor footer',{state:'hidden'});
    assert.deepEqual(errors,[]);
};
