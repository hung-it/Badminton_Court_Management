// Isolated API fixtures only; this suite never creates accounts in the real database.
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');
(async () => {
  const browser = await chromium.launch({ headless: true, channel: 'msedge' });
  try {
    const page = await browser.newPage({ viewport: { width: 1366, height: 1000 } }),
      created = [],
      errors = [];
    let fail = true,
      hold = null;
    const accounts = [
      {
        id: 'existing-customer',
        fullName: 'Khách hiện có',
        email: 'existing@test.local',
        phone: '0987654321',
        roles: ['CUSTOMER'],
        createdAt: '2026-01-01T00:00:00',
        canLock: true,
        canUnlock: false,
      },
    ];
    page.on('pageerror', (e) => errors.push(e.message));
    await page.route('https://fonts.googleapis.com/**', (route) =>
      route.fulfill({ body: '', contentType: 'text/css' }),
    );
    await page.route('**/api/**', async (route) => {
      const request = route.request(),
        url = new URL(request.url());
      let data = [];
      if (url.pathname === '/api/admin/accounts') {
        if (request.method() === 'POST') {
          const body = request.postDataJSON();
          created.push(body);
          if (fail)
            return route.fulfill({
              status: 409,
              json: {
                success: false,
                message: 'Email đã được sử dụng.',
                data: { email: 'Email đã được sử dụng.' },
              },
            });
          if (hold) await hold;
          data = {
            id: 'new-' + created.length,
            ...body,
            roles: [body.role],
            createdAt: '2026-12-01T12:00:00',
            staffId: body.role === 'STAFF' ? 'staff-id' : null,
            customerId: body.role === 'CUSTOMER' ? 'customer-id' : null,
            canLock: body.role === 'CUSTOMER',
            canUnlock: false,
          };
          accounts.unshift(data);
          return route.fulfill({ status: 201, json: { success: true, data } });
        }
        const role = url.searchParams.get('role'),
          rows = role ? accounts.filter((a) => a.roles.includes(role)) : accounts;
        data = { accounts: rows, page: 0, totalPages: 1, totalElements: rows.length };
      }
      return route.fulfill({ json: { success: true, data } });
    });
    await page.addInitScript(() =>
      sessionStorage.setItem(
        'bcm-session',
        JSON.stringify({
          accessToken: 'mock-admin',
          user: { id: 'admin-id', roles: ['ADMIN'], fullName: 'Admin' },
        }),
      ),
    );
    await page.goto((process.env.ADMIN_TEST_URL || 'http://127.0.0.1:5173') + '/?tab=accounts');
    await page.getByText('Khách hiện có', { exact: true }).waitFor();
    assert.equal(
      await page.getByRole('button', { name: '+ Thêm khách hàng', exact: true }).count(),
      0,
    );
    await page.getByRole('button', { name: '+ Thêm', exact: true }).click();
    const form = page.getByRole('region', { name: 'Thông tin tài khoản' });
    await form.getByRole('heading', { name: 'Thêm tài khoản', exact: true }).waitFor();
    assert.deepEqual(
      await form
        .getByLabel('Vai trò tài khoản', { exact: true })
        .locator('option')
        .allTextContents(),
      ['Thu ngân', 'Khách hàng'],
    );
    assert.equal(
      await form.getByLabel('Vai trò tài khoản', { exact: true }).inputValue(),
      'CUSTOMER',
    );
    async function fill(name, email) {
      for (const [label, value] of [
        ['Họ tên', name],
        ['Email', email],
        ['Số điện thoại', '0987654321'],
        ['Địa chỉ', 'Test address'],
        ['Mật khẩu', 'Account123!'],
      ])
        await form.getByLabel(label, { exact: true }).fill(value);
    }
    await form.getByLabel('Vai trò tài khoản', { exact: true }).selectOption('STAFF');
    await fill('Thu ngân mới', 'cashier@test.local');
    await form.getByRole('button', { name: 'Lưu', exact: true }).click();
    await form.getByText('Email đã được sử dụng.', { exact: true }).first().waitFor();
    assert.equal(await form.getByLabel('Vai trò tài khoản', { exact: true }).inputValue(), 'STAFF');
    assert.equal(await form.locator('input[type="email"]').getAttribute('aria-invalid'), 'true');
    await form.locator('input[type="email"]').fill('cashier-fixed@test.local');
    fail = false;
    let release;
    hold = new Promise((resolve) => {
      release = resolve;
    });
    await Promise.all([
      page.waitForRequest(
        (r) => r.method() === 'POST' && new URL(r.url()).pathname === '/api/admin/accounts',
      ),
      form.getByRole('button', { name: 'Lưu', exact: true }).click(),
    ]);
    assert(await form.getByLabel('Vai trò tài khoản', { exact: true }).isDisabled());
    assert(await form.getByRole('button', { name: 'Hủy', exact: true }).isDisabled());
    release();
    hold = null;
    await form.waitFor({ state: 'hidden' });
    await page.getByText('Đã thêm tài khoản Thu ngân.', { exact: true }).waitFor();
    assert.equal(created.at(-1).role, 'STAFF');
    assert.equal(created.at(-1).roles, undefined);
    await page.getByLabel('Lọc vai trò', { exact: true }).selectOption('STAFF');
    await page.getByText('Thu ngân mới', { exact: true }).waitFor();
    await page.getByRole('button', { name: '+ Thêm', exact: true }).click();
    await form.waitFor();
    assert.equal(
      await form.getByLabel('Vai trò tài khoản', { exact: true }).inputValue(),
      'CUSTOMER',
    );
    await fill('Khách hàng mới', 'customer@test.local');
    await form.getByRole('button', { name: 'Lưu', exact: true }).click();
    await form.waitFor({ state: 'hidden' });
    await page.getByText('Đã thêm tài khoản Khách hàng.', { exact: true }).waitFor();
    await page.getByText('Khách hàng mới', { exact: true }).waitFor();
    assert.equal(created.at(-1).role, 'CUSTOMER');
    assert.equal(await page.getByLabel('Lọc vai trò', { exact: true }).inputValue(), '');
    assert.equal(await page.locator('.accounts-panel tbody tr').count(), 3);
    await page.getByRole('button', { name: '+ Thêm', exact: true }).click();
    await form.waitFor();
    for (const width of [1366, 768, 375]) {
      await page.setViewportSize({ width, height: 1000 });
      assert(
        await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
        'overflow ' + width,
      );
    }
    assert.deepEqual(errors, []);
    console.log(
      'PASS account creation: + Add, STAFF/CUSTOMER only, correct API/role, error preservation, busy protection, default customer, refresh visibility and mobile layout.',
    );
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
