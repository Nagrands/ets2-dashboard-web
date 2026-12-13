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
    } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
