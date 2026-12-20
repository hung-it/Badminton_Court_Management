// This fixture intercepts the API and never edits accounts in the real database.
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');

(async () => {
  const browser = await chromium.launch({ headless: true, channel: 'msedge' });
  try {
    const page = await browser.newPage({ viewport: { width: 1366, height: 1000 } });
    const account = {
      id: 'customer-user-id',
      fullName: 'Khách hiện có',
      email: 'customer@test.local',
      phone: '0987654321',
      address: 'Quận 3',
      roles: ['CUSTOMER'],
      createdAt: '2026-01-01T00:00:00',
      canEdit: true,
      canLock: true,
    };
    const locked = {
      ...account,
      id: 'locked-user-id',
      fullName: 'Khách đã khóa',
      canEdit: false,
      canLock: false,
      canUnlock: true,
      deletedAt: '2026-01-02T00:00:00',
    };
    const admin = {
      ...account,
      id: 'admin-id',
      fullName: 'Quản lý hiện tại',
      email: 'admin@test.local',
      roles: ['ADMIN'],
      canLock: false,
    };
    const changes = [];
    const errors = [];
    page.on('pageerror', (error) => errors.push(error.message));
    await page.route('https://fonts.googleapis.com/**', (route) =>
      route.fulfill({ body: '', contentType: 'text/css' }),
    );
    await page.route('**/api/**', async (route) => {
      const request = route.request();
      const url = new URL(request.url());
      if (url.pathname === '/api/admin/accounts') {
        return route.fulfill({
          json: { success: true, data: { accounts: [account, locked, admin], totalPages: 1 } },
        });
      }
      if (url.pathname === '/api/admin/accounts/' + account.id && request.method() === 'PUT') {
        const body = request.postDataJSON();
        changes.push(body);
        if (changes.length === 1) {
          return route.fulfill({
            status: 409,
            json: { success: false, message: 'Email đã được sử dụng.' },
          });
        }
        Object.assign(account, body);
        return route.fulfill({ json: { success: true, message: 'Account updated' } });
      }
      return route.fulfill({ json: { success: true, data: [] } });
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
    const row = page.getByRole('row').filter({ hasText: 'Khách hiện có' });
    const lockedRow = page.getByRole('row').filter({ hasText: 'Khách đã khóa' });
    await lockedRow.waitFor();
    assert.equal(await lockedRow.getByRole('button', { name: 'Sửa', exact: true }).count(), 0);
    await row.getByRole('button', { name: 'Sửa', exact: true }).click();
    const form = page.getByRole('region', { name: 'Thông tin tài khoản' });
    await form.getByRole('heading', { name: 'Sửa tài khoản', exact: true }).waitFor();
    assert.equal(await form.getByLabel('Họ tên').inputValue(), account.fullName);
    assert.equal(await form.getByLabel('Email').inputValue(), account.email);
    assert.equal(await form.getByLabel('Số điện thoại').inputValue(), account.phone);
    assert.equal(await form.getByLabel('Địa chỉ').inputValue(), account.address);
    assert.equal(await form.getByLabel('Vai trò tài khoản').count(), 0);
    assert.equal(await form.getByLabel('Mật khẩu').count(), 0);

    const revisedProfile = {
      fullName: 'Khách đã cập nhật',
      email: 'updated@test.local',
      phone: '0900000001',
      address: 'Quận 1',
    };
    await form.getByLabel('Họ tên').fill(revisedProfile.fullName);
    await form.getByLabel('Email').fill(revisedProfile.email);
    await form.getByLabel('Số điện thoại').fill(revisedProfile.phone);
    await form.getByLabel('Địa chỉ').fill(revisedProfile.address);
    await form.getByRole('button', { name: 'Lưu', exact: true }).click();
    await form.getByRole('alert').filter({ hasText: 'Email đã được sử dụng.' }).waitFor();
    assert.equal(await form.getByLabel('Họ tên').inputValue(), revisedProfile.fullName);
    await form.getByRole('button', { name: 'Lưu', exact: true }).click();
    await page.getByRole('status').filter({ hasText: 'Đã cập nhật tài khoản.' }).waitFor();
    await page.getByRole('row').filter({ hasText: revisedProfile.fullName }).waitFor();
    assert.deepEqual(changes, [revisedProfile, revisedProfile]);

    const adminRow = page.getByRole('row').filter({ hasText: admin.fullName });
    await adminRow.getByRole('button', { name: 'Sửa', exact: true }).click();
    assert.equal(await form.getByLabel('Email').inputValue(), admin.email);
    await form.getByText('Nếu đổi email', { exact: false }).waitFor();
    assert.deepEqual(errors, []);
    console.log(
      'PASS account editing: eligibility, prefilled profile, PUT payload, conflict recovery and refreshed list.',
    );
  } finally {
    await browser.close();
  }
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
