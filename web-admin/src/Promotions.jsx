import React, { useEffect, useMemo, useRef, useState } from 'react';
import { InlinePanel, MainSubArea, rowProps } from './MainSub.jsx';
import {
  InvoiceRulesSection,
  ProductPickerSection,
  VoucherRulesSection,
  methodDescriptions,
  newRule,
  ruleLabels,
  shortRuleLabels,
} from './ProductPromotions.jsx';

const endpoint = '/admin/court-promotions/programs';
const METHOD_ORDER = ['PRODUCT', 'INVOICE_TOTAL', 'VOUCHER'];
const today = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());

const statusLabels = {
  ACTIVE: 'Đã bật',
  OFF: 'Đã tắt',
  FUTURE: 'Chưa bắt đầu',
  EXPIRED: 'Hết hạn',
};

const filterStatusLabels = {
  ACTIVE: 'Đang áp dụng',
  OFF: 'Đã tắt',
  FUTURE: 'Chưa bắt đầu',
  EXPIRED: 'Hết hạn',
};

const programState = (p) =>
  !p.is_active
    ? 'OFF'
    : p.valid_from > today()
      ? 'FUTURE'
      : p.valid_to && p.valid_to < today()
        ? 'EXPIRED'
        : 'ACTIVE';

const money = (n) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(Number(n) || 0);

const formatPercent = (val) => {
  const num = Number(val);
  if (!Number.isFinite(num)) return '0%';
  return `${Number.isInteger(num) ? num : Number(num.toFixed(2))}%`;
};

const formatDiscountValue = (discountType, discountValue) =>
  discountType === 'PERCENT' ? formatPercent(discountValue) : money(discountValue);

const formatDateShort = (iso) => {
  if (!iso) return 'Không giới hạn';
  const parts = String(iso).split('-');
  return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0].slice(-2)}` : iso;
};

const formatDateFull = (iso) => {
  if (!iso) return 'Không giới hạn';
  const parts = String(iso).split('-');
  return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : iso;
};

const blankForm = () => ({
  id: null,
  name: '',
  description: '',
  validFrom: today(),
  validTo: '',
  active: true,
  maxTotalUsage: '',
  maxUsagePerCustomer: '',
  methods: { PRODUCT: false, INVOICE_TOTAL: false, VOUCHER: false },
  rules: [],
});

function readProgram(p) {
  const rules = (p.rules || []).map((r) => ({
    id: r.id,
    _key: r.id,
    ruleType: r.rule_type,
    productId: r.target_product_id || '',
    productName: r.product_name || '',
    minQuantity: r.min_quantity ?? 1,
    discountType: r.discount_type || 'PERCENT',
    discountValue: r.discount_value,
    minInvoiceAmount: r.min_invoice_amount ?? 0,
    maxDiscountAmount: r.max_discount_amount ?? '',
    maxTotalUsage: r.max_total_usage ?? '',
    maxUsagePerCustomer: r.max_usage_per_customer ?? '',
    voucherCode: r.voucher_code || '',
    usedCount: Number(r.used_count || 0),
    active: r.is_active !== false,
    removed: false,
  }));

  const firstMaxTotal = rules.find((r) => r.maxTotalUsage !== '' && r.maxTotalUsage != null)?.maxTotalUsage ?? '';
  const firstMaxPerCust =
    rules.find((r) => r.maxUsagePerCustomer !== '' && r.maxUsagePerCustomer != null)?.maxUsagePerCustomer ?? '';

  return {
    id: p.id,
    name: p.name || '',
    description: p.description || '',
    validFrom: p.valid_from || today(),
    validTo: p.valid_to || '',
    active: !!p.is_active,
    maxTotalUsage: firstMaxTotal,
    maxUsagePerCustomer: firstMaxPerCust,
    methods: {
      PRODUCT: rules.some((r) => r.ruleType === 'PRODUCT'),
      INVOICE_TOTAL: rules.some((r) => r.ruleType === 'INVOICE_TOTAL'),
      VOUCHER: rules.some((r) => r.ruleType === 'VOUCHER'),
    },
    rules,
  };
}

function programUsageSummary(p) {
  const rules = p.rules || [];
  const used = Number(p.used_count ?? rules.reduce((s, r) => s + Number(r.used_count || 0), 0));
  const limitRule = rules.find((r) => r.max_total_usage != null);
  const perCustRule = rules.find((r) => r.max_usage_per_customer != null);
  return {
    used,
    limit: limitRule ? Number(limitRule.max_total_usage) : null,
    perCustomer: perCustRule ? Number(perCustRule.max_usage_per_customer) : null,
  };
}

function programCodeBadge(p) {
  if (p.code && !String(p.code).startsWith('PROGRAM-')) {
    return String(p.code).toUpperCase();
  }
  const voucherCodes = (p.rules || [])
    .filter((r) => r.rule_type === 'VOUCHER' && r.voucher_code)
    .map((r) => r.voucher_code);
  if (voucherCodes.length === 1) {
    return voucherCodes[0];
  }
  const shortId = String(p.id || '')
    .replace(/-/g, '')
    .slice(0, 6)
    .toUpperCase();
  return shortId ? `KM-${shortId}` : 'KHUYẾN MÃI';
}

function programMethodsSubtitle(p) {
  const rules = p.rules || [];
  const hasProduct = rules.some((r) => r.rule_type === 'PRODUCT');
  const hasInvoice = rules.some((r) => r.rule_type === 'INVOICE_TOTAL');
  const hasVoucher = rules.some((r) => r.rule_type === 'VOUCHER');
  const types = [];
  if (hasProduct) types.push('PRODUCT');
  if (hasInvoice) types.push('INVOICE_TOTAL');
  if (hasVoucher) types.push('VOUCHER');

  if (types.length === 0) return 'Chưa có quy tắc';
  if (types.length === 1) {
    if (types[0] === 'PRODUCT') return 'Giảm giá sản phẩm tự động';
    if (types[0] === 'INVOICE_TOTAL') return 'Giảm tự động theo hóa đơn';
    return 'Mã khuyến mãi';
  }
  return types.map((t) => shortRuleLabels[t]).join(' · ');
}

function programOfferSummary(p) {
  const rules = p.rules || [];
  if (rules.length === 0) return '—';
  const distinctTypes = new Set(rules.map((r) => r.rule_type));
  if (distinctTypes.size > 1) {
    return `${distinctTypes.size} hình thức`;
  }
  const first = rules[0];
  const allSame = rules.every(
    (r) => r.discount_type === first.discount_type && Number(r.discount_value) === Number(first.discount_value)
  );
  if (allSame) {
    return formatDiscountValue(first.discount_type, first.discount_value);
  }
  if (first.rule_type === 'PRODUCT') return `${rules.length} sản phẩm`;
  if (first.rule_type === 'INVOICE_TOTAL') return `${rules.length} mức HĐ`;
  return `${rules.length} voucher`;
}

function toPayload(form) {
  const maxTotal = form.maxTotalUsage === '' || form.maxTotalUsage == null ? null : Number(form.maxTotalUsage);
  const maxPerCust =
    form.maxUsagePerCustomer === '' || form.maxUsagePerCustomer == null ? null : Number(form.maxUsagePerCustomer);

  return {
    name: form.name.trim(),
    description: form.description || '',
    validFrom: form.validFrom,
    validTo: form.validTo || null,
    active: form.active,
    rules: form.rules.map((r) => {
      const isNewMember = r.ruleType === 'VOUCHER' && r.voucherCode === 'NEWMEMBER';
      return {
        id: r.id || null,
        ruleType: r.ruleType,
        productId: r.ruleType === 'PRODUCT' ? r.productId || null : null,
        minQuantity: r.ruleType === 'PRODUCT' ? Number(r.minQuantity || 1) : 1,
        discountType: r.discountType,
        discountValue: Number(r.discountValue),
        minInvoiceAmount: r.ruleType === 'PRODUCT' ? 0 : Number(r.minInvoiceAmount || 0),
        maxDiscountAmount:
          r.ruleType === 'PRODUCT' || r.discountType !== 'PERCENT' || r.maxDiscountAmount === ''
            ? null
            : Number(r.maxDiscountAmount),
        maxTotalUsage: maxTotal,
        maxUsagePerCustomer: isNewMember ? 1 : maxPerCust,
        voucherCode: r.ruleType === 'VOUCHER' ? (r.voucherCode || '').trim().toUpperCase() : null,
        active: r.active,
        removed: !!r.removed,
      };
    }),
  };
}

function ProductIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4Z" />
      <path d="M3 6h18" />
      <path d="M16 10a4 4 0 0 1-8 0" />
    </svg>
  );
}

function ReceiptIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1Z" />
      <path d="M8 7h8" />
      <path d="M8 11h8" />
      <path d="M8 15h5" />
    </svg>
  );
}

function TicketIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M2 9a3 3 0 0 1 0 6v2a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-2a3 3 0 0 1 0-6V7a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2Z" />
      <path d="M13 5v2" />
      <path d="M13 17v2" />
      <path d="M13 11v2" />
    </svg>
  );
}

function PromotionDetailView({ program, products = [], canManage, busy, onEdit, onClose }) {
  const productMap = useMemo(() => new Map(products.map((p) => [p.id, p])), [products]);
  const rules = program.rules || [];
  const productRules = useMemo(() => rules.filter((r) => r.rule_type === 'PRODUCT'), [rules]);
  const invoiceRules = useMemo(() => rules.filter((r) => r.rule_type === 'INVOICE_TOTAL'), [rules]);
  const voucherRules = useMemo(() => rules.filter((r) => r.rule_type === 'VOUCHER'), [rules]);
  const usage = programUsageSummary(program);
  const code = programCodeBadge(program);
  const st = programState(program);

  return (
    <section className="promo-detail-view" aria-label={`Chi tiết áp dụng ${program.name}`}>
      <header className="promo-detail-header">
        <div className="promo-detail-title-wrap">
          <div className="promo-detail-title-row">
            <h2>
              Chi tiết áp dụng — <span>{program.name}</span>
            </h2>
            <span className={`promo-status-pill is-${st.toLowerCase()}`}>
              <i className="promo-status-dot" />
              {statusLabels[st]}
            </span>
          </div>
          <p className="promo-detail-meta">
            <span className="promo-detail-code">{code}</span>
            <span>
              Hiệu lực: {formatDateFull(program.valid_from)} → {formatDateFull(program.valid_to)}
            </span>
            <span>
              Lượt dùng: {usage.limit != null ? `${usage.used}/${usage.limit} lượt` : `${usage.used} lượt`}
              {usage.perCustomer != null ? ` · Tối đa ${usage.perCustomer}/khách` : ''}
            </span>
            {program.description && <span className="promo-detail-desc">{program.description}</span>}
          </p>
        </div>

        <div className="promo-detail-actions">
          {canManage && (
            <button type="button" className="secondary promo-edit-btn" disabled={busy} onClick={() => onEdit(program)}>
              Chỉnh sửa
            </button>
          )}
          <button
            type="button"
            className="promo-close-btn"
            disabled={busy}
            aria-label="Đóng chi tiết chương trình"
            onClick={onClose}
          >
            ✕
          </button>
        </div>
      </header>

      <div className="promo-detail-grid">
        {/* Card 1: KM theo sản phẩm */}
        <article className={`promo-detail-card${productRules.length === 0 ? ' is-empty-card' : ''}`}>
          <div className="promo-detail-card-head is-product">
            <span className="promo-card-icon">
              <ProductIcon />
            </span>
            <h3>KM theo sản phẩm</h3>
          </div>
          <div className="promo-detail-cols">
            <span>Sản phẩm</span>
            <span>Giảm giá</span>
          </div>
          <div className="promo-detail-rows">
            {productRules.length === 0 ? (
              <p className="promo-detail-empty">Không áp dụng</p>
            ) : (
              productRules.map((r) => {
                const product = productMap.get(r.target_product_id);
                const subParts = [];
                if (product && Number(product.price) > 0) {
                  subParts.push(`${money(product.price)}${product.unit ? '/' + product.unit : ''}`);
                }
                if (Number(r.min_quantity) > 1) {
                  subParts.push(`SL ≥ ${r.min_quantity}`);
                }
                if (r.is_active === false) {
                  subParts.push('Đã tắt');
                }
                return (
                  <div key={r.id} className={`promo-detail-row${r.is_active === false ? ' is-rule-off' : ''}`}>
                    <div className="promo-detail-item">
                      <strong>{r.product_name || product?.name || 'Sản phẩm'}</strong>
                      {subParts.length > 0 && <small>{subParts.join(' · ')}</small>}
                    </div>
                    <span className="promo-detail-discount">
                      {formatDiscountValue(r.discount_type, r.discount_value)}
                    </span>
                  </div>
                );
              })
            )}
          </div>
        </article>

        {/* Card 2: KM theo hóa đơn */}
        <article className={`promo-detail-card${invoiceRules.length === 0 ? ' is-empty-card' : ''}`}>
          <div className="promo-detail-card-head is-invoice">
            <span className="promo-card-icon">
              <ReceiptIcon />
            </span>
            <h3>KM theo hóa đơn</h3>
          </div>
          <div className="promo-detail-cols">
            <span>Mức tiền HĐ</span>
            <span>Giảm giá</span>
          </div>
          <div className="promo-detail-rows">
            {invoiceRules.length === 0 ? (
              <p className="promo-detail-empty">Không áp dụng</p>
            ) : (
              invoiceRules.map((r) => {
                const minAmt = Number(r.min_invoice_amount) || 0;
                const subParts = [];
                if (r.max_discount_amount != null && Number(r.max_discount_amount) > 0) {
                  subParts.push(`Tối đa ${money(r.max_discount_amount)}`);
                }
                if (r.is_active === false) {
                  subParts.push('Đã tắt');
                }
                return (
                  <div key={r.id} className={`promo-detail-row${r.is_active === false ? ' is-rule-off' : ''}`}>
                    <div className="promo-detail-item">
                      <strong>{minAmt > 0 ? `Từ ${money(minAmt)}` : 'Mọi hóa đơn'}</strong>
                      {subParts.length > 0 && <small>{subParts.join(' · ')}</small>}
                    </div>
                    <span className="promo-detail-discount">
                      {formatDiscountValue(r.discount_type, r.discount_value)}
                    </span>
                  </div>
                );
              })
            )}
          </div>
        </article>

        {/* Card 3: KM theo Voucher */}
        <article className={`promo-detail-card${voucherRules.length === 0 ? ' is-empty-card' : ''}`}>
          <div className="promo-detail-card-head is-voucher">
            <span className="promo-card-icon">
              <TicketIcon />
            </span>
            <h3>KM theo Voucher</h3>
          </div>
          <div className="promo-detail-cols">
            <span>Mã voucher</span>
            <span>Giảm giá</span>
          </div>
          <div className="promo-detail-rows">
            {voucherRules.length === 0 ? (
              <p className="promo-detail-empty">Không áp dụng</p>
            ) : (
              voucherRules.map((r) => {
                const minAmt = Number(r.min_invoice_amount) || 0;
                const subParts = [];
                if (minAmt > 0) subParts.push(`HĐ từ ${money(minAmt)}`);
                if (r.max_discount_amount != null && Number(r.max_discount_amount) > 0) {
                  subParts.push(`Tối đa ${money(r.max_discount_amount)}`);
                }
                if (r.voucher_code === 'NEWMEMBER') subParts.push('Khách mới');
                if (r.voucher_code === 'KMKH10') subParts.push('Khách thân thiết');
                if (r.is_active === false) subParts.push('Đã tắt');
                return (
                  <div key={r.id} className={`promo-detail-row${r.is_active === false ? ' is-rule-off' : ''}`}>
                    <div className="promo-detail-item">
                      <span className="promo-voucher-pill">{r.voucher_code || 'VOUCHER'}</span>
                      {subParts.length > 0 && <small>{subParts.join(' · ')}</small>}
                    </div>
                    <span className="promo-detail-discount">
                      {formatDiscountValue(r.discount_type, r.discount_value)}
                    </span>
                  </div>
                );
              })
            )}
          </div>
        </article>
      </div>
    </section>
  );
}

export default function Promotions({ api, products = [], canManage = true, onChanged }) {
  const client = useRef(api);
  client.current = api;

  const [programs, setPrograms] = useState([]);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [methodFilter, setMethodFilter] = useState('');
  const [selectedId, setSelectedId] = useState(null);
  const [form, setForm] = useState(null);
  const [menuOpenId, setMenuOpenId] = useState(null);
  const [dirty, setDirty] = useState(false);
  const [busy, setBusy] = useState(false);
  const [togglingId, setTogglingId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  async function load() {
    setLoading(true);
    try {
      setPrograms(await client.current(canManage ? endpoint : '/pos/promotion-programs'));
      setError('');
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    setForm(null);
    setSelectedId(null);
    setMenuOpenId(null);
    load();
  }, [canManage]);

  useEffect(() => {
    if (!menuOpenId) return;
    const handleOutside = (e) => {
      if (!e.target.closest('.promo-kebab-wrap')) {
        setMenuOpenId(null);
      }
    };
    const handleKey = (e) => {
      if (e.key === 'Escape') setMenuOpenId(null);
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('keydown', handleKey);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('keydown', handleKey);
    };
  }, [menuOpenId]);

  const rows = useMemo(() => {
    const q = query.trim().toLocaleLowerCase('vi');
    return programs.filter((p) => {
      if (status && programState(p) !== status) return false;
      if (methodFilter && !(p.rules || []).some((r) => r.rule_type === methodFilter)) return false;
      if (!q) return true;
      return [
        p.code,
        p.name,
        p.description,
        ...(p.rules || []).map((r) => `${r.product_name || ''} ${r.voucher_code || ''}`),
      ]
        .join(' ')
        .toLocaleLowerCase('vi')
        .includes(q);
    });
  }, [programs, query, status, methodFilter]);

  const selectedProgram = useMemo(
    () => (selectedId ? programs.find((p) => p.id === selectedId) || null : null),
    [programs, selectedId]
  );

  function openDetail(p) {
    setMenuOpenId(null);
    setForm(null);
    setDirty(false);
    setSelectedId(p.id);
    setError('');
  }

  function openEditor(p = null) {
    setMenuOpenId(null);
    const next = p ? readProgram(p) : blankForm();
    setSelectedId(p ? p.id : null);
    setForm(next);
    setDirty(false);
    setError('');
    setNotice('');
  }

  function closePanel() {
    setForm(null);
    setSelectedId(null);
    setDirty(false);
  }

  function change(key, value) {
    setForm((f) => ({ ...f, [key]: value }));
    setDirty(true);
  }

  function ruleChange(key, field, value) {
    setForm((f) => ({
      ...f,
      rules: f.rules.map((r) => (r._key === key ? { ...r, [field]: value } : r)),
    }));
    setDirty(true);
  }

  function toggleMethod(type) {
    if (!canManage || busy) return;
    setForm((f) => {
      const enabled = !f.methods[type];
      if (!enabled) {
        const savedOfType = f.rules.filter((r) => r.ruleType === type && r.id && !r.removed);
        if (
          savedOfType.length > 0 &&
          !window.confirm(
            `Bỏ hình thức "${ruleLabels[type]}"? Các quy tắc đã lưu sẽ ngừng áp dụng; lịch sử hóa đơn vẫn được giữ nguyên.`
          )
        ) {
          return f;
        }
        const nextRules = f.rules
          .map((r) => (r.ruleType === type && r.id ? { ...r, removed: true } : r))
          .filter((r) => !(r.ruleType === type && !r.id));
        setDirty(true);
        return { ...f, methods: { ...f.methods, [type]: false }, rules: nextRules };
      }

      let nextRules = [...f.rules];
      const hasActive = nextRules.some((r) => r.ruleType === type && !r.removed);
      if (!hasActive) {
        const hadRemovedSaved = nextRules.some((r) => r.ruleType === type && r.id && r.removed);
        if (hadRemovedSaved) {
          nextRules = nextRules.map((r) => (r.ruleType === type && r.id ? { ...r, removed: false } : r));
        } else if (type === 'INVOICE_TOTAL' || type === 'VOUCHER') {
          nextRules.push(newRule(type));
        }
      }
      setDirty(true);
      return { ...f, methods: { ...f.methods, [type]: true }, rules: nextRules };
    });
  }

  function toggleProduct(product) {
    if (!canManage || busy) return;
    setForm((f) => {
      const existingActive = f.rules.filter(
        (r) => r.ruleType === 'PRODUCT' && r.productId === product.id && !r.removed
      );
      if (existingActive.length > 0) {
        const nextRules = f.rules
          .map((r) =>
            r.ruleType === 'PRODUCT' && r.productId === product.id && r.id ? { ...r, removed: true } : r
          )
          .filter((r) => !(r.ruleType === 'PRODUCT' && r.productId === product.id && !r.id));
        return { ...f, rules: nextRules };
      }
      const removedSaved = f.rules.find(
        (r) => r.ruleType === 'PRODUCT' && r.productId === product.id && r.id && r.removed
      );
      if (removedSaved) {
        return {
          ...f,
          rules: f.rules.map((r) => (r._key === removedSaved._key ? { ...r, removed: false } : r)),
        };
      }
      return {
        ...f,
        rules: [
          ...f.rules,
          newRule('PRODUCT', {
            productId: product.id,
            productName: product.name,
            discountType: 'PERCENT',
            discountValue: 10,
            minQuantity: 1,
          }),
        ],
      };
    });
    setDirty(true);
  }

  function bulkToggleProducts(productIds, selectAll) {
    if (!canManage || busy || !productIds.length) return;
    const idSet = new Set(productIds);
    const byId = new Map(products.map((p) => [p.id, p]));
    setForm((f) => {
      if (!selectAll) {
        const nextRules = f.rules
          .map((r) => (r.ruleType === 'PRODUCT' && idSet.has(r.productId) && r.id ? { ...r, removed: true } : r))
          .filter((r) => !(r.ruleType === 'PRODUCT' && idSet.has(r.productId) && !r.id));
        return { ...f, rules: nextRules };
      }
      let nextRules = f.rules.map((r) =>
        r.ruleType === 'PRODUCT' && idSet.has(r.productId) && r.id && r.removed ? { ...r, removed: false } : r
      );
      const alreadyActive = new Set(
        nextRules.filter((r) => r.ruleType === 'PRODUCT' && !r.removed).map((r) => r.productId)
      );
      for (const pid of productIds) {
        if (!alreadyActive.has(pid) && nextRules.length < 50) {
          const p = byId.get(pid);
          nextRules.push(
            newRule('PRODUCT', {
              productId: pid,
              productName: p?.name || '',
              discountType: 'PERCENT',
              discountValue: 10,
              minQuantity: 1,
            })
          );
        }
      }
      return { ...f, rules: nextRules };
    });
    setDirty(true);
  }

  function addRuleOfType(type) {
    setForm((f) => ({ ...f, rules: [...f.rules, newRule(type)] }));
    setDirty(true);
  }

  function removeRule(r) {
    if (r.id && !window.confirm('Xóa quy tắc này? Lịch sử sử dụng vẫn được giữ nguyên.')) return;
    setForm((f) => ({
      ...f,
      rules: r.id
        ? f.rules.map((x) => (x._key === r._key ? { ...x, removed: true } : x))
        : f.rules.filter((x) => x._key !== r._key),
    }));
    setDirty(true);
  }

  async function quickToggleProgram(e, p) {
    e?.stopPropagation?.();
    setMenuOpenId(null);
    if (!canManage || busy || togglingId) return;
    setTogglingId(p.id);
    setError('');
    try {
      const nextActive = !p.is_active;
      await api(`${endpoint}/${p.id}/status`, 'PATCH', { active: nextActive });
      setNotice(nextActive ? `Đã bật chương trình "${p.name}".` : `Đã tắt chương trình "${p.name}".`);
      if (form?.id === p.id) {
        setForm((f) => (f && f.id === p.id ? { ...f, active: nextActive } : f));
      }
      await load();
      await onChanged?.();
    } catch (err) {
      setError(err.message);
    } finally {
      setTogglingId(null);
    }
  }

  async function deleteProgramById(p) {
    setMenuOpenId(null);
    if (!canManage || busy) return;
    if (
      !window.confirm(
        `Xóa chương trình "${p.name}"? Các quy tắc sẽ ngừng áp dụng; lịch sử hóa đơn vẫn được giữ nguyên.`
      )
    ) {
      return;
    }
    setBusy(true);
    setError('');
    try {
      await api(`${endpoint}/${p.id}`, 'DELETE');
      if (selectedId === p.id) setSelectedId(null);
      if (form?.id === p.id) {
        setForm(null);
        setDirty(false);
      }
      setNotice('Đã xóa chương trình giảm giá.');
      await load();
      await onChanged?.();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  function validateForm(f) {
    if (!f.name.trim()) return 'Vui lòng nhập tên chương trình giảm giá.';
    if (f.validTo && f.validTo < f.validFrom) return 'Ngày kết thúc phải từ ngày bắt đầu trở đi.';
    if (f.maxTotalUsage !== '' && (!Number.isInteger(Number(f.maxTotalUsage)) || Number(f.maxTotalUsage) < 1)) {
      return 'Tổng lượt dùng tối đa phải là số nguyên từ 1 trở lên.';
    }
    if (
      f.maxUsagePerCustomer !== '' &&
      (!Number.isInteger(Number(f.maxUsagePerCustomer)) || Number(f.maxUsagePerCustomer) < 1)
    ) {
      return 'Lượt dùng tối đa mỗi khách phải là số nguyên từ 1 trở lên.';
    }

    const enabledMethods = METHOD_ORDER.filter((m) => f.methods[m]);
    if (enabledMethods.length === 0) {
      return 'Vui lòng chọn ít nhất 1 hình thức khuyến mãi (từ 1 đến 3 phương thức).';
    }

    const activeRules = f.rules.filter((r) => !r.removed);
    if (f.methods.PRODUCT && !activeRules.some((r) => r.ruleType === 'PRODUCT')) {
      return 'Bạn đã chọn KM theo sản phẩm — vui lòng chọn ít nhất 1 sản phẩm trong quầy.';
    }
    if (f.methods.INVOICE_TOTAL && !activeRules.some((r) => r.ruleType === 'INVOICE_TOTAL')) {
      return 'Bạn đã chọn KM theo hóa đơn — vui lòng thêm ít nhất 1 mức giảm hóa đơn.';
    }
    if (f.methods.VOUCHER && !activeRules.some((r) => r.ruleType === 'VOUCHER')) {
      return 'Bạn đã chọn KM theo voucher — vui lòng thêm ít nhất 1 mã voucher.';
    }
    if (f.rules.length > 50) {
      return 'Mỗi chương trình hỗ trợ tối đa 50 quy tắc.';
    }

    const voucherSet = new Set();
    for (const r of activeRules) {
      const val = Number(r.discountValue);
      if (!Number.isFinite(val) || val <= 0) {
        return 'Mức giảm giá phải lớn hơn 0.';
      }
      if (r.ruleType === 'PRODUCT') {
        if (!r.productId) return 'Vui lòng chọn sản phẩm hợp lệ.';
        if (r.discountType === 'PERCENT' && val > 100) return 'Tỷ lệ giảm sản phẩm không vượt quá 100%.';
      } else {
        if (r.discountType === 'PERCENT' && val >= 100) {
          return 'Tỷ lệ giảm hóa đơn/voucher phải nhỏ hơn 100%.';
        }
        if (r.discountType === 'AMOUNT' && Number(r.minInvoiceAmount || 0) <= val) {
          return 'Với giảm số tiền cố định (hóa đơn/voucher), giá trị hóa đơn tối thiểu phải lớn hơn mức giảm.';
        }
      }
      if (r.ruleType === 'VOUCHER') {
        const code = (r.voucherCode || '').trim().toUpperCase();
        if (!/^[A-Z0-9_-]{2,50}$/.test(code)) {
          return 'Mã voucher cần từ 2–50 ký tự gồm chữ, số, dấu gạch ngang (-) hoặc gạch dưới (_).';
        }
        if (voucherSet.has(code)) return `Mã voucher "${code}" bị trùng trong chương trình.`;
        voucherSet.add(code);
      }
    }
    return null;
  }

  async function save(e) {
    e.preventDefault();
    if (!canManage || busy) return;
    const validationError = validateForm(form);
    if (validationError) {
      setError(validationError);
      return;
    }
    setBusy(true);
    setError('');
    try {
      const editedId = form.id;
      await api(endpoint + (editedId ? '/' + editedId : ''), editedId ? 'PUT' : 'POST', toPayload(form));
      setForm(null);
      setDirty(false);
      setSelectedId(editedId || null);
      setNotice('Đã lưu chương trình giảm giá thành công.');
      await load();
      await onChanged?.();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function programAction(remove = false) {
    if (!canManage || busy || !form?.id) return;
    if (
      remove &&
      !window.confirm('Xóa chương trình giảm giá này? Các quy tắc sẽ ngừng áp dụng; lịch sử hóa đơn vẫn được giữ nguyên.')
    ) {
      return;
    }
    setBusy(true);
    setError('');
    try {
      await api(
        `${endpoint}/${form.id}${remove ? '' : '/status'}`,
        remove ? 'DELETE' : 'PATCH',
        remove ? undefined : { active: !form.active }
      );
      const targetId = form.id;
      setForm(null);
      setDirty(false);
      setSelectedId(remove ? null : targetId);
      setNotice(remove ? 'Đã xóa chương trình giảm giá.' : 'Đã cập nhật trạng thái chương trình.');
      await load();
      await onChanged?.();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  const selectedMethodCount = form ? METHOD_ORDER.filter((m) => form.methods[m]).length : 0;
  const showingDetail = !form && !!selectedProgram;
  const showingEditor = !!form;
  const activeRowId = form?.id || selectedProgram?.id || null;

  return (
    <section className="promotions-page">
      <header className="page-heading promo-page-heading">
        <div>
          <h1>Ưu đãi và mã giảm giá</h1>
        </div>
        <div className="promo-header-actions">
          <button type="button" className="secondary" disabled={busy || loading} onClick={load}>
            Làm mới
          </button>
          {canManage && (
            <button type="button" className="primary" disabled={busy || loading} onClick={() => openEditor(null)}>
              Tạo chương trình
            </button>
          )}
        </div>
      </header>

      {notice && (
        <p role="status" className="alert success">
          {notice}
        </p>
      )}
      {error && !form && (
        <p role="alert" className="alert error">
          {error}
        </p>
      )}

      <MainSubArea
        className={`promotions-main-sub${showingDetail ? ' is-detail' : ''}${showingEditor ? ' is-editor' : ''}`}
      >
        <section className="promo-list-card">
          <div className="promo-list-controls">
            <input
              type="search"
              className="promo-search-input"
              aria-label="Tìm chương trình"
              placeholder="Tìm mã hoặc tên chương trình..."
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
            <div className="promo-filter-row">
              <select
                aria-label="Lọc hình thức khuyến mãi"
                value={methodFilter}
                onChange={(e) => setMethodFilter(e.target.value)}
              >
                <option value="">Tất cả hình thức</option>
                {METHOD_ORDER.map((m) => (
                  <option key={m} value={m}>
                    {ruleLabels[m]}
                  </option>
                ))}
              </select>
              <select
                aria-label="Lọc trạng thái chương trình"
                value={status}
                onChange={(e) => setStatus(e.target.value)}
              >
                <option value="">Tất cả trạng thái</option>
                {Object.entries(filterStatusLabels).map(([k, v]) => (
                  <option key={k} value={k}>
                    {v}
                  </option>
                ))}
              </select>
              <span className="promo-list-count">{rows.length} CT</span>
            </div>
          </div>

          {loading ? (
            <p role="status" className="empty">
              Đang tải chương trình…
            </p>
          ) : (
            <div className="promo-table-wrap">
              <table className="promo-list-table">
                <thead>
                  <tr>
                    <th>Chương trình</th>
                    <th className="promo-col-offer">Ưu đãi</th>
                    <th className="promo-col-validity">Hiệu lực</th>
                    {canManage && <th className="promo-col-action">Thao tác</th>}
                  </tr>
                </thead>
                <tbody>
                  {rows.map((p) => {
                    const st = programState(p);
                    const usage = programUsageSummary(p);
                    const code = programCodeBadge(p);
                    const isSelected = activeRowId === p.id;
                    return (
                      <tr key={p.id} {...rowProps(isSelected, () => openDetail(p))}>
                        <td>
                          <div className="promo-cell-program">
                            <span className="promo-code-pill">{code}</span>
                            <strong className="promo-row-name">{p.name}</strong>
                            <small className="promo-row-sub">{programMethodsSubtitle(p)}</small>
                          </div>
                        </td>
                        <td className="promo-col-offer">
                          <div className="promo-cell-offer">
                            <strong className="promo-offer-value">{programOfferSummary(p)}</strong>
                            <small className="promo-offer-usage">
                              {usage.limit != null ? `${usage.used}/${usage.limit} lượt` : `${usage.used} lượt`}
                            </small>
                          </div>
                        </td>
                        <td className="promo-col-validity">
                          <div className="promo-cell-validity">
                            <span className="promo-date-start" title={`Từ ${formatDateFull(p.valid_from)}`}>
                              {formatDateShort(p.valid_from)}
                            </span>
                            <span className="promo-date-end" title={`Đến ${formatDateFull(p.valid_to)}`}>
                              {formatDateShort(p.valid_to)}
                            </span>
                            {canManage ? (
                              <button
                                type="button"
                                role="switch"
                                aria-checked={!!p.is_active}
                                aria-label={`${p.is_active ? 'Tắt' : 'Bật'} chương trình ${p.name}`}
                                title={p.is_active ? 'Bấm để tắt chương trình' : 'Bấm để bật chương trình'}
                                className={`promo-status-pill is-interactive is-${st.toLowerCase()}`}
                                disabled={busy || togglingId === p.id}
                                onClick={(e) => quickToggleProgram(e, p)}
                              >
                                <i className="promo-status-dot" />
                                <span>{statusLabels[st]}</span>
                              </button>
                            ) : (
                              <span className={`promo-status-pill is-${st.toLowerCase()}`}>
                                <i className="promo-status-dot" />
                                <span>{statusLabels[st]}</span>
                              </span>
                            )}
                          </div>
                        </td>
                        {canManage && (
                          <td className="promo-col-action">
                            <div className="promo-kebab-wrap">
                              <button
                                type="button"
                                className="promo-kebab-btn"
                                aria-label={`Thao tác cho ${p.name}`}
                                aria-expanded={menuOpenId === p.id}
                                disabled={busy}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  setMenuOpenId((cur) => (cur === p.id ? null : p.id));
                                }}
                              >
                                ⋮
                              </button>
                              {menuOpenId === p.id && (
                                <div className="promo-action-menu" role="menu">
                                  <button
                                    type="button"
                                    role="menuitem"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      openDetail(p);
                                    }}
                                  >
                                    Xem chi tiết
                                  </button>
                                  <button
                                    type="button"
                                    role="menuitem"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      openEditor(p);
                                    }}
                                  >
                                    Chỉnh sửa
                                  </button>
                                  <button
                                    type="button"
                                    role="menuitem"
                                    onClick={(e) => quickToggleProgram(e, p)}
                                  >
                                    {p.is_active ? 'Tắt chương trình' : 'Bật chương trình'}
                                  </button>
                                  <button
                                    type="button"
                                    role="menuitem"
                                    className="is-danger"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      deleteProgramById(p);
                                    }}
                                  >
                                    Xóa chương trình
                                  </button>
                                </div>
                              )}
                            </div>
                          </td>
                        )}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
              {!rows.length && <p className="empty">Không có chương trình phù hợp.</p>}
            </div>
          )}
        </section>

        {showingDetail && (
          <InlinePanel
            onClose={closePanel}
            busy={busy}
            changed={false}
            panelKey={`detail-${selectedProgram.id}`}
            valid={loading || rows.some((p) => p.id === selectedProgram.id)}
          >
            <PromotionDetailView
              program={selectedProgram}
              products={products}
              canManage={canManage}
              busy={busy}
              onEdit={(p) => openEditor(p)}
              onClose={closePanel}
            />
          </InlinePanel>
        )}

        {showingEditor && (
          <InlinePanel
            onClose={closePanel}
            busy={busy}
            changed={dirty}
            panelKey={`edit-${form.id || 'new'}`}
            valid={!form.id || loading || rows.some((p) => p.id === form.id)}
          >
            <section className="promotion-program-panel">
              <div className="dialog-head">
                <div className="promo-editor-head-left">
                  {form.id && (
                    <button
                      type="button"
                      className="secondary promo-back-btn"
                      disabled={busy}
                      onClick={() => {
                        if (dirty && !window.confirm('Bạn có thay đổi chưa lưu. Bỏ thay đổi để quay lại?')) return;
                        setForm(null);
                        setDirty(false);
                      }}
                    >
                      ← Chi tiết
                    </button>
                  )}
                  <h2>{form.id ? 'Chỉnh sửa chương trình giảm giá' : 'Tạo chương trình giảm giá'}</h2>
                </div>
                <button type="button" disabled={busy} aria-label="Đóng chương trình" onClick={closePanel}>
                  ✕
                </button>
              </div>

              <form onSubmit={save} noValidate>
                <fieldset disabled={!canManage || busy}>
                  <div className="promo-section">
                    <h3>1. Thông tin chương trình &amp; Hiệu lực</h3>
                    <div className="form-grid">
                      <label className="field promo-span-full">
                        Tên chương trình giảm giá *
                        <input
                          aria-label="Tên chương trình"
                          required
                          maxLength={255}
                          placeholder="Ví dụ: Ưu đãi khai trương tháng 12"
                          value={form.name}
                          onChange={(e) => change('name', e.target.value)}
                        />
                      </label>

                      <label className="field promo-span-full">
                        Mô tả (tùy chọn)
                        <textarea
                          aria-label="Mô tả"
                          rows={2}
                          maxLength={2000}
                          placeholder="Ghi chú nội bộ hoặc điều kiện áp dụng…"
                          value={form.description}
                          onChange={(e) => change('description', e.target.value)}
                        />
                      </label>

                      <label className="field">
                        Ngày bắt đầu hiệu lực *
                        <input
                          aria-label="Ngày bắt đầu"
                          required
                          type="date"
                          value={form.validFrom}
                          onChange={(e) => change('validFrom', e.target.value)}
                        />
                      </label>

                      <label className="field">
                        Ngày kết thúc hiệu lực
                        <input
                          aria-label="Ngày kết thúc"
                          type="date"
                          min={form.validFrom}
                          value={form.validTo}
                          onChange={(e) => change('validTo', e.target.value)}
                        />
                      </label>

                      <label className="field">
                        Tổng số lượng lượt dùng
                        <input
                          aria-label="Tổng lượt dùng tối đa"
                          type="number"
                          min={1}
                          step={1}
                          max={2147483647}
                          placeholder="Không giới hạn"
                          value={form.maxTotalUsage}
                          onChange={(e) => change('maxTotalUsage', e.target.value)}
                        />
                      </label>

                      <label className="field">
                        Số lượt dùng mỗi khách
                        <input
                          aria-label="Lượt dùng mỗi khách"
                          type="number"
                          min={1}
                          step={1}
                          max={2147483647}
                          placeholder="Không giới hạn"
                          value={form.maxUsagePerCustomer}
                          onChange={(e) => change('maxUsagePerCustomer', e.target.value)}
                        />
                      </label>

                      <label className="field promo-span-full">
                        Trạng thái hoạt động (có thể bật/tắt trong thời gian chương trình)
                        <select
                          aria-label="Trạng thái chương trình"
                          value={String(form.active)}
                          onChange={(e) => change('active', e.target.value === 'true')}
                        >
                          <option value="true">Đang bật (Áp dụng trong thời gian hiệu lực)</option>
                          <option value="false">Đang tắt (Tạm ngưng áp dụng)</option>
                        </select>
                      </label>
                    </div>
                  </div>

                  <div className="promo-section">
                    <div className="promo-section-head">
                      <h3>2. Chọn hình thức khuyến mãi (1 đến 3 phương thức)</h3>
                      <span className="badge neutral">Đã chọn {selectedMethodCount}/3</span>
                    </div>
                    <div className="promo-method-selector">
                      {METHOD_ORDER.map((type) => {
                        const checked = !!form.methods[type];
                        return (
                          <label key={type} className={`promo-method-card${checked ? ' active' : ''}`}>
                            <div className="promo-method-card-top">
                              <input
                                type="checkbox"
                                aria-label={ruleLabels[type]}
                                checked={checked}
                                onChange={() => toggleMethod(type)}
                              />
                              <strong>{ruleLabels[type]}</strong>
                            </div>
                            <small className="muted">{methodDescriptions[type]}</small>
                          </label>
                        );
                      })}
                    </div>
                  </div>
                </fieldset>

                {selectedMethodCount > 0 && (
                  <div className="promo-section">
                    <h3>3. Cấu hình chi tiết</h3>
                    <div className="promo-method-boxes">
                      {form.methods.PRODUCT && (
                        <ProductPickerSection
                          products={products}
                          rules={form.rules}
                          onToggleProduct={toggleProduct}
                          onRuleChange={ruleChange}
                          onBulkToggle={bulkToggleProducts}
                          disabled={!canManage || busy}
                        />
                      )}
                      {form.methods.INVOICE_TOTAL && (
                        <InvoiceRulesSection
                          rules={form.rules}
                          onRuleChange={ruleChange}
                          onAdd={() => addRuleOfType('INVOICE_TOTAL')}
                          onRemove={removeRule}
                          disabled={!canManage || busy}
                        />
                      )}
                      {form.methods.VOUCHER && (
                        <VoucherRulesSection
                          rules={form.rules}
                          onRuleChange={ruleChange}
                          onAdd={() => addRuleOfType('VOUCHER')}
                          onRemove={removeRule}
                          disabled={!canManage || busy}
                        />
                      )}
                    </div>
                  </div>
                )}

                {error && (
                  <p role="alert" className="alert error">
                    {error}
                  </p>
                )}

                {canManage && (
                  <div className="dialog-foot promotion-program-actions">
                    {form.id && (
                      <button
                        className="secondary"
                        type="button"
                        disabled={busy || dirty}
                        onClick={() => programAction(false)}
                      >
                        {form.active ? 'Tắt chương trình' : 'Bật chương trình'}
                      </button>
                    )}
                    {form.id && (
                      <button
                        className="secondary danger"
                        type="button"
                        disabled={busy || dirty}
                        onClick={() => programAction(true)}
                      >
                        Xóa chương trình
                      </button>
                    )}
                    <button className="primary" type="submit" disabled={busy}>
                      {busy ? 'Đang lưu…' : form.id ? 'Lưu thay đổi' : 'Tạo chương trình'}
                    </button>
                  </div>
                )}
              </form>
            </section>
          </InlinePanel>
        )}
      </MainSubArea>
    </section>
  );
}
