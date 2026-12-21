import React, { useMemo, useState } from 'react';

export const ruleLabels = {
  PRODUCT: 'KM theo sản phẩm',
  INVOICE_TOTAL: 'KM theo hóa đơn',
  VOUCHER: 'KM theo voucher',
};

export const shortRuleLabels = {
  PRODUCT: 'Sản phẩm',
  INVOICE_TOTAL: 'Hóa đơn',
  VOUCHER: 'Voucher',
};

export const methodDescriptions = {
  PRODUCT: 'Chọn các sản phẩm đang bán tại quầy và đặt mức giảm riêng cho từng sản phẩm (% hoặc đ).',
  INVOICE_TOTAL: 'Tự động giảm cố định (đ) hoặc theo % khi hóa đơn đạt giá trị tối thiểu.',
  VOUCHER: 'Tạo mã voucher giảm giá cố định (đ) hoặc theo % để áp dụng cho chương trình.',
};

const money = (n) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(Number(n) || 0);

export const newRule = (type, overrides = {}) => ({
  _key: crypto.randomUUID(),
  id: null,
  ruleType: type,
  productId: '',
  productName: '',
  minQuantity: 1,
  discountType: type === 'INVOICE_TOTAL' ? 'AMOUNT' : 'PERCENT',
  discountValue: type === 'INVOICE_TOTAL' ? 50000 : 10,
  minInvoiceAmount: type === 'INVOICE_TOTAL' ? 1000000 : 0,
  maxDiscountAmount: '',
  maxTotalUsage: '',
  maxUsagePerCustomer: '',
  voucherCode: '',
  usedCount: 0,
  active: true,
  removed: false,
  ...overrides,
});

function generateVoucherCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let suffix = '';
  for (let i = 0; i < 6; i++) {
    suffix += chars[Math.floor(Math.random() * chars.length)];
  }
  return `KM${suffix}`;
}

function previewProductPrice(price, discountType, discountValue) {
  const p = Number(price) || 0;
  const v = Number(discountValue) || 0;
  if (p <= 0 || v <= 0) return null;
  if (discountType === 'AMOUNT') {
    const off = Math.min(p, v);
    return { finalPrice: Math.max(0, p - off), label: `−${money(off)}` };
  }
  const pct = Math.min(100, v);
  const off = Math.round((p * pct) / 100);
  return { finalPrice: Math.max(0, p - off), label: `−${pct}%` };
}

function summarizeInvoiceOrVoucher(r) {
  const val = Number(r.discountValue) || 0;
  const minAmt = Number(r.minInvoiceAmount) || 0;
  const maxAmt = r.maxDiscountAmount !== '' && r.maxDiscountAmount != null ? Number(r.maxDiscountAmount) : null;
  const discountText =
    r.discountType === 'PERCENT'
      ? `Giảm ${val}%${maxAmt ? ` (tối đa ${money(maxAmt)})` : ''}`
      : `Giảm ${money(val)}`;
  const minText = minAmt > 0 ? `cho hóa đơn từ ${money(minAmt)}` : 'cho mọi hóa đơn';
  return `${discountText} ${minText}`;
}

export function ProductPickerSection({ products = [], rules = [], onToggleProduct, onRuleChange, onBulkToggle, disabled }) {
  const [search, setSearch] = useState('');
  const activeRules = useMemo(() => rules.filter((r) => !r.removed && r.ruleType === 'PRODUCT'), [rules]);

  const ruleMap = useMemo(() => {
    const map = new Map();
    for (const r of activeRules) {
      if (!map.has(r.productId)) map.set(r.productId, []);
      map.get(r.productId).push(r);
    }
    return map;
  }, [activeRules]);

  // Combine counter products + any legacy/archived product already referenced by an existing rule
  const catalog = useMemo(() => {
    const known = new Set(products.map((p) => p.id));
    const extras = [];
    for (const r of activeRules) {
      if (r.productId && !known.has(r.productId)) {
        known.add(r.productId);
        extras.push({
          id: r.productId,
          name: r.productName || 'Sản phẩm đã ngừng bán',
          price: 0,
          unit: '',
          type: 'GOODS',
          archived: true,
        });
      }
    }
    return [...products, ...extras];
  }, [products, activeRules]);

  const filtered = useMemo(() => {
    const q = search.trim().toLocaleLowerCase('vi');
    if (!q) return catalog;
    return catalog.filter((p) => (p.name || '').toLocaleLowerCase('vi').includes(q));
  }, [catalog, search]);

  const selectedCount = ruleMap.size;

  return (
    <section className="promo-method-box" aria-label="Cấu hình khuyến mãi theo sản phẩm">
      <div className="promo-method-box-head">
        <div>
          <h4>KM theo sản phẩm tại quầy</h4>
          <p className="muted">
            Chọn từng sản phẩm và đặt mức giảm riêng (có thể khác nhau giữa các sản phẩm).
          </p>
        </div>
        <span className="badge AVAILABLE">
          Đã chọn {selectedCount}/{catalog.length} SP
        </span>
      </div>

      <div className="promo-product-toolbar">
        <input
          type="search"
          aria-label="Tìm sản phẩm trong quầy"
          placeholder="Tìm sản phẩm trong quầy…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        {!disabled && filtered.length > 0 && (
          <div className="promo-product-bulk">
            <button
              type="button"
              className="secondary"
              onClick={() => onBulkToggle(filtered.filter((p) => !p.archived).map((p) => p.id), true)}
            >
              Chọn tất cả
            </button>
            <button
              type="button"
              className="secondary"
              onClick={() => onBulkToggle(filtered.map((p) => p.id), false)}
            >
              Bỏ chọn
            </button>
          </div>
        )}
      </div>

      {catalog.length === 0 ? (
        <p className="empty">Chưa có sản phẩm nào đang bán tại quầy.</p>
      ) : filtered.length === 0 ? (
        <p className="empty">Không tìm thấy sản phẩm phù hợp.</p>
      ) : (
        <div className="promo-product-list">
          {filtered.map((product) => {
            const productRules = ruleMap.get(product.id) || [];
            const selected = productRules.length > 0;
            return (
              <div
                key={product.id}
                className={`promo-product-item${selected ? ' selected' : ''}`}
              >
                <label className="promo-product-row">
                  <input
                    type="checkbox"
                    aria-label={`Chọn sản phẩm ${product.name}`}
                    checked={selected}
                    disabled={disabled}
                    onChange={() => onToggleProduct(product)}
                  />
                  <div className="promo-product-info">
                    <strong>{product.name}</strong>
                    <small className="muted">
                      {product.archived
                        ? 'Sản phẩm đã ngừng bán'
                        : `${product.type === 'SERVICE' ? 'Dịch vụ' : 'Hàng hóa'} · Giá quầy: ${money(product.price)}${product.unit ? ' / ' + product.unit : ''}${product.type === 'GOODS' ? ` · Tồn: ${product.stockQuantity ?? 0}` : ''}`}
                    </small>
                  </div>
                </label>

                {selected && (
                  <div className="promo-product-rules">
                    {productRules.map((r) => {
                      const preview = previewProductPrice(product.price, r.discountType, r.discountValue);
                      const exceedsPrice =
                        r.discountType === 'AMOUNT' &&
                        !product.archived &&
                        Number(product.price) > 0 &&
                        Number(r.discountValue) > Number(product.price);
                      return (
                        <div key={r._key} className="promo-product-rule-editor">
                          <div className="promo-product-inputs">
                            <label className="field">
                              Kiểu giảm
                              <select
                                aria-label={`Kiểu giảm cho ${product.name}`}
                                disabled={disabled}
                                value={r.discountType}
                                onChange={(e) => {
                                  const nextType = e.target.value;
                                  onRuleChange(r._key, 'discountType', nextType);
                                  if (nextType === 'PERCENT' && Number(r.discountValue) > 100) {
                                    onRuleChange(r._key, 'discountValue', 10);
                                  }
                                }}
                              >
                                <option value="PERCENT">Phần trăm (%)</option>
                                <option value="AMOUNT">Số tiền (đ / SP)</option>
                              </select>
                            </label>
                            <label className="field">
                              {r.discountType === 'PERCENT' ? 'Mức giảm (%)' : 'Mức giảm (đ)'}
                              <input
                                aria-label={`Mức giảm cho ${product.name}`}
                                type="number"
                                required
                                disabled={disabled}
                                min={r.discountType === 'PERCENT' ? 0.01 : 1}
                                max={r.discountType === 'PERCENT' ? 100 : 99999999.99}
                                step={r.discountType === 'PERCENT' ? '0.01' : '1'}
                                value={r.discountValue}
                                onChange={(e) => onRuleChange(r._key, 'discountValue', e.target.value)}
                              />
                            </label>
                            <label className="field">
                              SL tối thiểu
                              <input
                                aria-label={`Số lượng tối thiểu cho ${product.name}`}
                                type="number"
                                required
                                disabled={disabled}
                                min={1}
                                max={2147483647}
                                step={1}
                                value={r.minQuantity}
                                onChange={(e) => onRuleChange(r._key, 'minQuantity', e.target.value)}
                              />
                            </label>
                          </div>
                          <div className="promo-product-meta">
                            {preview && !product.archived && (
                              <span className="promo-preview-pill">
                                Giá sau giảm: <strong>{money(preview.finalPrice)}</strong> ({preview.label})
                              </span>
                            )}
                            {r.id && (
                              <span className="muted">Đã dùng: {r.usedCount ?? 0} lượt</span>
                            )}
                            {!disabled && r.id && (
                              <button
                                type="button"
                                className="secondary promo-mini-btn"
                                onClick={() => onRuleChange(r._key, 'active', !r.active)}
                              >
                                {r.active ? 'Đang bật · Tắt SP' : 'Đang tắt · Bật SP'}
                              </button>
                            )}
                          </div>
                          {exceedsPrice && (
                            <small className="invalid">
                              Mức giảm vượt giá quầy ({money(product.price)}); khi bán sẽ giảm tối đa bằng giá bán.
                            </small>
                          )}
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}

export function InvoiceRulesSection({ rules = [], onRuleChange, onAdd, onRemove, disabled }) {
  const activeRules = rules.filter((r) => !r.removed && r.ruleType === 'INVOICE_TOTAL');

  return (
    <section className="promo-method-box" aria-label="Cấu hình khuyến mãi theo hóa đơn">
      <div className="promo-method-box-head">
        <div>
          <h4>KM theo hóa đơn</h4>
          <p className="muted">
            Ví dụ: giảm 50.000 ₫ cho hóa đơn từ 1.000.000 ₫ hoặc giảm theo % giá trị hóa đơn.
          </p>
        </div>
        {!disabled && (
          <button type="button" className="secondary" onClick={onAdd}>
            + Thêm mốc hóa đơn
          </button>
        )}
      </div>

      <div className="promo-card-list">
        {activeRules.map((r, idx) => {
          const invalidFixed =
            r.discountType === 'AMOUNT' &&
            Number(r.discountValue) > 0 &&
            Number(r.minInvoiceAmount || 0) <= Number(r.discountValue);

          return (
            <div key={r._key} className="promo-rule-card">
              <div className="promo-rule-card-head">
                <div>
                  <strong>Mốc hóa đơn #{idx + 1}</strong>
                  <span className="promo-preview-pill">{summarizeInvoiceOrVoucher(r)}</span>
                </div>
                <div className="promo-rule-card-actions">
                  {r.id && <small className="muted">Đã dùng: {r.usedCount ?? 0}</small>}
                  {!disabled && (
                    <>
                      <button
                        type="button"
                        className="secondary promo-mini-btn"
                        onClick={() => onRuleChange(r._key, 'active', !r.active)}
                      >
                        {r.active ? 'Đang bật' : 'Đang tắt'}
                      </button>
                      {activeRules.length > 1 && (
                        <button
                          type="button"
                          className="secondary danger promo-mini-btn"
                          onClick={() => onRemove(r)}
                        >
                          Xóa
                        </button>
                      )}
                    </>
                  )}
                </div>
              </div>

              <div className="form-grid promotion-rule-fields">
                <label className="field">
                  Kiểu giảm giá
                  <select
                    aria-label={`Kiểu giảm hóa đơn ${idx + 1}`}
                    disabled={disabled}
                    value={r.discountType}
                    onChange={(e) => {
                      const nextType = e.target.value;
                      onRuleChange(r._key, 'discountType', nextType);
                      if (nextType === 'PERCENT' && Number(r.discountValue) >= 100) {
                        onRuleChange(r._key, 'discountValue', 10);
                      }
                    }}
                  >
                    <option value="AMOUNT">Số tiền cố định (đ)</option>
                    <option value="PERCENT">Phần trăm hóa đơn (%)</option>
                  </select>
                </label>

                <label className="field">
                  {r.discountType === 'PERCENT' ? 'Mức giảm (%)' : 'Mức giảm cố định (đ)'}
                  <input
                    aria-label={`Mức giảm hóa đơn ${idx + 1}`}
                    type="number"
                    required
                    disabled={disabled}
                    min={0.01}
                    max={r.discountType === 'PERCENT' ? 99.99 : 99999999.99}
                    step={r.discountType === 'PERCENT' ? '0.01' : '1'}
                    value={r.discountValue}
                    onChange={(e) => onRuleChange(r._key, 'discountValue', e.target.value)}
                  />
                </label>

                <label className="field">
                  Giá trị hóa đơn tối thiểu (đ)
                  <input
                    aria-label={`Giá trị hóa đơn tối thiểu ${idx + 1}`}
                    type="number"
                    required
                    disabled={disabled}
                    min={0}
                    max={99999999.99}
                    step="1"
                    value={r.minInvoiceAmount}
                    onChange={(e) => onRuleChange(r._key, 'minInvoiceAmount', e.target.value)}
                  />
                </label>

                {r.discountType === 'PERCENT' && (
                  <label className="field">
                    Giảm tối đa (đ)
                    <input
                      aria-label={`Giảm tối đa hóa đơn ${idx + 1}`}
                      type="number"
                      disabled={disabled}
                      min={0.01}
                      max={99999999.99}
                      step="1"
                      placeholder="Không giới hạn"
                      value={r.maxDiscountAmount}
                      onChange={(e) => onRuleChange(r._key, 'maxDiscountAmount', e.target.value)}
                    />
                  </label>
                )}
              </div>

              {invalidFixed && (
                <small className="invalid promo-rule-warn">
                  Giá trị hóa đơn tối thiểu phải lớn hơn mức giảm cố định ({money(r.discountValue)}).
                </small>
              )}
            </div>
          );
        })}
      </div>
    </section>
  );
}

export function VoucherRulesSection({ rules = [], onRuleChange, onAdd, onRemove, disabled }) {
  const activeRules = rules.filter((r) => !r.removed && r.ruleType === 'VOUCHER');

  return (
    <section className="promo-method-box" aria-label="Cấu hình khuyến mãi theo voucher">
      <div className="promo-method-box-head">
        <div>
          <h4>KM theo voucher</h4>
          <p className="muted">
            Tạo mã voucher giảm số tiền cố định (đ) hoặc theo % để khách hoặc thu ngân nhập khi thanh toán.
          </p>
        </div>
        {!disabled && (
          <button type="button" className="secondary" onClick={onAdd}>
            + Thêm mã voucher
          </button>
        )}
      </div>

      <div className="promo-card-list">
        {activeRules.map((r, idx) => {
          const invalidFixed =
            r.discountType === 'AMOUNT' &&
            Number(r.discountValue) > 0 &&
            Number(r.minInvoiceAmount || 0) <= Number(r.discountValue);
          const isSystem = r.voucherCode === 'NEWMEMBER' || r.voucherCode === 'KMKH10';

          return (
            <div key={r._key} className="promo-rule-card">
              <div className="promo-rule-card-head">
                <div>
                  <strong>{r.voucherCode || `Voucher #${idx + 1}`}</strong>
                  <span className="promo-preview-pill">{summarizeInvoiceOrVoucher(r)}</span>
                </div>
                <div className="promo-rule-card-actions">
                  {r.id && <small className="muted">Đã dùng: {r.usedCount ?? 0}</small>}
                  {!disabled && (
                    <>
                      <button
                        type="button"
                        className="secondary promo-mini-btn"
                        onClick={() => onRuleChange(r._key, 'active', !r.active)}
                      >
                        {r.active ? 'Đang bật' : 'Đang tắt'}
                      </button>
                      {activeRules.length > 1 && (
                        <button
                          type="button"
                          className="secondary danger promo-mini-btn"
                          onClick={() => onRemove(r)}
                        >
                          Xóa
                        </button>
                      )}
                    </>
                  )}
                </div>
              </div>

              <div className="form-grid promotion-rule-fields">
                <label className="field">
                  Mã voucher
                  <div className="promo-code-input-wrap">
                    <input
                      aria-label={`Mã voucher ${idx + 1}`}
                      required
                      disabled={disabled || !!r.id}
                      pattern="[A-Za-z0-9_-]{2,50}"
                      maxLength={50}
                      placeholder="VD: GIAM50K"
                      value={r.voucherCode}
                      onChange={(e) =>
                        onRuleChange(r._key, 'voucherCode', e.target.value.toUpperCase().replace(/[^A-Z0-9_-]/g, ''))
                      }
                    />
                    {!disabled && !r.id && (
                      <button
                        type="button"
                        className="secondary promo-mini-btn"
                        onClick={() => onRuleChange(r._key, 'voucherCode', generateVoucherCode())}
                      >
                        Tạo mã
                      </button>
                    )}
                  </div>
                </label>

                <label className="field">
                  Kiểu giảm giá
                  <select
                    aria-label={`Kiểu giảm voucher ${idx + 1}`}
                    disabled={disabled || isSystem}
                    value={r.discountType}
                    onChange={(e) => {
                      const nextType = e.target.value;
                      onRuleChange(r._key, 'discountType', nextType);
                      if (nextType === 'PERCENT' && Number(r.discountValue) >= 100) {
                        onRuleChange(r._key, 'discountValue', 10);
                      } else if (nextType === 'AMOUNT' && Number(r.minInvoiceAmount || 0) <= Number(r.discountValue || 0)) {
                        const suggested = Math.max(100000, (Number(r.discountValue) || 10000) * 2);
                        onRuleChange(r._key, 'minInvoiceAmount', suggested);
                      }
                    }}
                  >
                    <option value="PERCENT">Phần trăm (%)</option>
                    <option value="AMOUNT">Số tiền cố định (đ)</option>
                  </select>
                </label>

                <label className="field">
                  {r.discountType === 'PERCENT' ? 'Mức giảm (%)' : 'Mức giảm cố định (đ)'}
                  <input
                    aria-label={`Mức giảm voucher ${idx + 1}`}
                    type="number"
                    required
                    disabled={disabled}
                    min={0.01}
                    max={r.discountType === 'PERCENT' ? 99.99 : 99999999.99}
                    step={r.discountType === 'PERCENT' ? '0.01' : '1'}
                    value={r.discountValue}
                    onChange={(e) => onRuleChange(r._key, 'discountValue', e.target.value)}
                  />
                </label>

                <label className="field">
                  Giá trị đơn tối thiểu (đ)
                  <input
                    aria-label={`Giá trị tối thiểu voucher ${idx + 1}`}
                    type="number"
                    required
                    disabled={disabled}
                    min={0}
                    max={99999999.99}
                    step="1"
                    value={r.minInvoiceAmount}
                    onChange={(e) => onRuleChange(r._key, 'minInvoiceAmount', e.target.value)}
                  />
                </label>

                {r.discountType === 'PERCENT' && (
                  <label className="field">
                    Giảm tối đa (đ)
                    <input
                      aria-label={`Giảm tối đa voucher ${idx + 1}`}
                      type="number"
                      disabled={disabled}
                      min={0.01}
                      max={99999999.99}
                      step="1"
                      placeholder="Không giới hạn"
                      value={r.maxDiscountAmount}
                      onChange={(e) => onRuleChange(r._key, 'maxDiscountAmount', e.target.value)}
                    />
                  </label>
                )}

                <label className="field">
                  Điều kiện khách hàng
                  <input
                    aria-label={`Điều kiện khách hàng voucher ${idx + 1}`}
                    readOnly
                    value={
                      r.voucherCode === 'NEWMEMBER'
                        ? 'Khách hàng mới (tối đa 1 lượt/khách)'
                        : r.voucherCode === 'KMKH10'
                          ? 'Khách hàng thân thiết'
                          : 'Tất cả khách hàng'
                    }
                  />
                </label>
              </div>

              {invalidFixed && (
                <small className="invalid promo-rule-warn">
                  Giá trị đơn tối thiểu phải lớn hơn mức giảm cố định ({money(r.discountValue)}).
                </small>
              )}
            </div>
          );
        })}
      </div>
    </section>
  );
}

// Keep default export for backward compatibility if imported directly
export default ProductPickerSection;
