// Run from the repository root with Playwright and its Chromium installed.
const { chromium } = require('playwright');
const fs = require('node:fs');
const assert = require('node:assert/strict');
const path = require('node:path');
const skins = fs.readdirSync('html/skins')
    .map(name => 'html/skins/' + name + '/config.json')
    .filter(file => fs.existsSync(file))
    .map(file => JSON.parse(fs.readFileSync(file)).config);
const modern = ['digital', 'gauges', 'controls'];
const origin = 'http://127.0.0.1:25555';
const errors = [];
const actions = [];
const telemetry = JSON.parse(fs.readFileSync('Ets2TestTelemetry.json'));

telemetry.truck.electricOn = true;

async function client(browser, width, height) {
    const page = await browser.newPage({ viewport: { width, height } });
    page.setDefaultTimeout(5000);
    page.on('pageerror', error => errors.push(page.url() + ': ' + error.message));
    page.on('dialog', async dialog => { errors.push(dialog.message()); await dialog.dismiss(); });
    await page.addInitScript(() => { window.WebSocket = undefined; });
    await page.route('**/*', route => {
        const url = new URL(route.request().url());
        if (url.origin !== origin) return route.abort();
        const resource = url.pathname;
        if (resource === '/config.json') return route.fulfill({ json: { skins } });
        if (resource === '/api/ets2/telemetry') return route.fulfill({ json: telemetry });
        if (resource.startsWith('/api/keys/')) {
            if (!resource.endsWith('/ping')) actions.push(resource.split('/').pop());
            return route.fulfill({ json: { ok: true, jogoEmFoco: true } });
        }
        const file = path.resolve('html', '.' + (resource === '/' ? '/index.html' : resource));
        if (!file.startsWith(path.resolve('html') + path.sep) || !fs.existsSync(file)) {
            if (!process.env.PREVIEWS || !resource.endsWith('.en.jpg')) errors.push(resource);
            return route.fulfill({ status:404 });
        }
        return route.fulfill({ path: file });
    });
    await page.goto(origin);
    await page.waitForSelector('#modern button');
    assert.equal(await page.locator('#modern button').count(), 3);
    assert.equal(await page.locator('#classic button').count(), skins.length - 3);
    assert.equal(await page.locator('#language').inputValue(), 'ru');
    return page;
}

async function check(page, lang) {
    if (lang === 'en') {
        await page.selectOption('#language', lang);
        await page.waitForSelector('html[lang=en] .card');
    }
    for (const { name } of skins) {
        console.log(lang, name);
        await page.goto(origin + '/dashboard-host.html?skin=' + name);
        const isModern = modern.includes(name);
        await page.waitForSelector(isModern ? '#deck #velocity' : '.cl-ready #cl-root svg');
        await page.waitForFunction(() => document.querySelector('#k-status.ok'));
        await page.waitForFunction(() => document.querySelector('#velocity, #c-speed, #c-speedVal, #c-gearText, #c-gearNum')?.textContent.match(/[1-9]/));
        assert.equal(await page.locator('#panel').inputValue(), name);
        const body = await page.locator('body').innerText();
        assert.match(body, lang === 'ru' ? /Кнопки готовы/ : /Controls ready/);
        assert.doesNotMatch(body, /Câmbio|LIMPADOR|Botões|FREIO|Autonomia|COMBUSTÍVEL|CARRETA/);
        if (isModern) {
            assert.equal(await page.textContent('#velocity'), '54');
            const bounds = await page.locator('#velocity').boundingBox();
            assert.ok(bounds.y > 44 && bounds.y + bounds.height < page.viewportSize().height);
            await Promise.all([
                page.waitForResponse(r => new URL(r.url()).pathname.endsWith('/api/keys/hazard')),
                page.click('#k-hazard')
            ]);
        }
        if (process.env.PREVIEWS) {
            await page.setViewportSize({width:960,height:540});
            await page.evaluate(() => document.fonts.ready);
            await page.waitForTimeout(650);
            await page.locator(isModern ? '#deck' : '.dashboard').screenshot({path:'html/skins/'+name+'/dashboard'+(lang==='en'?'.en':'')+'.jpg',quality:90});
        }
        assert.deepEqual(errors, []);
    }
}
(async () => {
    const browser = await chromium.launch();
    try {
        const phone = await client(browser,390,844);
        const tablet = await client(browser,960,540);
        await check(phone, 'ru');
        await check(tablet, 'en');
        assert.deepEqual(actions, Array(6).fill('hazard'));
        for (const [page, name, lang] of [[phone,'controls','ru'], [tablet,'gauges','en']]) {
            await page.selectOption('#panel', name);
            await page.waitForSelector('#deck.' + name);
            await page.click('#toolbar a');
            await page.click('#resume');
            await page.waitForSelector('#deck.' + name);
            assert.equal(await page.locator('#language').inputValue(),lang);
        }
        assert.deepEqual(errors, []);
        console.log('Passed both languages and independent settings for', skins.length, 'panels');
    } finally { await browser.close(); }
})().catch(error => { console.error(errors,error); process.exitCode = 1; });
