// Run through BrowserServerTest. Timestamps use the same host clock in Java and Chromium.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const skin = process.env.PERFORMANCE_SKIN === 'premium-digital' ? 'premium-digital' : 'gauges';

async function measure(browser, count) {
    const pages = await Promise.all(Array.from({length:count}, async () => {
        const page = await browser.newPage();
        await page.addInitScript(() => {
            window.metrics = {frames:[], age:[], displayed:[], received:0};
            const Native = WebSocket;
            window.WebSocket = class extends Native {
                constructor(...args) {
                    super(...args);
                    this.addEventListener('message', e => {
                        metrics.latest = JSON.parse(e.data);
                        metrics.received++;
                    });
                }
            };
        });
        await page.goto(process.argv[2] + '/dashboard-host.html?skin=' + skin);
        await page.waitForFunction(() => metrics.received > 3);
        await page.evaluate(() => {
            const proto = Funbit.Ets.Telemetry.Dashboard.prototype;
            const render = proto.render;
            let previous = performance.now();
            proto.render = function (...args) {
                render.apply(this, args);
                const now = performance.now();
                metrics.frames.push(now - previous);
                previous = now;
                metrics.age.push(Date.now() - metrics.latest.testTime);
                // The test source changes speed once per 16 ms tick. Ignore turns of the ramp.
                const tick = Math.floor(Date.now() / 16);
                const phase = tick % 90;
                if (phase > 12 && phase < 78) {
                    const speed = Number(document.querySelector('#velocity, #amber [data-id=speed] strong').textContent);
                    const offset = tick % 180 < 90 ? 90 - speed : speed;
                    metrics.displayed.push(Date.now() - (tick - phase + offset) * 16);
                }
            };
        });
        return page;
    }));
    await pages[0].waitForTimeout(1000);
    const start = await pages[0].evaluate(() => metrics.latest);
    await Promise.all(pages.map(p => p.evaluate(() => {
        metrics.frames = []; metrics.age = []; metrics.displayed = []; metrics.received = 0;
    })));
    await pages[0].waitForTimeout(3000);
    const results = await Promise.all(pages.map(p => p.evaluate(() => metrics)));
    const end = results[0].latest;
    const seconds = (end.testTime - start.testTime) / 1000;
    assert(results.every(m => m.frames.length && m.received));
    function percentiles(key) {
        const values = results.flatMap(m => m[key]).sort((a,b) => a-b);
        return [.5,.95].map(k => +values[Math.floor(values.length*k)].toFixed(1));
    }
    console.log('BENCH', JSON.stringify({skin, count, samplesPerSec: Math.round((end.samples-start.samples)/seconds),
        repliesPerSec: results.map(m => Math.round(m.received/seconds)),
        cpuMsPerSec: Math.round((end.cpu-start.cpu)/seconds),
        displayedSpeedAgeMs:percentiles('displayed'), frameMs:percentiles('frames'), latestAgeAtRenderMs:percentiles('age')}));
    await Promise.all(pages.map(p => p.close()));
}

(async () => {
    const browser = await chromium.launch();
    try { for (const n of [1,3,5]) await measure(browser,n); }
    finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
