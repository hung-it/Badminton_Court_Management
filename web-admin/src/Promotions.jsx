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

const formatDate = (iso) => {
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

function summarizeMethods(p) {
  const rules = p.rules || [];
  const counts = { PRODUCT: 0, INVOICE_TOTAL: 0, VOUCHER: [] };
  for (const r of rules) {
    if (r.rule_type === 'PRODUCT') counts.PRODUCT += 1;
    else if (r.rule_type === 'INVOICE_TOTAL') counts.INVOICE_TOTAL += 1;
    else if (r.rule_type === 'VOUCHER') counts.VOUCHER.push(r.voucher_code);
  }
  const chips = [];
  if (counts.PRODUCT > 0) chips.push({ type: 'PRODUCT', label: `Sản phẩm (${counts.PRODUCT})` });
  if (counts.INVOICE_TOTAL > 0) chips.push({ type: 'INVOICE_TOTAL', label: `Hóa đơn (${counts.INVOICE_TOTAL})` });
  if (counts.VOUCHER.length > 0) {
    chips.push({
      type: 'VOUCHER',
      label:
        counts.VOUCHER.length === 1
          ? `Voucher: ${counts.VOUCHER[0]}`
          : `Voucher (${counts.VOUCHER.length})`,
    });
  }
  return chips;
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

export default function Promotions({ api, products = [], canManage = true, onChanged }) {
  const client = useRef(api);
  client.current = api;

  const [programs, setPrograms] = useState([]);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [methodFilter, setMethodFilter] = useState('');
  const [form, setForm] = useState(null);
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
    load();
  }, [canManage]);

  const rows = useMemo(() => {
    const q = query.trim().toLocaleLowerCase('vi');
    return programs.filter((p) => {
      if (status && programState(p) !== status) return false;
      if (methodFilter && !(p.rules || []).some((r) => r.rule_type === methodFilter)) return false;
      if (!q) return true;
      return [
        p.name,
        p.description,
        ...(p.rules || []).map((r) => `${r.product_name || ''} ${r.voucher_code || ''}`),
      ]
        .join(' ')
        .toLocaleLowerCase('vi')
        .includes(q);
    });
  }, [programs, query, status, methodFilter]);

  function open(p) {
    const next = p ? readProgram(p) : blankForm();
    setForm(next);
    setDirty(false);
    setError('');
    setNotice('');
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
          !window.confirm(`Bỏ hình thức "${ruleLabels[type]}"? Các quy tắc đã lưu sẽ ngừng áp dụng; lịch sử hóa đơn vẫn được giữ nguyên.`)
        ) {
          return f;
        }
        const nextRules = f.rules
          .map((r) => (r.ruleType === type && r.id ? { ...r, removed: true } : r))
          .filter((r) => !(r.ruleType === type && !r.id));
        setDirty(true);
        return { ...f, methods: { ...f.methods, [type]: false }, rules: nextRules };
      }

      // Turning ON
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
      rules: r.id ? f.rules.map((x) => (x._key === r._key ? { ...x, removed: true } : x)) : f.rules.filter((x) => x._key !== r._key),
    }));
    setDirty(true);
  }

  async function quickToggleProgram(e, p) {
    e.stopPropagation();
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
      await api(endpoint + (form.id ? '/' + form.id : ''), form.id ? 'PUT' : 'POST', toPayload(form));
      setForm(null);
      setDirty(false);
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
    if (!canManage || busy) return;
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
      setForm(null);
      setDirty(false);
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

  return (
    <section className="promotions-page">
      <header className="page-heading">
        <div>
          <span className="eyebrow">KHUYẾN MÃI & ƯU ĐÃI</span>
          <h1>Mã giảm giá &amp; Chương trình khuyến mãi</h1>
        </div>
        {canManage && (
          <button className="primary" disabled={busy || loading} onClick={() => open()}>
            + Tạo chương trình giảm giá
          </button>
        )}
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

      <div className="toolbar">
        <label className="search">
          <span>⌕</span>
          <input
            aria-label="Tìm chương trình"
            placeholder="Tên chương trình, sản phẩm, mã voucher…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </label>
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
          {Object.entries(statusLabels).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
        <span className="count">{rows.length} chương trình</span>
        <button className="secondary" disabled={busy || loading} onClick={load}>
          ↻ Làm mới
        </button>
      </div>

      <MainSubArea className="promotions-main-sub">
        <section className="content-panel">
          {loading ? (
            <p role="status" className="empty">
              Đang tải chương trình…
            </p>
          ) : (
            <div className="table-scroll">
              <table className="promotion-program-table">
                <thead>
                  <tr>
                    <th>Chương trình</th>
                    <th>Hình thức áp dụng</th>
                    <th>Thời gian hiệu lực</th>
                    <th>Lượt dùng</th>
                    <th>Trạng thái</th>
                    {canManage && <th>Bật / Tắt</th>}
                  </tr>
                </thead>
                <tbody>
                  {rows.map((p) => {
                    const st = programState(p);
                    const chips = summarizeMethods(p);
                    const usage = programUsageSummary(p);
                    return (
                      <tr key={p.id} {...rowProps(form?.id === p.id, () => open(p))}>
                        <td>
                          <strong>{p.name}</strong>
                          {p.description && <small className="promo-desc-line">{p.description}</small>}
                        </td>
                        <td>
                          <div className="promo-method-chips">
                            {chips.length ? (
                              chips.map((c) => (
                                <span key={c.type} className={`promo-chip promo-chip-${c.type.toLowerCase()}`}>
                                  {c.label}
                                </span>
                              ))
                            ) : (
                              <span className="muted">Chưa có quy tắc</span>
                            )}
                          </div>
                        </td>
                        <td>
                          {formatDate(p.valid_from)} → {formatDate(p.valid_to)}
                        </td>
                        <td>
                          <div className="promo-usage-cell">
                            <strong>
                              {usage.limit != null ? `${usage.used} / ${usage.limit}` : `${usage.used} lượt`}
                            </strong>
                            <small className="muted">
                              {usage.limit == null ? 'Không giới hạn' : ''}
                              {usage.perCustomer != null
                                ? `${usage.limit == null ? ' · ' : ''}${usage.perCustomer}/khách`
                                : ''}
                            </small>
                          </div>
                        </td>
                        <td>
                          <span className={`badge ${st === 'ACTIVE' ? 'AVAILABLE' : st === 'FUTURE' ? 'MAINTENANCE' : 'neutral'}`}>
                            {statusLabels[st]}
                          </span>
                        </td>
                        {canManage && (
                          <td>
                            <button
                              type="button"
                              role="switch"
                              aria-checked={!!p.is_active}
                              aria-label={`${p.is_active ? 'Tắt' : 'Bật'} chương trình ${p.name}`}
                              className={`promo-toggle-btn${p.is_active ? ' is-on' : ''}`}
                              disabled={busy || togglingId === p.id}
                              onClick={(e) => quickToggleProgram(e, p)}
                            >
                              <span className="promo-toggle-knob" />
                              <span>{p.is_active ? 'Đang bật' : 'Đang tắt'}</span>
                            </button>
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

        {form && (
          <InlinePanel
            onClose={() => {
              setForm(null);
              setDirty(false);
            }}
            busy={busy}
            changed={dirty}
            panelKey={form.id || 'new'}
            valid={!form.id || loading || rows.some((p) => p.id === form.id)}
          >
            <section className="promotion-program-panel">
              <div className="dialog-head">
                <h2>
                  {form.id
                    ? canManage
                      ? 'Chỉnh sửa chương trình giảm giá'
                      : 'Chi tiết chương trình giảm giá'
                    : 'Tạo chương trình giảm giá'}
                </h2>
                <button
                  type="button"
                  disabled={busy}
                  aria-label="Đóng chương trình"
                  onClick={() => {
                    setForm(null);
                    setDirty(false);
                  }}
                >
                  X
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
                          <label
                            key={type}
                            className={`promo-method-card${checked ? ' active' : ''}`}
                          >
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
