const { chromium } = require('playwright');
const assert = require('node:assert/strict');

(async () => {
    const browser = await chromium.launch();
    try {
        const page = await browser.newPage();
        let http = 0;
        page.on('response', r => { if (r.url().includes('/api/ets2/telemetry') && r.ok()) http++; });
        await page.addInitScript(() => {
            const Native = WebSocket;
            window.sockets = [];
            window.WebSocket = class extends Native {
                constructor(...args) {
                    super(...args);
                    sockets.push(this);
                    this.messages = 0;
                    this.onmessageCount = () => this.messages++;
                    this.addEventListener('message', this.onmessageCount);
                }
            };
        });
        await page.goto(process.argv[2] + '/dashboard-host.html?skin=digital');
        await page.waitForSelector('[data-command="parkbrake"]',{timeout:5000});
        await page.waitForFunction(() => sockets[0]?.messages > 2);
        await page.evaluate(() => sockets[0].close());
        await page.waitForFunction(() => sockets[1]?.messages > 2);
        assert(http > 0);
        const before = http;
        await page.waitForTimeout(400);
        assert.equal(http, before);
        assert(await page.locator('#amber [data-id=speed] strong').textContent());
        // Deliver several updates between paints. The next frame must start no
        // further behind than the preceding snapshot, even at matching rates.
        const speed = await page.evaluate(() => {
            const dash = Object.create(Funbit.Ets.Telemetry.Dashboard.prototype);
            dash.skinConfig = {autoBind:false};
            dash.filter = dash.internalFilter = data => data;
            for (const speed of [10, 20, 30, 40]) {
                dash.process({game:{connected:true}, truck:{speed}});
            }
            return dash.frameData.truck.speed;
        });
        assert.equal(speed, 30);
        const frame = await page.evaluate(() => {
            const dash = Object.create(Funbit.Ets.Telemetry.Dashboard.prototype);
            dash.skinConfig = {autoBind:false};
            dash.filter = dash.internalFilter = data => data;
            for (const n of [0, 6]) {
                dash.process({game:{connected:true}, truck:{displayedGear:n, gear:n, retarderBrake:n,
                    speed:n * 10, engineRpm:n * 200}, navigation:{speedLimit:n * 15}});
            }
            return dash.frameData;
        });
        assert.deepEqual(frame.truck, {displayedGear:6, gear:6, retarderBrake:6, speed:0, engineRpm:0});
        assert.equal(frame.navigation.speedLimit, 90);
        const rates = await page.evaluate(() => {
            const raf = window.requestAnimationFrame;
            window.requestAnimationFrame = () => 0;
            try {
                return [30, 60, 90, 120, 144, 165].map(hz => {
                    const d = Object.create(Funbit.Ets.Telemetry.Dashboard.prototype);
                    d.frame = 0;
                    for (let i = 0; i < hz * 5; i++) d.animationLoop(i * 1000 / hz);
                    const fps = d.frame / 5;
                    const count = d.frame;
                    for (const time of [30000,30005,30010]) d.animationLoop(time);
                    return [fps,d.frame-count];
                });
            } finally { window.requestAnimationFrame = raf; }
        });
        assert.deepEqual(rates, [[30,1],[60,1],[60,1],[60,1],[60,1],[60,1]]);
        await page.selectOption('#local-rate', '30');
        for (const [server, ceiling] of [[60,30], [20,20], [60,30]]) {
            const response = await page.request.post(process.argv[2] + '/test-rate/' + server);
            assert.equal(response.status(), 204);
            await page.waitForTimeout(200);
            const hz = await page.evaluate(async () => {
                const ws = sockets.at(-1);
                const start = ws.messages;
                const time = performance.now();
                await new Promise(resolve => setTimeout(resolve, 1200));
                return (ws.messages - start) * 1000 / (performance.now() - time);
            });
            assert(hz <= ceiling + 1 && hz > ceiling * .75, 'Unexpected rate ' + hz);
        }
        await page.reload();
        await page.waitForFunction(() => document.querySelector('#local-rate').value === '30');
        await page.goto(process.argv[2] + '/dashboard-host.html?skin=premium-digital');
        await page.waitForFunction(() => sockets[0]?.messages > 2 &&
            /^\d+$/.test(document.querySelector('#amber [data-id=speed] strong')?.textContent));
        await page.evaluate(() => sockets[0].close());
        await page.waitForFunction(() => sockets[1]?.messages > 2);
        await page.locator('#pages button').last().click();
        await page.waitForSelector('[data-command="parkbrake"]',{timeout:5000});
        await require('./route.cjs').syncTest(browser,process.argv[2]);
    } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
