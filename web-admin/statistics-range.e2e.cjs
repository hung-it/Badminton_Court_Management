const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');
(async () => {
  const browser = await chromium.launch({ headless: true, channel: 'msedge' });
  try {
    const page = await browser.newPage();
    const requests = [],
      errors = [];
    page.on('pageerror', (e) => errors.push(e.message));
    await page.route('https://fonts.googleapis.com/**', (r) =>
      r.fulfill({ body: '', contentType: 'text/css' }),
    );
    await page.route('**/api/**', (r) => {
      const url = new URL(r.request().url());
      let data = [];
      if (url.pathname === '/api/analytics/statistics/matrix') {
        requests.push(url.search);
        const { searchParams } = url;
        const type = searchParams.get('type');
        const period = searchParams.get('period');
        const year = searchParams.get('year');
        const month = Number(searchParams.get('from')?.slice(5, 7)) || 1;
        const columns =
          period === 'MONTH'
            ? Array.from({ length: 12 }, (_, i) => `T${i + 1}/${year}`)
            : period === 'QUARTER'
              ? [1, 2, 3, 4].map((quarter) => `Q${quarter}/${year}`)
              : ['Kỳ đã chọn'];
        const selectedIndex =
          period === 'MONTH' ? month - 1 : period === 'QUARTER' ? Math.floor((month - 1) / 3) : 0;
        const values = (total) => columns.map((_, i) => (i === selectedIndex ? total : 0));
        data = {
          type,
          columns,
          rows:
            type === 'TIME'
              ? [
                  { id: 'Tổng thu', label: 'Tổng thu', values: values(100000), total: 100000 },
                  { id: 'Chi phí nhập', label: 'Tổng chi', values: values(150000), total: 150000 },
                  { id: 'Chênh lệch', label: 'Lợi nhuận', values: values(-50000), total: -50000 },
                ]
              : [
                  {
                    id: 'import-1',
                    label: 'Phiếu nhập thử',
                    values: values(100000),
                    total: 100000,
                  },
                ],
          totals: values(100000),
          total: 100000,
          note: '',
        };
      }
      return r.fulfill({ json: { success: true, data } });
    });
    await page.addInitScript(() =>
      sessionStorage.setItem(
        'bcm-session',
        JSON.stringify({
          accessToken: 'fixture',
          user: { roles: ['ADMIN'], fullName: 'Range test' },
        }),
      ),
    );
    await page.goto((process.env.ADMIN_TEST_URL || 'http://127.0.0.1:5173') + '/?tab=statistics');
    await page.getByRole('button', { name: 'Xem thống kê', exact: true }).waitFor();
    const tabs = page.getByRole('group', { name: 'Nội dung thống kê' });
    assert.deepEqual(await tabs.getByRole('button').allTextContents(), [
      'Tổng kết',
      'Phiếu nhập hàng',
      'Nhân viên',
      'Khách hàng',
      'Sản phẩm',
      'Tiền sân',
    ]);
    assert.equal(
      await tabs
        .getByRole('button', { name: 'Tổng kết', exact: true })
        .getAttribute('aria-pressed'),
      'true',
    );
    await page.locator('.stat-cards').getByText('Lợi nhuận', { exact: true }).waitFor();
    assert.deepEqual(await page.locator('.stat-cards span').allTextContents(), [
      'Tổng thu',
      'Tổng chi',
      'Lợi nhuận',
    ]);
    const values = await page.locator('.stat-cards strong').allTextContents();
    assert.match(values[0], /100\.000/);
    assert.match(values[1], /150\.000/);
    assert.match(values[2], /-50\.000/);
    const viewStats = page.getByRole('button', { name: 'Xem thống kê', exact: true });
    const overviewChart = page.getByRole('img', { name: 'Biểu đồ Lợi nhuận', exact: true });
    await viewStats.click();
    await overviewChart.waitFor({ timeout: 5000 });
    assert.equal(await overviewChart.locator('rect').count(), 1);
    assert.match(await overviewChart.locator('rect title').textContent(), /-50\.000/);
    await viewStats.click();
    const periodControl = page.getByLabel('Kỳ thống kê', { exact: true });
    const fromDate = page.getByLabel('Từ ngày', { exact: true });
    const toDate = page.getByLabel('Đến ngày', { exact: true });
    const year = page.getByLabel('Năm', { exact: true });
    const month = page.getByLabel('Tháng', { exact: true });
    const quarter = page.getByLabel('Quý', { exact: true });
    const search = page.getByRole('button', { name: 'Tìm kiếm', exact: true });
    assert.equal(await fromDate.count(), 0);
    assert.equal(await toDate.count(), 0);
    assert.equal(await month.locator('option').count(), 13);
    await year.fill('2024');
    await month.selectOption('2');
    await Promise.all([
      page.waitForResponse(
        (r) => r.url().includes('/statistics/matrix?') && r.url().includes('to=2024-02-29'),
      ),
      search.click(),
    ]);
    await page.getByRole('columnheader', { name: 'T2/2024', exact: true }).waitFor();
    assert.equal(await page.locator('.stat-table thead th').count(), 3);
    await periodControl.selectOption('QUARTER');
    assert.equal(await month.count(), 0);
    assert.equal(await quarter.locator('option').count(), 5);
    await year.fill('2026');
    await quarter.selectOption('2');
    await Promise.all([
      page.waitForResponse(
        (r) =>
          r.url().includes('/statistics/matrix?') &&
          new URL(r.url()).searchParams.get('period') === 'QUARTER',
      ),
      search.click(),
    ]);
    await tabs.getByRole('button', { name: 'Phiếu nhập hàng', exact: true }).click();
    await page.locator('.stat-table').getByText('Phiếu nhập thử', { exact: true }).waitFor();
    const importQuery = new URLSearchParams(requests.at(-1));
    assert.equal(importQuery.get('type'), 'IMPORT');
    assert.equal(importQuery.get('period'), 'QUARTER');
    assert.equal(importQuery.get('from'), '2026-04-01');
    assert.equal(importQuery.get('to'), '2026-06-30');
    assert.deepEqual(await page.locator('.stat-table thead th').allTextContents(), [
      'Chỉ tiêu',
      'Q2/2026',
      'Tổng cộng',
    ]);
    assert.equal(await page.locator('.stat-table tbody tr').count(), 1);
    await tabs.getByRole('button', { name: 'Tổng kết', exact: true }).click();
    await page.locator('.stat-cards').getByText('Lợi nhuận', { exact: true }).waitFor();
    assert.equal(await page.locator('.stat-table tbody tr').count(), 3);
    await periodControl.selectOption('DATE');
    assert.equal(await year.count(), 0);
    await fromDate.fill('2024-01-01');
    await toDate.fill('2025-01-01');
    const count = requests.length;
    await viewStats.click();
    await page.getByRole('alert').filter({ hasText: 'tối đa 366 ngày' }).waitFor();
    assert.equal(requests.length, count, 'invalid daily range must not call the API');
    await toDate.fill('2024-12-31');
    await Promise.all([
      page.waitForResponse(
        (r) => r.url().includes('/statistics/matrix?') && r.url().includes('to=2024-12-31'),
      ),
      viewStats.click(),
    ]);
    await overviewChart.waitFor();
    assert.match(await overviewChart.locator('rect title').textContent(), /-50\.000/);
    assert.equal(requests.length, count + 1);
    assert.match(requests.at(-1), /to=2024-12-31/);
    await periodControl.selectOption('YEAR');
    for (const control of [fromDate, toDate, month, quarter])
      assert.equal(await control.count(), 0);
    await Promise.all([
      page.waitForResponse(
        (r) => r.url().includes('/statistics/matrix?') && r.url().includes('period=YEAR'),
      ),
      search.click(),
    ]);
    const yearQuery = new URLSearchParams(requests.at(-1));
    assert.equal(yearQuery.get('year'), '2026');
    assert.equal(yearQuery.has('from'), false);
    assert.equal(yearQuery.has('to'), false);
    assert.deepEqual(errors, []);
    console.log(
      'PASS statistics: summary amounts, profit chart, month and quarter selectors, leap day, year and custom date ranges',
    );
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
