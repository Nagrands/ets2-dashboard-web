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
        await page.waitForFunction(() => sockets[0]?.messages > 2);
        await page.evaluate(() => sockets[0].close());
        await page.waitForFunction(() => sockets[1]?.messages > 2);
        assert(http > 0);
        const before = http;
        await page.waitForTimeout(400);
        assert.equal(http, before);
        assert(await page.locator('#velocity').textContent());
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
    } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
