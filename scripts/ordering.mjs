import { chromium } from 'playwright-core';
import assert from 'node:assert/strict';

const browser = await chromium.launch({ channel: 'chrome' });
const baseURL = 'http://localhost:8080';
const errors = [];
try {
  const customer = await browser.newPage({ baseURL });
  const vendor = await browser.newPage({ baseURL });
  let events = 0;
  for (const page of [customer, vendor]) {
    page.setDefaultTimeout(12000);
    page.on('pageerror', error => { errors.push(error.message); console.error(error); });
    page.on('websocket', socket => socket.on('framereceived', () => events++));
    await page.route('https://**', route => route.abort());
  }
  await vendor.goto('/vendor');
  await vendor.fill('input[name=username]', 'vendor');
  await vendor.fill('input[name=password]', process.env.VENDOR_PASSWORD);
  await vendor.click('button[type=submit]');
  await vendor.waitForSelector('#stallSel');
  await customer.goto('/');
  await customer.click('button[data-stall="mayuri"]');
  await customer.fill('#nameIn','Portal test');
  await customer.click('[data-inc="m1"]');
  await customer.click('#openCart');
  await customer.click('#placeBtn');
  await customer.waitForSelector('.token .num');
  const card = vendor.locator('.card').filter({hasText:'Portal test'});
  for (const action of ['accept','ready','deliver']) {
    await card.locator('[data-'+action+']').click();
  }
  await customer.click('[data-star="5"]');
  const saved = customer.waitForResponse(r => r.url().endsWith('/rating'));
  await customer.click('#submitRatingBtn');
  assert.equal((await saved).status(),200);
  assert.ok(events > 0, 'Expected a WebSocket update');
  assert.deepEqual(errors,[]);
  console.log('Verified login, checkout, pickup, live updates and rating.');
} finally {
  await browser.close();
}
