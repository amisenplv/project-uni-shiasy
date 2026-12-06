const assert = require('node:assert/strict');
const { resolve } = require('node:path');
const { pathToFileURL } = require('node:url');
const { chromium } = require(process.env.FARMOON_PLAYWRIGHT_MODULE || 'playwright');
const root = resolve('docs/implementation/evidence/M2-01B');

(async () => {
  const browser = await chromium.launch({executablePath: process.env.FARMOON_CHROME || '/usr/bin/google-chrome', args: ['--no-sandbox']});
  try {
    const page = await browser.newPage({viewport: {width: 360, height: 780}, isMobile: true, hasTouch: true});
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    const url = pathToFileURL(resolve(root, 'fuel-progressive.html')).href;
    const get = id => page.locator('#' + id);
    const fill = (id, value) => get(id).fill(value);
    const click = id => get(id).click();
    const visible = id => get(id).isVisible();
    const submit = () => page.locator('#fuel button[type=submit]').click();
    const snap = name => page.screenshot({path: resolve(root, 'screenshots', name + '.png'), fullPage: true});
    const expectSummary = async (...strings) => {
      const text = await get('record-values').textContent();
      for (const string of strings) assert.ok(text.includes(string), text);
    };
    const open = () => page.goto(url);
    const expand = () => page.locator('summary').click();

    await open();
    assert.deepEqual(await page.locator('html').evaluate(el => [el.lang, el.dir]), ['fa', 'rtl']);
    assert.equal(await get('amount').getAttribute('inputmode'), 'decimal');
    assert.ok(await get('amount').evaluate(input => input.required));
    assert.equal(await visible('volume'), false);
    await snap('prototype-01-payment');
    const receipts = [
      ['۳۰٬۰۰۰', '۳۰٬۰۰۰', {volume: '۲۰', rate: '۱۵۰۰'}, '۲۰ لیتر', '۱٬۵۰۰ تومان'],
      ['٨٥٬٠٠٠', '۸۵٬۰۰۰', {volume: '۱۷'}, '۱۷ لیتر', 'ثبت نشده'],
      ['۴۸۰۰۰', '۴۸٬۰۰۰', {}, 'ثبت نشده', 'ثبت نشده'],
      ['۴۵٬۰۰۰', '۴۵٬۰۰۰', {odometer: '۱۲۵۰'}, 'ثبت نشده', 'ثبت نشده'],
      ['۵۴٬۰۰۰', '۵۴٬۰۰۰', {}, 'ثبت نشده', 'ثبت نشده'],
    ];
    for (const [index, [input, amount, extras, volume, rate]] of receipts.entries()) {
      await open();
      await fill('amount', input);
      if (Object.keys(extras).length) {
        await expand();
        for (const [id, value] of Object.entries(extras)) await fill(id, value);
        if (index === 0) await snap('prototype-02-details');
        await expand();
      }
      await submit();
      assert.ok(await visible('record'));
      const expected = ['مبلغ پرداختی' + amount + ' تومان', 'حجم سوخت' + volume, 'قیمت هر لیتر' + rate];
      if (index === 3) expected.push('کارکرد خودرو۱٬۲۵۰ کیلومتر');
      await expectSummary(...expected);
      if (index === 2) await snap('prototype-03-payment-only-record');
      console.log('PASS M2-01 receipt ' + (index + 1) + ' with all supplied details and exact payment');
    }

    await open();
    await fill('amount', '۱۵۰٬۰۰۰');
    await submit();
    await expectSummary('۱۵۰٬۰۰۰ تومان');
    await click('edit');
    for (const invalid of ['۰', '-۱', '۱۲٫۳۴', '۹۲۲۳۳۷۲۰۳۶۸۵۴۷۷۵۸۰٫۸', '۱۲٬۳۴']) {
      await fill('amount', invalid);
      await submit();
      assert.equal(await get('amount').inputValue(), invalid);
      assert.equal(await get('amount').getAttribute('aria-invalid'), 'true');
    }
    await fill('amount', '٣٠٠٬٠٠٠٫١');
    await expand();
    await fill('volume', '۰');
    await expand();
    await submit();
    assert.equal(await visible('volume-error'), true);
    await fill('volume', '۲۰');
    await fill('rate', '۱۵۰۰۰');
    await fill('odometer', '۰');
    await fill('time', '۰۹:۳۰');
    await fill('station', 'آزمایشی');
    await fill('notes', 'یادداشت نمونه');
    await get('full').check();
    await expand();
    await submit();
    assert.ok(await visible('confirmation'));
    await snap('prototype-04-reconciliation');
    await page.getByRole('button', {name: 'بازگشت به فرم'}).click();
    assert.equal(await get('amount').inputValue(), '٣٠٠٬٠٠٠٫١');
    await submit();
    await click('confirm');
    await expectSummary('۳۰۰٬۰۰۰٫۱ تومان', '۲۰ لیتر', '۱۵٬۰۰۰ تومان', '۰ کیلومتر', '۰۹:۳۰', 'آزمایشی', 'یادداشت نمونه', 'باک پر شد');
    await click('edit');
    assert.equal(await visible('volume'), true);
    await fill('volume', '');
    await fill('rate', '');
    await fill('amount', '۱۲');
    await click('cancel');
    await click('confirm');
    await expectSummary('۳۰۰٬۰۰۰٫۱ تومان', '۲۰ لیتر');
    await click('edit');
    await fill('volume', '');
    await fill('rate', '');
    await submit();
    await expectSummary('۳۰۰٬۰۰۰٫۱ تومان', 'حجم سوختثبت نشده', 'قیمت هر لیترثبت نشده', '۰ کیلومتر');
    console.log('PASS exact decimal, invalid precision/grouping/zero/negative/overflow, hidden error reveal, explicit discrepancy confirmation, cancellation and edit removal');

    await open();
    await expand();
    await fill('volume', '۰٫۰۰۱');
    await fill('rate', '۱۵۰');
    await click('use-estimate');
    assert.equal(await get('amount').inputValue(), '۰٫۲');
    await submit();
    await expectSummary('۰٫۲ تومان');
    await open();
    await expand();
    await fill('amount', '۹۲۲۳۳۷۲۰۳۶۸۵۴۷۷۵۸۰٫۷');
    await fill('rate', '۱۵۰۰');
    await submit();
    await expectSummary('۹۲۲٬۳۳۷٬۲۰۳٬۶۸۵٬۴۷۷٬۵۸۰٫۷ تومان', 'حجم سوختثبت نشده', 'قیمت هر لیتر۱٬۵۰۰ تومان');
    console.log('PASS explicit calculated amount with half-even rounding and maximum amount with rate only');

    await page.setViewportSize({width: 320, height: 600});
    await open();
    await page.locator('html').evaluate(el => { el.style.fontSize = '150%'; });
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    await snap('prototype-05-compact-large-type');
    await fill('amount', '۱۵۰٬۰۰۰');
    await click('cancel');
    await get('confirmation').waitFor({state: 'visible'});
    const dialogFits = await get('confirmation').evaluate((dialog) => {
      const style = getComputedStyle(dialog);
      const rect = dialog.getBoundingClientRect();
      const padding = [style.paddingTop, style.paddingRight, style.paddingBottom, style.paddingLeft];
      return padding.every(value => parseFloat(value) >= 16) &&
        rect.left >= 0 && rect.right <= innerWidth && rect.top >= 0 && rect.bottom <= innerHeight &&
        dialog.scrollWidth <= dialog.clientWidth;
    });
    assert.ok(dialogFits);
    await page.keyboard.press('Escape');
    assert.equal(await get('amount').inputValue(), '۱۵۰٬۰۰۰');
    assert.deepEqual(errors, []);
    console.log('PASS compact RTL web layout and padded confirmation at 150%, Escape preserves draft, no browser script errors');
  } finally {
    await browser.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
