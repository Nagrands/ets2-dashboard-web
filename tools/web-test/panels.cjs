// Run from the repository root with Playwright and its Chromium installed.
const { chromium } = require('playwright');
const fs = require('node:fs');
const assert = require('node:assert/strict');
const path = require('node:path');
const skins = fs.readdirSync('html/skins')
    .map(name => 'html/skins/' + name + '/config.json')
    .filter(file => fs.existsSync(file) && !/skins\/(digital|gauges|controls)\//.test(file))
    .map(file => JSON.parse(fs.readFileSync(file)).config);

const amber = 'premium-digital';
const origin = 'http://127.0.0.1:25555';
const errors = [];
const actions = [];
const telemetry = JSON.parse(fs.readFileSync('Ets2TestTelemetry.json'));

telemetry.truck.electricOn = true;

async function client(browser, width, height, hasTouch = false) {
    const page = await browser.newPage({ hasTouch, viewport: { width, height } });
    page.setDefaultTimeout(5000);
    page.on('pageerror', error => errors.push(page.url() + ': ' + error.message));
    page.on('dialog', async dialog => { errors.push(dialog.message()); await dialog.dismiss(); });
    await page.addInitScript(() => { window.WebSocket = undefined; });
    await page.route('**/*', route => {
        const url = new URL(route.request().url());
        if (url.origin !== origin) return route.abort();
        const resource = url.pathname;
        if (resource === '/config.json') return route.fulfill({ json: { skins } });
        if (resource === '/api/route/map') return route.fulfill({status:404});
        if (resource === '/api/ets2/telemetry' && route.request().headers().referer?.includes('route-advisor'))
            return route.fulfill({json:{...telemetry,game:{...telemetry.game,connected:false}}});
        if (resource === '/api/ets2/telemetry') return route.fulfill({ json: telemetry });
        if (resource === '/api/controls') return route.fulfill({status:404});
        if (resource.startsWith('/api/keys/')) {
            if (!resource.endsWith('/ping')) actions.push(resource.split('/').pop());
            return route.fulfill({ json: { ok: true, jogoEmFoco: true } });
        }
        const file = path.resolve('html', '.' + (resource === '/' ? '/index.html' : resource));
        if (!file.startsWith(path.resolve('html') + path.sep) || !fs.existsSync(file)) {
            if (!(process.env.PREVIEWS && (resource.endsWith('.en.jpg') || resource === '/skins/premium-digital/dashboard.jpg' || resource === '/skins/route-advisor/dashboard.jpg'))) errors.push(resource);
            return route.fulfill({ status:404 });
        }
        return route.fulfill({ path: file });
    });
    await page.goto(origin);
    await page.waitForSelector('#modern .card');
    assert.equal(await page.locator('#modern .card').count(), 2);
    assert.equal(await page.locator('#classic .card').count(), skins.length - 2);
    assert.equal(await page.locator('#language').inputValue(), 'ru');
    return page;
}

async function checkTrip(page, lang) {
    const ru = lang === 'ru';
    const sample = structuredClone(telemetry);
    sample.game.gameName = 'ATS';
    sample.truck.fuelCapacity = 0;
    sample.navigation.speedLimit = 40;
    sample.truck.airPressureEmergencyOn = true;
    sample.truck.fuelWarningOn = true;
    sample.cargo = { cargo: '<b>Logs</b>' };
    const endpoint = '**/api/ets2/telemetry*';
    const respond = route => route.fulfill({ json: sample });
    await page.route(endpoint, respond);
    await page.goto(origin + '/dashboard-host.html?skin=controls');
    await page.waitForSelector('#amber [data-id=speed].over');
    assert.equal(await page.textContent('[data-id=limit] strong'), '25');
    assert.equal(await page.textContent('[data-id=fuel] strong'), '—');
    await page.click('#alert-bar');
    assert.match(await page.textContent('#sheet section'),ru ? /топлива/i : /fuel/i);
    await page.keyboard.press('Escape');
    sample.game.connected=false;
    await page.waitForFunction(()=>document.querySelector('[data-id=speed] strong').textContent==='—');
    await page.unroute(endpoint, respond);
}

async function check(page, lang) {
    if (lang === 'en') {
        await page.selectOption('#language', lang);
        await page.waitForSelector('html[lang=en] .card');
    }
    const search = page.locator('#search');
    const man = page.locator('#classic .collection').filter({hasText:'MAN'});
    assert.equal(await man.getAttribute('data-count'), '2');
    assert.equal(await page.locator('.credit').count(), skins.length);
    assert.equal(await page.locator('#brands button:visible').count(), 3);
    await page.locator('#brands button').first().click();
    assert.equal(await search.inputValue(), 'DAF');
    await search.clear();
    await man.click();
    assert.equal(await man.getAttribute('aria-expanded'), 'false');
    await page.reload();
    await page.click('#all-brands');
    await man.waitFor();
    assert.equal(await man.getAttribute('aria-expanded'), 'false');
    await page.click('[data-group=classic]');
    await search.fill('  MaN-TGX ');
    assert.equal(await page.locator('.card:visible').count(), 2);
    await search.clear();
    assert.equal(await man.getAttribute('aria-expanded'), 'false');
    await man.click();
    await search.fill('MAN');
    await page.click('[data-group=modern]');
    await page.waitForSelector('#empty');
    await page.click('#reset');
    assert.equal(await page.locator('#modern .card:visible').count(), 2);
    assert.equal(await page.textContent('#favorite-count'), '0');
    await search.fill('Premium');
    await page.locator('#modern .tile:visible').filter({has:page.getByText('Premium Digital',{exact:true})}).locator('.star').click();
    await page.reload();
    await page.click('[data-group=favorites]');
    assert.equal(await page.textContent('#favorite-count'), '1');
    assert.equal(await page.locator('.card:visible strong').innerText(), 'Premium Digital');
    await page.click('.tile:visible .star');
    await page.waitForSelector('#empty');
    await page.click('#reset');
    const original = page.viewportSize();
    await page.setViewportSize({width:original.height, height:original.width});
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    await page.setViewportSize(original);
    for (const { name } of skins) {
        console.log(lang, name);
        await page.goto(origin + '/dashboard-host.html?skin=' + name);
        if (name==='route-advisor') {
            await require('./route.cjs').test(page,lang);
            assert.deepEqual(errors,[]);
            continue;
        }

        await page.waitForSelector(name === amber ? '#amber [data-id=speed]' : '.cl-ready #cl-root svg');
        await page.waitForFunction(() => document.querySelector('#k-status.ok'));
        await page.waitForFunction(() => document.querySelector('#amber [data-id=speed] strong, #velocity, #c-speed, #c-speedVal, #c-gearText, #c-gearNum')?.textContent.match(/[1-9]/));
        assert.equal(await page.locator('#panel').inputValue(), name);
        if (name === 'default-mph' || name === 'man-tgx-mph') {
            assert.equal(await page.textContent('#c-speedVal'), String(Math.round(telemetry.truck.speed * .621371)));
        }
        if (name === 'default') {
            await page.evaluate(odo => {
                localStorage.removeItem('cl.tripStart');
                localStorage.setItem('fh6.tripStart', String(odo - 10));
            }, telemetry.truck.odometer);
            await page.waitForFunction(() => document.querySelector('#c-tripVal').textContent === '10.0');
            await page.locator('.cl-trip-reset').dispatchEvent('click');
            await page.waitForFunction(() => document.querySelector('#c-tripVal').textContent === '0.0');
            assert.equal(await page.evaluate(() => Number(localStorage.getItem('cl.tripStart'))), telemetry.truck.odometer);
        }
        const body = await page.locator('body').innerText();
        assert.match(body, lang === 'ru' ? /Кнопки готовы/ : /Controls ready/);
        assert.doesNotMatch(body, /Câmbio|LIMPADOR|Botões|FREIO|Autonomia|COMBUSTÍVEL|CARRETA/);
        if (name === amber && await page.evaluate(() => document.fullscreenEnabled)) {
            await page.click('#fullscreen');
            await page.waitForFunction(() => document.fullscreenElement !== null);
            await page.click('#fullscreen');
            await page.waitForFunction(() => document.fullscreenElement === null);
        }
        if (name === amber) {
            assert.equal(await page.textContent('#amber [data-id=speed] strong'),'54');
            assert.equal(await page.textContent('#amber [data-id=limit] strong'),'90');
        }
        const tab = page.locator('#control-tab');
        const count = actions.length;
        if (name === amber) await page.locator('#pages button').last().click();
        await tab.click();
        assert.equal(await tab.getAttribute('aria-expanded'), 'false');
        if (name === amber) {
            assert.equal(await page.locator('#pages button').count(), 1);
            assert.equal(await page.locator('#grid button').count(), 0);
            await page.click('#edit');
            assert.equal(await page.locator('#pages button').count(), 2);
            await page.click('#cancel');
        } else {
            assert.equal(await page.locator('#cl-controls').isVisible(), false);
            assert.equal(await page.evaluate(() => Cluster.layoutInfo.mode), 'solo');
        }
        await tab.click();
        assert.equal(await tab.getAttribute('aria-expanded'), 'true');
        if (name === amber) assert.equal(await page.locator('#pages button').count(), 1);
        else assert.ok(await page.locator('#cl-controls').isVisible());
        assert.equal(actions.length, count);
        if (process.env.PREVIEWS && process.env.PREVIEWS !== 'route-advisor' && (process.env.PREVIEWS !== amber || name === amber)) {
            await page.setViewportSize({width:960,height:540});
            await page.evaluate(() => document.fonts.ready);
            await page.waitForTimeout(650);
            await page.locator('.dashboard').screenshot({path:'html/skins/'+name+'/dashboard'+(lang==='en'?'.en':'')+'.jpg',quality:90});
        }
        assert.deepEqual(errors, []);
    }
}
(async () => {
    const browser = await chromium.launch();
    try {
        const desktop = await client(browser,1440,900);
        const field = desktop.locator('#search');
        assert.equal((await field.boundingBox()).width,44);
        await field.hover();
        assert.ok((await field.boundingBox()).width > 200);
        await field.fill('Volvo');
        await desktop.mouse.move(0,0);
        await field.blur();
        assert.equal(await desktop.locator('.card:visible').count(),2);
        await field.clear();
        await desktop.locator('[data-group=favorites]').focus();
        await desktop.keyboard.press('Tab');
        assert.ok(await field.evaluate(input => input === document.activeElement && input.clientWidth > 200));
        await desktop.evaluate(()=>{
            localStorage.setItem('ets2.favorites',JSON.stringify(['gauges','digital','controls']));
            localStorage.setItem('ets2.panel','digital');
        });
        await desktop.reload();
        await desktop.click('[data-group=favorites]');
        assert.equal(await desktop.locator('.card:visible').count(),1);
        await desktop.click('#resume');
        await desktop.waitForSelector('#amber');
        await desktop.close();
        const touch = await client(browser,375,812,true);
        await touch.tap('#search');
        assert.ok(await touch.locator('#search').evaluate(input => input === document.activeElement && input.clientWidth > 200));
        await touch.fill('#search','MAN');
        await touch.tap('[data-group=modern]');
        await touch.waitForSelector('#empty');
        await touch.goto(origin+'/dashboard-host.html?skin=gauges');
        await touch.tap('#edit');
        // Exercise tap-only editing independently of low-level CDP drag injection.
        await touch.tap('[data-id=speed][data-size=L]');
        await touch.locator('#inspector').getByRole('button',{name:'W',exact:true}).tap();
        await touch.waitForSelector('[data-id=speed][data-size=W]');
        await touch.tap('#cancel');
        await touch.waitForSelector('#amber:not(.editing) [data-id=speed][data-size=L]');
        await touch.close();
        const swipe = await client(browser,375,812,true);
        await swipe.goto(origin+'/dashboard-host.html?skin=gauges');
        await swipe.tap('#edit');
        const cdp=await swipe.context().newCDPSession(swipe);
        async function drag(selector,dx,dy) {
            await swipe.locator(selector).waitFor();
            const box=await swipe.locator(selector).boundingBox();
            const point={x:box.x+box.width/2,y:box.y+box.height/2};
            await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[point]});
            await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:point.x+dx,y:point.y+dy}]});
            await cdp.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});
        }
        await drag('[data-id=speed] .edge',-30,-20);
        await swipe.waitForSelector('[data-id=speed][data-size=W]');
        await cdp.detach();
        await swipe.click('#cancel');
        await swipe.waitForSelector('#amber:not(.editing) #edit');
        await swipe.waitForSelector('[data-id=speed][data-size=L]');
        await swipe.close();
        const phone = await client(browser,390,844);
        const tablet = await client(browser,960,540);
        await phone.addInitScript(() => {
            if (location.search === '?private') {
                Object.defineProperty(window, 'localStorage', { get() { throw new Error('Storage disabled'); } });
            }
        });
        await phone.route('**/api/ets2/telemetry', route => route.abort(), {times:1});
        await phone.goto(origin + '/?private');
        await phone.getByText('Связь с сервером потеряна').waitFor();
        await phone.click('#modern .star >> nth=0');
        await phone.click('[data-group=favorites]');
        assert.equal(await phone.locator('.card:visible').count(), 1);
        await phone.waitForSelector('#status.live', {timeout:8000});
        await phone.goto(origin);
        await phone.waitForSelector('#modern .card');
        await check(phone, 'ru');
        await check(tablet, 'en');
        await phone.route('**/config.json*', route => route.fulfill({ json: { skins: [...skins,
            {name:'my-truck', title:'My truck', width:-1, height:-1}] } }));
        await phone.route('**/skins/my-truck/*', route => route.fulfill({
            path: path.join('html/skins/template', path.basename(new URL(route.request().url()).pathname))
        }));
        await phone.route('**/skins/my-truck/dashboard.html*', route => route.fulfill({
            contentType: 'text/html',
            body: fs.readFileSync('html/skins/template/dashboard.html', 'utf8') + '<span class="truck-speed"></span>'
        }));
        await phone.goto(origin);
        await phone.click('[data-group=custom]');
        assert.equal(await phone.locator('.card:visible strong').innerText(), 'My truck');
        assert.equal(await phone.textContent('#custom .collection'), 'Без марки');
        await phone.click('#custom .card');
        await phone.waitForSelector('.cl-ready #cl-root svg');
        await phone.waitForFunction(() => document.querySelector('.truck-speed')?.textContent === '54');
        await phone.unroute('**/config.json*');
        await checkTrip(phone, 'ru');
        await checkTrip(tablet, 'en');
        assert.deepEqual(actions, []);
        for (const [page,lang] of [[phone,'ru'],[tablet,'en']]) {
            await require('./amber.cjs')(page,origin,telemetry,actions,lang);
        }
        for (const [page, name, lang] of [[phone,'controls','ru'], [tablet,'gauges','en']]) {
            await page.goto(origin + '/dashboard-host.html?skin=digital');
            await page.waitForSelector('#amber');
            await page.goto(origin + '/dashboard-host.html?skin=' + name);
            await page.waitForSelector('#amber');
            await page.click('#toolbar a');
            await page.click('#resume');
            await page.waitForSelector('#amber');
            assert.equal(await page.locator('#language').inputValue(),lang);
        }
        await require("./commands.cjs")(phone,origin);
        assert.deepEqual(errors, []);
        console.log('Passed both languages and independent settings for', skins.length, 'panels');
    } finally { await browser.close(); }
})().catch(error => { console.error(errors,error); process.exitCode = 1; });
