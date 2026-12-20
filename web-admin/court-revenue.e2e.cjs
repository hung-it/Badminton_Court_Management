// All API traffic is mocked; no sales, bookings or database writes.
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');
(async () => {
  const browser = await chromium.launch({ headless: true, channel: 'msedge' });
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 1000 } }),
      queries = [],
      errors = [];
    let fail = false;
    page.on('pageerror', (e) => errors.push(e.message));
    await page.route('https://fonts.googleapis.com/**', (r) =>
      r.fulfill({ body: '', contentType: 'text/css' }),
    );
    await page.route('**/api/**', (route) => {
      const url = new URL(route.request().url()),
        q = url.searchParams;
      let data = [];
      if (url.pathname === '/api/analytics/revenue-dashboard')
        data = {
          from: q.get('from'),
          to: q.get('to'),
          previousFrom: '2026-01-01',
          previousTo: '2026-01-01',
          totalRevenue: 0,
          previousRevenue: 0,
          growthPercent: null,
          invoiceCount: 0,
          averageInvoice: 0,
          trend: [],
          composition: [],
          payments: [
            { label: 'CASH', amount: 0 },
            { label: 'VNPAY', amount: 0 },
          ],
          paymentUnallocated: 0,
          topCourts: [],
          warnings: [],
        };
      if (url.pathname === '/api/analytics/courts') {
        queries.push(new URLSearchParams(q));
        if (fail)
          return route.fulfill({
            status: 500,
            json: { success: false, message: 'Không tải được doanh thu sân' },
          });
        let rows = Array.from({ length: 24 }, (_, i) => ({
          courtId: 'court-' + (i + 1),
          courtCode: i + 1,
          courtName: 'Sân kiểm thử ' + String(i + 1).padStart(2, '0'),
          branchName: 'Chi nhánh thử',
          district: i % 2 === 0 ? 'Quận 7' : 'Bình Thạnh',
          archived: false,
          revenue: (i + 1) * 100000,
          startTime: (i + 1) % 3 === 0 ? '09:00:00' : '08:00:00',
        }));
        if (q.get('district')) rows = rows.filter((r) => r.district === q.get('district'));
        if (q.get('search'))
          rows = rows.filter((r) => (r.courtName + ' ' + r.courtCode).includes(q.get('search')));
        if (q.get('startTime')) rows = rows.filter((r) => r.startTime === q.get('startTime'));
        const sort = q.get('sort');
        rows.sort((a, b) =>
          sort === 'REVENUE_ASC'
            ? a.revenue - b.revenue
            : sort === 'NAME_ASC'
              ? a.courtName.localeCompare(b.courtName, 'vi')
              : sort === 'NAME_DESC'
                ? b.courtName.localeCompare(a.courtName, 'vi')
                : b.revenue - a.revenue,
        );
        const index = Number(q.get('page') || 0),
          totalRevenue = rows.reduce((sum, row) => sum + row.revenue, 0);
        data = {
          from: q.get('from'),
          to: q.get('to'),
          courts: rows.slice(index * 20, index * 20 + 20),
          totalRevenue,
          unallocatedRevenue: 0,
          page: index,
          totalPages: Math.ceil(rows.length / 20),
          totalElements: rows.length,
          districts: ['Quận 7', 'Bình Thạnh'],
          timeSlots: [
            { startTime: '08:00:00', endTime: '09:00:00' },
            { startTime: '09:00:00', endTime: '10:00:00' },
          ],
        };
      }
      return route.fulfill({ json: { success: true, data } });
    });
    await page.addInitScript(() =>
      sessionStorage.setItem(
        'bcm-session',
        JSON.stringify({
          accessToken: 'fixture',
          user: { roles: ['ADMIN'], fullName: 'Revenue test' },
        }),
      ),
    );
    await page.goto(
      (process.env.ADMIN_TEST_URL || 'http://127.0.0.1:5173') + '/?tab=revenue-breakdown',
    );
    const panel = page.getByRole('article', { name: 'Doanh thu từng sân' }),
      form = panel.getByRole('form', { name: 'Bộ lọc doanh thu sân' });
    await panel.getByRole('table').waitFor();
    assert(await panel.evaluate((el) => el.previousElementSibling.classList.contains('rd-top')));
    assert.equal(await panel.locator('tbody tr').count(), 20);
    assert.match(await panel.locator('.rd-court-summary').innerText(), /30\.000\.000/);
    await panel.getByRole('button', { name: 'Trang sau', exact: true }).click();
    await panel.getByText('Trang 2 / 2', { exact: true }).waitFor();
    assert.equal(await panel.locator('tbody tr').count(), 4);
    assert.match(await panel.locator('.rd-court-summary').innerText(), /30\.000\.000/);
    await form.getByLabel('Khu vực sân', { exact: true }).selectOption('Quận 7');
    await form.getByLabel('Tìm sân', { exact: true }).fill('Sân kiểm thử');
    await form.getByLabel('Doanh thu sân từ ngày', { exact: true }).fill('2076-04-30');
    await form.getByLabel('Doanh thu sân đến ngày', { exact: true }).fill('2076-04-30');
    await form.getByLabel('Khung giờ chơi', { exact: true }).selectOption('09:00:00|10:00:00');
    await form.getByLabel('Sắp xếp doanh thu sân', { exact: true }).selectOption('REVENUE_ASC');
    await form.getByRole('button', { name: 'Lọc doanh thu sân', exact: true }).click();
    await panel.getByRole('table').waitFor();
    const applied = queries.at(-1);
    for (const [key, value] of Object.entries({
      district: 'Quận 7',
      search: 'Sân kiểm thử',
      from: '2076-04-30',
      to: '2076-04-30',
      startTime: '09:00:00',
      endTime: '10:00:00',
      sort: 'REVENUE_ASC',
      page: '0',
    }))
      assert.equal(applied.get(key), value);
    assert.equal(await panel.locator('tbody tr').count(), 4);
    assert.match(await panel.locator('tbody tr').first().innerText(), /Sân kiểm thử 03/);
    await form.getByLabel('Sắp xếp doanh thu sân', { exact: true }).selectOption('NAME_DESC');
    await form.getByRole('button', { name: 'Lọc doanh thu sân', exact: true }).click();
    await panel.getByRole('table').waitFor();
    assert.match(await panel.locator('tbody tr').first().innerText(), /Sân kiểm thử 21/);
    await form.getByRole('button', { name: 'Đặt lại', exact: true }).click();
    await panel.getByRole('table').waitFor();
    assert.equal(await form.getByLabel('Khu vực sân', { exact: true }).inputValue(), '');
    assert.equal(await form.getByLabel('Khung giờ chơi', { exact: true }).inputValue(), '');
    assert.equal(
      await form.getByLabel('Doanh thu sân từ ngày', { exact: true }).inputValue(),
      await page.locator('.rd-filters').getByLabel('Từ ngày', { exact: true }).inputValue(),
    );
    fail = true;
    await form.getByRole('button', { name: 'Lọc doanh thu sân', exact: true }).click();
    await panel.getByRole('alert').filter({ hasText: 'Không tải được doanh thu sân' }).waitFor();
    assert.equal(await panel.getByRole('table').count(), 0);
    assert.equal(await page.locator('.rd-kpis').count(), 1);
    fail = false;
    await panel.getByRole('button', { name: 'Thử lại', exact: true }).click();
    await panel.getByRole('table').waitFor();
    await form.getByLabel('Tìm sân', { exact: true }).fill('không có');
    await form.getByRole('button', { name: 'Lọc doanh thu sân', exact: true }).click();
    await panel.getByText('Không có sân phù hợp với bộ lọc.', { exact: true }).waitFor();
    assert.equal(await panel.locator('tbody tr').count(), 0);
    assert.doesNotMatch(await panel.innerText(), /NaN|Infinity/);
    await form.getByLabel('Doanh thu sân từ ngày', { exact: true }).fill('2027-12-31');
    await form.getByLabel('Doanh thu sân đến ngày', { exact: true }).fill('2026-01-01');
    const count = queries.length;
    await form.getByRole('button', { name: 'Lọc doanh thu sân', exact: true }).click();
    await panel.getByRole('alert').filter({ hasText: 'Từ ngày không sau Đến ngày' }).waitFor();
    assert.equal(queries.length, count);
    for (const width of [1440, 1024, 768, 375]) {
      await page.setViewportSize({ width, height: 1000 });
      assert(
        await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
        'overflow ' + width,
      );
    }
    assert.deepEqual(errors, []);
    console.log(
      'PASS court revenue: placement, district/search/date/time filters, sorting, pagination totals, reset, errors/retry, empty state, mobile layout; no JavaScript errors.',
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
