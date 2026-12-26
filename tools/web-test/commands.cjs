const assert = require('node:assert/strict');

module.exports = async function commands(page,origin) {
    const action = (name,mode='PRESS')=>({name,title:name,mode,duration:5000,key:'A',icon:'●'});
    let actions=[action('wiperup','HOLD'),action('custom-test','TIMER'),...Array.from({length:9},(_,i)=>action('custom-'+i))];
    let revision=1, active={};
    const endpoint='**/api/controls';
    await page.route(endpoint,route=>{
        const body=route.request().postDataJSON();
        if (body.op==='up') active={};
        if (body.op==='down') active=active[body.id]?{}:{[body.id]:4000};
        return route.fulfill({json:{revision,active,actions:body.revision===revision?undefined:actions}});
    });
    for (const skin of ['default']) {
        await page.goto(origin+'/dashboard-host.html?skin='+skin);
        const timer=page.locator('[data-command="custom-test"]');
        const hold=page.locator('[data-command="wiperup"]');
        const release=page.waitForRequest(r=>r.url().endsWith('/api/controls') && r.postDataJSON().op==='up');
        await hold.click();
        await release;
        await timer.click();
        await page.waitForSelector('.command-time');
        await timer.click();
        await page.waitForSelector('.command-time',{state:'detached'});
        const rect=await timer.boundingBox();
        await page.mouse.move(rect.x+rect.width/2,rect.y+rect.height/2);
        await page.mouse.down();
        await page.mouse.move(rect.x+rect.width/2-65,rect.y+rect.height/2,{steps:5});
        await page.mouse.up();
        await page.waitForSelector('[data-command="custom-8"]');
        assert.deepEqual(active,{});
    }
    const openAmber=async pages=>{
        await page.evaluate(pages=>{localStorage.removeItem('ets2.premium.layout.v2');localStorage.setItem('ets2.amber.layout.v1',JSON.stringify({pages,muted:[]}));},pages);
        await page.goto(origin+'/dashboard-host.html?skin=premium-digital');
        await page.waitForFunction(()=>window.Amber?.commands['custom-test']);
        return page.evaluate(()=>JSON.parse(localStorage.getItem('ets2.premium.layout.v2')).pages.slice(1));
    };
    const custom={name:'Local',wide:[['speed','S']],tall:[['speed','L']]};
    assert.deepEqual(await openAmber([custom]),[custom]);
    const pages=await openAmber([custom,{name:'',preset:2,wide:[['wiperup','S']],tall:[['wiperup','M']]}]);
    assert.deepEqual(pages[0],custom);
    assert.deepEqual(pages[1].wide.slice(0,2),[['wiperup','S']]);
    await page.locator('#pages button').last().click();
    await page.click('#edit');
    await page.locator('#inspector button').first().click();
    await page.locator('#sheet section button').filter({hasText:'custom-test'}).click();
    await page.click('#save');
    await page.click('[data-command="custom-test"]');
    await page.waitForSelector('.command-time');
    await page.click('[data-command="custom-test"]');
    actions=[action("custom-8")];
    revision++;
    await page.waitForSelector('[data-id=custom-test].missing');
    assert.ok(await page.locator('[data-id=custom-test]').isDisabled());
    await page.click('#edit');
    await page.click('[data-id=custom-test]');
    await page.getByRole('button',{name:'Заменить'}).click();
    await page.locator('#sheet section button').first().click();
    await page.click('#save');
    await page.waitForSelector('[data-command=custom-8]');
    await page.unroute(endpoint);
};
