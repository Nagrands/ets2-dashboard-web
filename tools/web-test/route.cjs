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
    await page.click('#find');
    await page.fill('#advisor dialog input','lub');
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
        await page.addInitScript(()=>{window.WebSocket=undefined;});
        await page.route('**/api/route/map', r=>r.fulfill({json:network}));
        await page.route('**/api/ets2/telemetry*', r=>r.fulfill({json:telemetry}));
        await page.goto(origin+'/dashboard-host.html?skin=route-advisor');
        await page.waitForSelector('#pace');
    }
    const [first,second]=pages;
    await first.click('#find');
    await first.fill('dialog input','Hamburg');
    await first.click('dialog section button');
    await first.click('dialog section button:first-child');
    for (const page of pages) {
        await page.waitForSelector('#advisor footer');
        assert.match(await page.textContent('#advisor footer strong'),/Hamburg/);
        assert.match(await page.textContent('#advisor footer span'),/Участков/);
    }
    await second.click('#clear');
    await first.waitForSelector('#advisor footer',{state:'hidden'});
    assert.deepEqual(errors,[]);
};
