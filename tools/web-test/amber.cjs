const assert = require('node:assert/strict');

module.exports = async function checkAmber(page, origin, telemetry, actions, lang) {
    const sample = structuredClone(telemetry);
    sample.game.gameName = 'ETS2';
    sample.navigation.estimatedDistance = 500000;
    sample.job.deadlineTime = '0001-01-10T03:34:00Z';
    sample.truck.wipersOn = true;
    const endpoint = '**/api/ets2/telemetry*';
    const respond = route => route.fulfill({ json:sample });
    await page.route(endpoint,respond);
    const start = page.viewportSize();
    const url = origin + '/dashboard-host.html?skin=premium-digital';
    const layout = () => page.evaluate(() => JSON.parse(localStorage.getItem('ets2.premium.layout.v2')));
    const tile = id => page.locator('#grid [data-id=' + id + ']');
    const tab = i => page.locator('#pages button').nth(i).click();
    const wait = (selector,part) => page.waitForFunction(([s,t]) =>
        document.querySelector(s)?.textContent.includes(t),[selector,part]);
    const route = '[data-id=route]';
    const ready = () => wait('[data-id=speed] strong','54');
    await page.goto(url);
    await ready();
    assert.equal(await layout(),null);
    assert.equal(await tile('rpm').getAttribute('data-view'),'dial');
    await page.click('#edit');
    await tile('speed').click();
    await page.getByRole('button',{name:lang==='ru'?'Шкала':'Dial',exact:true}).click();
    assert.equal(await tile('speed').getAttribute('data-view'),'dial');
    await page.click('#inspector button:has-text("↶")');
    assert.equal(await tile('speed').getAttribute('data-view'),'default');
    await page.click('#inspector button:has-text("↷")');
    assert.equal(await tile('speed').getAttribute('data-view'),'dial');
    await page.click('#cancel');
    assert.equal(await page.isVisible('#alert-bar'),false);
    for (const [width,height] of [[320,568],[390,844],[844,390],[1920,1080],[960,540]]) {
        await page.setViewportSize({width,height});
        await page.waitForFunction(() => document.querySelector('[data-id=route]')?.dataset.size === 'M');
        await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))));
        const overflow = await page.evaluate(() => {
            const grid = document.querySelector('#grid');
            return document.documentElement.scrollWidth > innerWidth || grid.scrollWidth > grid.clientWidth ||
                grid.getBoundingClientRect().top < 44;
        });
        assert.equal(overflow,false,lang + ' ' + width);
        assert.equal(await page.locator('#grid .command:visible').count(),8);
        const strip = await tile('route').boundingBox();
        assert.ok((await tile('startstop').boundingBox()).y >= strip.y+strip.height);
        if (process.env.AMBER_SHOTS) await page.screenshot({path:process.env.AMBER_SHOTS+'/'+lang+width+'.png'});
    }
    await page.setViewportSize({width:580,height:390});
    await page.waitForSelector('#screen');
    const seen=[];
    const total=Number((await page.textContent('#screen')).split('/')[1].split(' ')[0]);
    for (let n=0;n<total;n++) {
        seen.push(...await page.locator('#grid .widget:visible').evaluateAll(nodes=>nodes.map(el=>el.dataset.id)));
        await page.click('#screen');
    }
    assert.equal(new Set(seen).size,15);
    assert.equal(seen.length,15);
    await page.setViewportSize({width:960,height:540});
    await page.waitForSelector('#screen',{state:'hidden'});
    assert.equal(await layout(),null);
    const legacy = await page.evaluate(()=>Amber.legacy());
    await page.evaluate(value=>localStorage.setItem('ets2.premium.layout.v2',JSON.stringify(value)),legacy);
    await page.reload();
    await ready();
    await wait(route,'00:10 (+1)');
    await wait(route,'≈ 0%');
    sample.navigation.estimatedDistance = 300000;
    await wait(route,'≈ 40%');
    await page.reload();
    await wait(route,'≈ 40%');
    sample.game.connected = false;
    await wait('[data-id=speed] strong','—');
    sample.game.connected = true;
    await wait(route,'≈ 40%');
    sample.navigation.estimatedDistance = 0;
    await wait(route + ' strong','—');
    sample.navigation.estimatedDistance = 350000;
    await wait(route,'≈ 30%');
    sample.jobEvent = {jobCancelled:true};
    await page.waitForFunction(() => localStorage.getItem('ets2.amber.trip.v1') === 'null');
    sample.jobEvent.jobCancelled = false;
    await wait(route,'≈ 0%');
    sample.navigation.estimatedDistance = 175000;
    await wait(route,'≈ 50%');
    sample.job.deadlineTime = '0001-01-11T03:34:00Z';
    await wait(route,'≈ 0%');
    sample.job.destinationCity = '<b>Long destination name</b>';
    await wait(route,sample.job.destinationCity);
    assert.equal(await tile('route').locator('b').count(),0);
    sample.truck.speed = 90;
    await wait('[data-id=speed] strong','90');
    assert.equal(await page.isVisible('#alert-bar'),false);
    sample.truck.speed = 94;
    await wait('[data-id=speed] em','+4');
    await tab(1);
    await wait('#alert-bar','+4');
    assert.match(await page.innerText('#alert-bar'),/94.*90/s);
    sample.navigation.speedLimit = 0;
    sample.truck.waterTemperatureWarningOn = true;
    sample.truck.fuelWarningOn = true;
    sample.truck.batteryVoltageWarningOn = true;
    await wait('#alert-bar small','+2');
    assert.equal(await page.getAttribute('#alert-bar','data-id'),'coolant');
    await page.click('#alert-bar');
    assert.equal(await page.locator('#sheet p').count(),3);
    await page.keyboard.press('Escape');
    await page.click('#edit');
    await page.locator('#inspector button').nth(2).click();
    await page.locator('#sheet input').nth(5).uncheck();
    await page.keyboard.press('Escape');
    await wait('#alert-bar small','+1');
    sample.truck.waterTemperatureWarningOn = false;
    await page.waitForSelector('#alert-bar[data-id=battery]');
    sample.truck.batteryVoltageWarningOn = false;
    await page.waitForSelector('#alert-bar',{state:'hidden'});
    await page.click('#cancel');
    await page.waitForSelector('#alert-bar[data-id=fuel]');
    sample.truck.fuelWarningOn = false;
    sample.truck.speed = telemetry.truck.speed;
    const before = actions.length;
    await tab(2);
    await page.click('#edit');
    await tile('startstop').locator('.handle').dragTo(tile('engine'),{steps:8});
    assert.equal(await page.locator('#grid > :first-child').getAttribute('data-id'),'engine');
    await tile('engine').click();
    if (process.env.AMBER_SHOTS) await page.screenshot({path:process.env.AMBER_SHOTS+'/'+lang+'edit.png'});
    await page.click('#cancel');
    assert.equal(await page.locator('#grid > :first-child').getAttribute('data-id'),'startstop');
    const box = await tile('engine').boundingBox();
    await page.mouse.move(box.x+20,box.y+30);
    await page.mouse.down();
    await page.mouse.move(box.x+65,box.y+30,{steps:5});
    await page.mouse.up();
    await tile('engine').dispatchEvent('pointercancel');
    await tile('engine').dispatchEvent('click',{detail:1});
    await page.waitForTimeout(100);
    assert.equal(actions.length,before);
    const keys = ['startstop','engine','hazard','parkbrake','wiperdown','wiperup','trailer','ok'];
    for (const key of keys) {
        await Promise.all([
            page.waitForResponse(r => new URL(r.url()).pathname === '/api/keys/'+key),
            tile(key).click()
        ]);
    }
    assert.deepEqual(actions.slice(before),keys);
    for (const code of [403,409,0]) {
        await page.route('**/api/keys/ok*', r => code ? r.fulfill({status:code,json:{}}) : r.abort(),{times:1});
        await tile('ok').click();
        await page.waitForSelector('#k-status.'+(code===409 ? 'warn' : 'err'));
    }
    await tab(0);
    const portrait = {width:390,height:844}, landscape = {width:844,height:390};
    for (const finish of ['cancel','save']) {
        await page.setViewportSize(portrait);
        await page.waitForSelector('[data-id=rpm][data-size=M]');
        await page.click('#edit');
        await tile('scale').click();
        for (const size of ['S','M','L','XL','M']) {
            await page.locator('#inspector').getByRole('button',{name:size,exact:true}).click();
            assert.equal(await tile('scale').getAttribute('data-size'),size);
        }
        await page.setViewportSize(landscape);
        await page.waitForSelector('[data-id=scale][data-size=XL]');
        await page.setViewportSize({width:1440,height:900});
        await tile("rpm").waitFor();
        await tile('rpm').click();
        await page.locator('#inspector div:last-child button').nth(2).click();
        await page.locator('#sheet section button').first().click();
        assert.equal(await tile('rpm').count(),0);
        await page.click('#'+finish);
        await page.reload();
        await ready();
        assert.equal(await tile('rpm').count(),finish === 'save' ? 0 : 1);
    }
    const saved = await layout();
    assert.equal(saved.pages[0].tall.find(([id]) => id === 'scale')[1],'M');
    assert.equal(saved.pages[0].wide.find(([id]) => id === 'scale')[1],'XL');
    for (const key of ['wide','tall']) assert.ok(saved.pages[1][key].some(([id]) => id === 'rpm'));
    await page.click('#edit');
    await page.locator('#pages button').last().click();
    await page.fill('#sheet input','Test');
    await page.keyboard.press('Enter');
    await page.locator('#inspector button').first().click();
    await page.locator('#sheet section button').first().click();
    assert.equal(await tile('speed').count(),1);
    await page.reload();
    await ready();
    assert.deepEqual(await layout(),saved);
    sample.game.gameName = 'ATS';
    sample.truck.fuelCapacity = 0;
    sample.navigation.speedLimit = 90;
    await wait('[data-id=limit] strong','56');
    await wait('[data-id=coolant] strong','128 °F');
    await wait('[data-id=fuel] strong','—');
    const controls = page.locator('#control-tab');
    const actionsBeforeToggle = actions.length;
    const commands = {name:'Commands',wide:[['engine','L']],tall:[['engine','S']]};
    const mixed = {name:'Mixed',wide:[['engine','L'],['speed','XL']],tall:[['speed','M'],['engine','S']]};
    for (const pages of [[commands,mixed],[commands]]) {
        const config = {muted:[], pages};
        await page.evaluate(value => localStorage.setItem('ets2.premium.layout.v2', JSON.stringify(value)), config);
        await page.reload();
        await tile('engine').waitFor();
        await controls.click();
        await page.setViewportSize({width:320,height:568});
        await page.reload();
        await controls.waitFor();
        assert.equal(await tile('engine').count(),0);
        assert.equal(await tile('speed').count(),pages.length-1);
        assert.equal(await page.locator('#pages button').count(),pages.length-1);
        assert.ok(await page.evaluate(() => document.querySelector('#control-tab').getBoundingClientRect().right
            <= document.querySelector('#amber time').getBoundingClientRect().left));
        await page.click('#edit');
        await tile('engine').waitFor();
        await page.click('#cancel');
        await page.goto(origin+'/dashboard-host.html?skin=man-tgx');
        await page.waitForSelector('.cl-ready');
        assert.equal(await page.isVisible('#cl-controls'),false);
        await page.selectOption('#panel','premium-digital');
        await page.waitForSelector('#amber');
        assert.equal(await page.isVisible('#amber .command'),false);
        await controls.click();
        await page.goto(url);
        await tile('engine').waitFor();
        assert.equal(await page.locator('#pages button').count(),pages.length);
        assert.deepEqual(await layout(),config);
    }
    assert.equal(actions.length,actionsBeforeToggle);
    await page.setViewportSize(start);
    await page.evaluate(() => localStorage.setItem('ets2.premium.layout.v2','{broken'));
    await page.reload();
    await page.waitForSelector('[data-id=rpm]');
    await page.goto(url+'&private');
    await page.evaluate(() => Object.defineProperty(window,'localStorage',{get(){throw new Error('disabled');}}));
    await page.click('#edit');
    await page.click('#save');
    await page.waitForSelector('#notice:not(:empty)');
    await page.goto(origin);
    await page.locator('#modern .card').filter({hasText:'Premium Digital'}).click();
    await page.waitForSelector('#amber');
    await page.click('#toolbar a');
    await page.click('#resume');
    await page.waitForSelector('#amber');
    if (await page.evaluate(() => document.fullscreenEnabled)) {
        await page.click('#fullscreen');
        await page.waitForFunction(() => document.fullscreenElement !== null);
        await page.click('#fullscreen');
        await page.waitForFunction(() => document.fullscreenElement === null);
    }
    await page.setViewportSize(start);
    await page.unroute(endpoint,respond);
};
