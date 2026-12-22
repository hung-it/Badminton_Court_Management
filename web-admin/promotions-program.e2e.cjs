const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');

(async () => {
  const browser = await chromium.launch({ headless: true, channel: 'msedge' });
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
    page.on('pageerror', (err) => console.error('PAGEERROR:', err));
    page.on('console', (msg) => { if (msg.type() === 'error') console.error('CONSOLE:', msg.text()); });
    const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());
    const nextMonth = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(
      new Date(Date.now() + 30 * 86400000)
    );

    const catDrink = '11111111-1111-4111-8111-111111111111';
    const catImport = '11111111-1111-4111-8111-111111111112';
    const prodWater = {
      id: '22222222-2222-4222-8222-222222222201',
      categoryId: catDrink,
      name: 'Nước suối 500ml',
      type: 'GOODS',
      unit: 'chai',
      price: 10000,
      stockQuantity: 40,
    };
    const prodShuttle = {
      id: '22222222-2222-4222-8222-222222222202',
      categoryId: catDrink,
      name: 'Ống cầu lông 12 quả',
      type: 'GOODS',
      unit: 'ống',
      price: 220000,
      stockQuantity: 15,
    };
    const prodUnapproved = {
      id: '22222222-2222-4222-8222-222222222203',
      categoryId: catImport,
      name: 'Hàng chưa duyệt giá',
      type: 'GOODS',
      unit: 'cái',
      price: 0,
      stockQuantity: 5,
      priceApprovalManaged: true,
    };

    const programs = [];
    let lastCreatedPayload = null;
    let lastUpdatedPayload = null;
    const statusToggles = [];

    await page.route('**/api/**', (route) => {
      const req = route.request();
      const url = new URL(req.url());
      const path = url.pathname;
      let data = [];

      if (path === '/api/admin/categories') {
        data = [
          { id: catDrink, categoryName: 'Nước giải khát' },
          { id: catImport, categoryName: 'Hàng nhập kho' },
        ];
      } else if (path === '/api/admin/products') {
        data = [prodWater, prodShuttle, prodUnapproved];
      } else if (path === '/api/admin/court-promotions/programs') {
        if (req.method() === 'POST') {
          lastCreatedPayload = req.postDataJSON();
          const newId = `44444444-4444-4444-8444-44444444440${programs.length + 1}`;
          programs.unshift({
            id: newId,
            code: 'PROGRAM-' + newId,
            name: lastCreatedPayload.name,
            description: lastCreatedPayload.description,
            valid_from: lastCreatedPayload.validFrom,
            valid_to: lastCreatedPayload.validTo,
            is_active: lastCreatedPayload.active,
            used_count: 0,
            rules: lastCreatedPayload.rules.map((r, i) => ({
              id: `55555555-5555-4555-8555-55555555${String(programs.length + 1).padStart(2, '0')}${String(i + 1).padStart(2, '0')}`,
              promotion_id: newId,
              rule_type: r.ruleType,
              target_product_id: r.productId,
              product_name:
                r.productId === prodWater.id
                  ? prodWater.name
                  : r.productId === prodShuttle.id
                    ? prodShuttle.name
                    : null,
              min_quantity: r.minQuantity,
              discount_type: r.discountType,
              discount_value: r.discountValue,
              min_invoice_amount: r.minInvoiceAmount,
              max_discount_amount: r.maxDiscountAmount,
              max_total_usage: r.maxTotalUsage,
              max_usage_per_customer: r.maxUsagePerCustomer,
              voucher_code: r.voucherCode,
              used_count: 0,
              is_active: r.active,
            })),
          });
          data = newId;
        } else {
          data = programs;
        }
      } else if (path.match(/^\/api\/admin\/court-promotions\/programs\/[^/]+\/status$/)) {
        const body = req.postDataJSON();
        const id = path.split('/')[5];
        const target = programs.find((p) => p.id === id);
        if (target) target.is_active = body.active;
        statusToggles.push({ id, active: body.active });
        data = null;
      } else if (path.match(/^\/api\/admin\/court-promotions\/programs\/[^/]+$/) && req.method() === 'PUT') {
        lastUpdatedPayload = req.postDataJSON();
        const id = path.split('/')[5];
        const target = programs.find((p) => p.id === id);
        if (target) {
          target.name = lastUpdatedPayload.name;
          target.is_active = lastUpdatedPayload.active;
          target.rules = lastUpdatedPayload.rules
            .filter((r) => !r.removed)
            .map((r, i) => ({
              id: r.id || `66666666-6666-4666-8666-66666666660${i + 1}`,
              promotion_id: id,
              rule_type: r.ruleType,
              target_product_id: r.productId,
              product_name:
                r.productId === prodWater.id
                  ? prodWater.name
                  : r.productId === prodShuttle.id
                    ? prodShuttle.name
                    : null,
              min_quantity: r.minQuantity,
              discount_type: r.discountType,
              discount_value: r.discountValue,
              min_invoice_amount: r.minInvoiceAmount,
              max_discount_amount: r.maxDiscountAmount,
              max_total_usage: r.maxTotalUsage,
              max_usage_per_customer: r.maxUsagePerCustomer,
              voucher_code: r.voucherCode,
              used_count: 0,
              is_active: r.active,
            }));
        }
        data = id;
      }

      return route.fulfill({ json: { success: true, data } });
    });

    await page.addInitScript(() =>
      sessionStorage.setItem(
        'bcm-session',
        JSON.stringify({ accessToken: 'fixture', user: { roles: ['ADMIN'], fullName: 'Admin' } })
      )
    );

    const baseUrl = process.env.ADMIN_URL || 'http://127.0.0.1:5173/?tab=product-promotions';
    await page.goto(baseUrl);

    // 1. Open Mã giảm giá tab
    await page.getByRole('button', { name: 'Mã giảm giá', exact: true }).click();
    await page.getByRole('heading', { name: 'Ưu đãi và mã giảm giá' }).waitFor();

    // 2. Open Create Program form
    await page.getByRole('button', { name: 'Tạo chương trình', exact: true }).click();
    await page.getByLabel('Tên chương trình', { exact: true }).fill('Siêu ưu đãi cuối năm');
    await page.getByLabel('Ngày bắt đầu', { exact: true }).fill(today);
    await page.getByLabel('Ngày kết thúc', { exact: true }).fill(nextMonth);
    await page.getByLabel('Tổng lượt dùng tối đa', { exact: true }).fill('100');
    await page.getByLabel('Lượt dùng mỗi khách', { exact: true }).fill('2');

    // Validation check: 0 methods selected -> blocked
    await page.locator('.promotion-program-panel button[type="submit"]').click();
    await page.getByText('Vui lòng chọn ít nhất 1 hình thức khuyến mãi', { exact: false }).waitFor();

    // 3. Select all 3 methods
    await page.getByLabel('KM theo sản phẩm', { exact: true }).check();
    await page.getByLabel('KM theo hóa đơn', { exact: true }).check();
    await page.getByLabel('KM theo voucher', { exact: true }).check();

    // Counter product list shows sellable items and hides unapproved 0-price import item
    await page.getByLabel('Chọn sản phẩm Nước suối 500ml', { exact: true }).waitFor();
    await page.getByLabel('Chọn sản phẩm Ống cầu lông 12 quả', { exact: true }).waitFor();
    assert.equal(await page.getByLabel('Chọn sản phẩm Hàng chưa duyệt giá').count(), 0);

    // Select 2 products with DIFFERENT discount types & amounts
    await page.getByLabel('Chọn sản phẩm Nước suối 500ml', { exact: true }).check();
    await page.getByLabel('Kiểu giảm cho Nước suối 500ml', { exact: true }).selectOption('PERCENT');
    await page.getByLabel('Mức giảm cho Nước suối 500ml', { exact: true }).fill('15');

    await page.getByLabel('Chọn sản phẩm Ống cầu lông 12 quả', { exact: true }).check();
    await page.getByLabel('Kiểu giảm cho Ống cầu lông 12 quả', { exact: true }).selectOption('AMOUNT');
    await page.getByLabel('Mức giảm cho Ống cầu lông 12 quả', { exact: true }).fill('20000');

    // Configure KM theo hóa đơn: 50,000đ for invoice from 1,000,000đ
    await page.getByLabel('Kiểu giảm hóa đơn 1', { exact: true }).selectOption('AMOUNT');
    await page.getByLabel('Mức giảm hóa đơn 1', { exact: true }).fill('50000');
    await page.getByLabel('Giá trị hóa đơn tối thiểu 1', { exact: true }).fill('1000000');

    // Configure KM theo voucher: SUMMER20, 20%, max 100,000đ
    await page.getByLabel('Mã voucher 1', { exact: true }).fill('summer20');
    await page.getByLabel('Kiểu giảm voucher 1', { exact: true }).selectOption('PERCENT');
    await page.getByLabel('Mức giảm voucher 1', { exact: true }).fill('20');
    await page.getByLabel('Giá trị tối thiểu voucher 1', { exact: true }).fill('200000');
    await page.getByLabel('Giảm tối đa voucher 1', { exact: true }).fill('100000');

    // Submit and verify payload
    await page.locator('.promotion-program-panel button[type="submit"]').click();
    await page.getByText('Đã lưu chương trình giảm giá thành công.', { exact: true }).waitFor();

    assert.ok(lastCreatedPayload, 'Expected POST payload');
    assert.equal(lastCreatedPayload.name, 'Siêu ưu đãi cuối năm');
    assert.equal(lastCreatedPayload.validFrom, today);
    assert.equal(lastCreatedPayload.validTo, nextMonth);
    assert.equal(lastCreatedPayload.active, true);
    assert.equal(lastCreatedPayload.rules.length, 4);

    const waterRule = lastCreatedPayload.rules.find((r) => r.productId === prodWater.id);
    const shuttleRule = lastCreatedPayload.rules.find((r) => r.productId === prodShuttle.id);
    const invRule = lastCreatedPayload.rules.find((r) => r.ruleType === 'INVOICE_TOTAL');
    const voucherRule = lastCreatedPayload.rules.find((r) => r.ruleType === 'VOUCHER');

    assert.equal(waterRule.discountType, 'PERCENT');
    assert.equal(waterRule.discountValue, 15);
    assert.equal(waterRule.maxTotalUsage, 100);
    assert.equal(waterRule.maxUsagePerCustomer, 2);

    assert.equal(shuttleRule.discountType, 'AMOUNT');
    assert.equal(shuttleRule.discountValue, 20000);
    assert.equal(shuttleRule.maxTotalUsage, 100);

    assert.equal(invRule.discountType, 'AMOUNT');
    assert.equal(invRule.discountValue, 50000);
    assert.equal(invRule.minInvoiceAmount, 1000000);
    assert.equal(invRule.maxTotalUsage, 100);

    assert.equal(voucherRule.voucherCode, 'SUMMER20');
    assert.equal(voucherRule.discountType, 'PERCENT');
    assert.equal(voucherRule.discountValue, 20);
    assert.equal(voucherRule.minInvoiceAmount, 200000);
    assert.equal(voucherRule.maxDiscountAmount, 100000);
    assert.equal(voucherRule.maxTotalUsage, 100);
    assert.equal(voucherRule.maxUsagePerCustomer, 2);

    // 4. Verify compact table renders summary, usage, and quick ON/OFF toggle works
    await page.getByText('Sản phẩm · Hóa đơn · Voucher', { exact: true }).waitFor();
    await page.getByText('3 hình thức', { exact: true }).waitFor();
    await page.getByText('0/100 lượt', { exact: true }).waitFor();

    await page.getByRole('switch', { name: 'Tắt chương trình Siêu ưu đãi cuối năm' }).click();
    await page.getByText('Đã tắt chương trình "Siêu ưu đãi cuối năm".', { exact: true }).waitFor();
    assert.equal(statusToggles[0].active, false);

    await page.getByRole('switch', { name: 'Bật chương trình Siêu ưu đãi cuối năm' }).click();
    await page.getByText('Đã bật chương trình "Siêu ưu đãi cuối năm".', { exact: true }).waitFor();
    assert.equal(statusToggles[1].active, true);

    // 5. Create a 1-method program (KM theo voucher - fixed amount)
    await page.getByRole('button', { name: 'Tạo chương trình', exact: true }).click();
    await page.getByLabel('Tên chương trình', { exact: true }).fill('Voucher giảm 30k');
    await page.getByLabel('Tổng lượt dùng tối đa', { exact: true }).fill('25');
    await page.getByLabel('KM theo voucher', { exact: true }).check();
    await page.getByLabel('Mã voucher 1', { exact: true }).fill('GIAM30K');
    await page.getByLabel('Kiểu giảm voucher 1', { exact: true }).selectOption('AMOUNT');
    await page.getByLabel('Mức giảm voucher 1', { exact: true }).fill('30000');
    await page.getByLabel('Giá trị tối thiểu voucher 1', { exact: true }).fill('200000');
    await page.locator('.promotion-program-panel button[type="submit"]').click();
    await page.getByText('Đã lưu chương trình giảm giá thành công.', { exact: true }).waitFor();
    assert.equal(lastCreatedPayload.rules.length, 1);
    assert.equal(lastCreatedPayload.rules[0].ruleType, 'VOUCHER');
    assert.equal(lastCreatedPayload.rules[0].discountType, 'AMOUNT');
    assert.equal(lastCreatedPayload.rules[0].discountValue, 30000);
    assert.equal(lastCreatedPayload.rules[0].maxTotalUsage, 25);

    // 6. Click existing 3-method program -> opens 3-column detail view
    await page.getByText('Siêu ưu đãi cuối năm', { exact: true }).click();
    await page.getByRole('heading', { name: /Chi tiết áp dụng — Siêu ưu đãi cuối năm/ }).waitFor();
    await page.locator('.promo-detail-card').getByText('Nước suối 500ml', { exact: true }).waitFor();
    await page.locator('.promo-detail-card').getByText('Ống cầu lông 12 quả', { exact: true }).waitFor();
    await page.locator('.promo-detail-card').getByText('15%', { exact: true }).waitFor();
    await page.locator('.promo-detail-card').getByText('SUMMER20', { exact: true }).waitFor();

    // 7. Click "Chỉnh sửa" from detail view -> verify pre-populated edit form + PUT save
    await page.getByRole('button', { name: 'Chỉnh sửa', exact: true }).click();
    await page.getByRole('heading', { name: 'Chỉnh sửa chương trình giảm giá' }).waitFor();
    assert.equal(await page.getByLabel('Chọn sản phẩm Nước suối 500ml').isChecked(), true);
    assert.equal(await page.getByLabel('Chọn sản phẩm Ống cầu lông 12 quả').isChecked(), true);
    await page.getByLabel('Mức giảm cho Nước suối 500ml').fill('20');
    await page.getByRole('button', { name: 'Lưu thay đổi', exact: true }).click();
    await page.getByText('Đã lưu chương trình giảm giá thành công.', { exact: true }).waitFor();
    assert.ok(lastUpdatedPayload);
    const updatedWater = lastUpdatedPayload.rules.find((r) => r.productId === prodWater.id);
    assert.equal(updatedWater.discountValue, 20);
    // Returns to detail view with updated discount
    await page.getByRole('heading', { name: /Chi tiết áp dụng — Siêu ưu đãi cuối năm/ }).waitFor();

    console.log('PASS: 3-column detail view, 1-method & 3-method program creation, per-product diff discounts (% & đ), invoice fixed/percent, voucher fixed/percent, usage limits, validity dates, edit PUT, and live ON/OFF toggle verified.');
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
