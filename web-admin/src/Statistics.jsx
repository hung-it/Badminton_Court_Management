import { InlinePanel, MainSubArea, rowProps } from './MainSub.jsx';
import React, { useEffect, useState, useRef } from 'react';
const money = (n) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n || 0);
const profitRowId = 'Chênh lệch';
const types = {
  TIME: 'Tổng kết',
  IMPORT: 'Phiếu nhập hàng',
  STAFF: 'Nhân viên',
  CUSTOMER: 'Khách hàng',
  PRODUCT: 'Sản phẩm',
  COURT: 'Tiền sân',
};

function makeQuery(form) {
  const { type, period, year, fromYear, toYear, from, to, month, quarter, search } = form;
  const params = new URLSearchParams({ type, period });
  if (['IMPORT', 'STAFF', 'CUSTOMER'].includes(type)) params.set('search', search);
  if (period === 'DATE') {
    if (from) params.set('from', from);
    if (to) params.set('to', to);
  } else if (period === 'YEARS') {
    params.set('fromYear', fromYear);
    params.set('toYear', toYear);
  } else {
    params.set('year', year);
    const selectedPeriod = period === 'MONTH' ? month : period === 'QUARTER' ? quarter : '';
    const yearNumber = Number(year);
    if (selectedPeriod && Number.isInteger(yearNumber) && yearNumber >= 1 && yearNumber <= 9998) {
      const monthCount = period === 'QUARTER' ? 3 : 1;
      const firstMonth = (Number(selectedPeriod) - 1) * monthCount + 1;
      const lastDay = new Date(0);
      lastDay.setUTCFullYear(yearNumber, firstMonth + monthCount - 1, 0);
      params.set(
        'from',
        `${String(year).padStart(4, '0')}-${String(firstMonth).padStart(2, '0')}-01`,
      );
      params.set('to', lastDay.toISOString().slice(0, 10));
    }
  }
  return params.toString();
}

function displayReport(report, query) {
  const params = new URLSearchParams(query);
  const period = params.get('period');
  const from = params.get('from');
  if (from && (period === 'MONTH' || period === 'QUARTER')) {
    const month = Number(from.slice(5, 7));
    const year = Number(params.get('year'));
    const column = period === 'MONTH' ? `T${month}/${year}` : `Q${Math.ceil(month / 3)}/${year}`;
    const index = report.columns.indexOf(column);
    if (index !== -1) {
      return {
        ...report,
        columns: [column],
        totals: [report.totals[index]],
        rows: report.rows.map((row) => ({ ...row, values: [row.values[index]] })),
      };
    }
  }
  return report;
}

export default function Statistics({ api, initialYear }) {
  const y = initialYear || new Date().getFullYear();
  const [refresh, setRefresh] = useState(0);
  const [overview, setOverview] = useState(false),
    requested = useRef(false);
  const [form, setForm] = useState({
    type: 'TIME',
    period: 'MONTH',
    year: y,
    fromYear: y - 2,
    toYear: y,
    month: '',
    quarter: '',
    from: '',
    to: '',
    search: '',
  });
  const [query, setQuery] = useState(() => makeQuery(form)),
    [data, setData] = useState(null),
    [error, setError] = useState(''),
    [busy, setBusy] = useState(false),
    [selected, setSelected] = useState(null),
    [point, setPoint] = useState(null),
    [chart, setChart] = useState('bar'),
    [exporting, setExporting] = useState(false);
  useEffect(() => {
    let active = true;
    setBusy(true);
    setError('');
    setData(null);
    setSelected(null);
    setOverview(false);
    setPoint(null);
    api('/analytics/statistics/matrix?' + query)
      .then((v) => {
        if (active) {
          setData(displayReport(v, query));
          setOverview(requested.current);
          requested.current = false;
        }
      })
      .catch((e) => {
        if (active) setError(e.message);
      })
      .finally(() => {
        if (active) setBusy(false);
      });
    return () => {
      active = false;
    };
  }, [query, refresh]);

  const change = (key, value) => setForm((f) => ({ ...f, [key]: value }));
  function selectType(type) {
    const next = { ...form, type, search: '' };
    setForm(next);
    setError('');
    requested.current = false;
    setOverview(false);
    setSelected(null);
    setPoint(null);
    setQuery(makeQuery(next));
  }
  function submit(e, show = false) {
    e.preventDefault();
    if (
      form.period === 'DATE' &&
      form.from &&
      form.to &&
      (Date.parse(form.to) - Date.parse(form.from)) / 86400000 >= 366
    ) {
      setError('Báo cáo theo ngày tối đa 366 ngày, tính cả ngày đầu và cuối');
      return;
    }
    if (form.period === 'DATE' && form.from && form.to && form.from > form.to) {
      setError('Từ ngày không được sau Đến ngày');
      return;
    }
    if (
      form.period === 'YEARS' &&
      (Number(form.fromYear) > Number(form.toYear) || form.toYear - form.fromYear > 49)
    ) {
      setError('Khoảng năm tối đa 50 năm, từ năm không được sau đến năm');
      return;
    }
    requested.current = show;
    const q = makeQuery(form);
    if (q === query) {
      setOverview(show);
      if (!show) {
        setSelected(null);
        setRefresh((v) => v + 1);
      }
    } else setQuery(q);
  }
  async function exportExcel() {
    setExporting(true);
    setError('');
    try {
      const token = JSON.parse(sessionStorage.getItem('bcm-session'))?.accessToken;
      const r = await fetch('/api/analytics/statistics/excel?' + query, {
        headers: { Authorization: 'Bearer ' + token },
      });
      if (!r.ok) throw new Error('Không xuất được Excel');
      const url = URL.createObjectURL(await r.blob());
      const a = document.createElement('a');
      a.href = url;
      a.download =
        'BCM-' + data.type + '-' + new Date().toISOString().replace(/[:.]/g, '-') + '.xlsx';
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e) {
      setError(e.message);
    } finally {
      setExporting(false);
    }
  }
  const current = data?.rows.find((r) => r.id === selected);
  const detail = overview ? null : current;
  const profit = data?.type === 'TIME' ? data.rows.find((r) => r.id === profitRowId) : null;
  const chartLabel = detail?.label ?? profit?.label ?? 'Tổng quan';
  const chartRow = detail ?? profit;
  const chartData = chartRow
    ? chartRow.values.map((value, i) => ({ label: data.columns[i], value: Number(value || 0) }))
    : data?.rows.map((r) => ({ label: r.label, value: r.total })) || [];
  const series = detail
    ? chartData
    : chartData
        .filter((point) => !profit || point.value !== 0)
        .sort((a, b) => Number(b.value) - Number(a.value))
        .slice(0, 5);
  const chartColumns = series.map((p) => p.label),
    values = series.map((p) => p.value),
    max = Math.max(1, ...values.map((v) => Math.abs(Number(v)))),
    width = 560,
    height = 320,
    step = 450 / Math.max(1, values.length);
  const barW = Math.min(42, Math.max(8, step - 14)),
    barOff = (step - barW) / 2;
  const min = Math.min(0, ...values.map(Number)),
    top = Math.max(1, ...values.map(Number)),
    yp = (v) => 220 - ((Number(v) - min) / (top - min)) * 180,
    zero = yp(0);
  const yearly = form.period === 'YEARS';
  return (
    <section className="bcm-statistics">
      <header className="toolbar stat-heading">
        <div>
          <h1>Thống kê</h1>
        </div>
        <button className="secondary" disabled={!data || busy || exporting} onClick={exportExcel}>
          Xuất Excel (.xlsx)
        </button>
      </header>
      <div className="stat-types" role="group" aria-label="Nội dung thống kê">
        {Object.entries(types).map(([key, label]) => (
          <button
            type="button"
            key={key}
            aria-pressed={form.type === key}
            onClick={() => selectType(key)}
          >
            {label}
          </button>
        ))}
      </div>
      <form className="toolbar stat-filters" onSubmit={submit}>
        {
          <label className="field">
            Kỳ thống kê
            <select
              aria-label="Kỳ thống kê"
              value={form.period}
              onChange={(e) => change('period', e.target.value)}
            >
              {[
                ['DATE', 'Từ ngày – Đến ngày'],
                ['MONTH', 'Tháng'],
                ['QUARTER', 'Quý'],
                ['YEAR', 'Năm'],
                ['YEARS', 'Các năm'],
              ].map(([v, l]) => (
                <option key={v} value={v}>
                  {l}
                </option>
              ))}
            </select>
          </label>
        }
        {form.period !== 'DATE' &&
          (yearly ? (
            <>
              {['fromYear', 'toYear'].map((k, i) => (
                <label className="field" key={k}>
                  {i ? 'Đến năm' : 'Từ năm'}
                  <input
                    required
                    type="number"
                    min="1"
                    max="9998"
                    value={form[k]}
                    onChange={(e) => change(k, e.target.value)}
                  />
                </label>
              ))}
            </>
          ) : (
            <label className="field">
              Năm
              <input
                aria-label="Năm"
                required
                type="number"
                min="1"
                max="9998"
                value={form.year}
                onChange={(e) => change('year', e.target.value)}
              />
            </label>
          ))}
        {form.period === 'MONTH' && (
          <label className="field">
            Tháng
            <select
              aria-label="Tháng"
              value={form.month}
              onChange={(e) => change('month', e.target.value)}
            >
              <option value="">Tất cả các tháng</option>
              {Array.from({ length: 12 }, (_, i) => i + 1).map((month) => (
                <option key={month} value={month}>
                  Tháng {month}
                </option>
              ))}
            </select>
          </label>
        )}
        {form.period === 'QUARTER' && (
          <label className="field">
            Quý
            <select
              aria-label="Quý"
              value={form.quarter}
              onChange={(e) => change('quarter', e.target.value)}
            >
              <option value="">Tất cả các quý</option>
              {[1, 2, 3, 4].map((quarter) => (
                <option key={quarter} value={quarter}>
                  Quý {quarter}
                </option>
              ))}
            </select>
          </label>
        )}
        {form.period === 'DATE' &&
          ['from', 'to'].map((k, i) => (
            <label className="field" key={k}>
              {i ? 'Đến ngày' : 'Từ ngày'}
              <input
                aria-label={i ? 'Đến ngày' : 'Từ ngày'}
                type="date"
                value={form[k]}
                onChange={(e) => change(k, e.target.value)}
              />
            </label>
          ))}
        {['IMPORT', 'STAFF', 'CUSTOMER'].includes(form.type) && (
          <>
            <label className="field">
              {form.type === 'STAFF'
                ? 'Mã nhân viên'
                : form.type === 'CUSTOMER'
                  ? 'Mã khách hàng'
                  : 'Mã phiếu'}
              <input
                aria-label={
                  form.type === 'STAFF'
                    ? 'Mã nhân viên'
                    : form.type === 'CUSTOMER'
                      ? 'Mã khách hàng'
                      : 'Mã phiếu'
                }
                placeholder={form.type === 'STAFF' ? '8 ký tự hoặc UUID đầy đủ' : undefined}
                value={form.search}
                onChange={(e) => change('search', e.target.value)}
              />
            </label>
            {form.type === 'IMPORT' && (
              <label className="field">
                Trạng thái
                <select disabled>
                  <option>Đã nhận (RECEIVED)</option>
                </select>
              </label>
            )}
          </>
        )}
        <button className="primary" disabled={busy}>
          Tìm kiếm
        </button>
        <button
          type="button"
          className="secondary"
          disabled={busy || !data}
          aria-pressed={overview}
          onClick={() => {
            setPoint(null);
            if (overview) setOverview(false);
            else submit({ preventDefault() {} }, true);
          }}
        >
          Xem thống kê
        </button>
      </form>
      {error && (
        <p role="alert" className="alert error">
          {error}
        </p>
      )}
      {busy ? (
        <p role="status">Đang tải thống kê…</p>
      ) : (
        data && (
          <>
            <div className="stats stat-cards">
              {(data.type === 'TIME'
                ? data.rows.map((r) => [r.label, r.total])
                : [
                    [
                      data.type === 'IMPORT'
                        ? 'Tổng chi phí nhập hàng'
                        : data.type === 'PRODUCT'
                          ? 'Tổng giá trị sản phẩm'
                          : data.type === 'COURT'
                            ? 'Tổng tiền sân'
                            : 'Tổng doanh thu hóa đơn',
                      data.total,
                    ],
                  ]
              ).map(([label, value]) => (
                <div key={label}>
                  <span>{label}</span>
                  <strong>{money(value)}</strong>
                </div>
              ))}
            </div>
            <MainSubArea className="stat-split">
              <div className="stat-table">
                <table>
                  <thead>
                    <tr>
                      <th>Chỉ tiêu</th>
                      {data.columns.map((c) => (
                        <th key={c}>{c}</th>
                      ))}
                      <th>Tổng cộng</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.rows.map((r) => (
                      <tr
                        key={r.id}
                        {...rowProps(r.id === selected, () => {
                          setSelected(r.id);
                          setOverview(false);
                          setPoint(null);
                        })}
                      >
                        <td title={r.label}>{r.label}</td>
                        {r.values.map((v, i) => (
                          <td key={i}>{money(v)}</td>
                        ))}
                        <td>
                          <strong>{money(r.total)}</strong>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                  {data.type !== 'TIME' && (
                    <tfoot>
                      <tr className={selected === '__TOTAL__' ? 'selected' : ''}>
                        <th>Tổng cộng</th>
                        {data.totals.map((v, i) => (
                          <td key={i}>{money(v)}</td>
                        ))}
                        <td>{money(data.total)}</td>
                      </tr>
                    </tfoot>
                  )}
                </table>
                {!data.rows.length && (
                  <p className="empty">
                    {['STAFF', 'CUSTOMER'].includes(data.type) &&
                    new URLSearchParams(query).get('search')
                      ? 'Không tìm thấy dữ liệu cho mã đã nhập · 0 đ'
                      : 'Không có dữ liệu · 0 đ'}
                  </p>
                )}
              </div>
              {(selected !== null || overview) && (
                <InlinePanel
                  onClose={() => {
                    setSelected(null);
                    setOverview(false);
                    setPoint(null);
                  }}
                >
                  <div className="bcm-statistics">
                    <aside className="stat-chart" aria-label="Biểu đồ thống kê">
                      <div className="toolbar">
                        <h3>{detail ? chartLabel : `${chartLabel} · Top 5`}</h3>
                        <button
                          className="secondary stat-close"
                          aria-label="Đóng biểu đồ"
                          title="Đóng biểu đồ"
                          onClick={() => {
                            setSelected(null);
                            setOverview(false);
                            setPoint(null);
                          }}
                        >
                          ✕
                        </button>
                        <label>
                          Biểu đồ
                          <select
                            aria-label="Kiểu biểu đồ"
                            value={chart}
                            onChange={(e) => setChart(e.target.value)}
                          >
                            <option value="bar">Cột</option>
                            <option value="line">Đường</option>
                          </select>
                        </label>
                      </div>
                      {detail && (
                        <p style={{ margin: '4px 0 10px', fontSize: '13px', color: '#243b32' }}>
                          Tổng cộng: <strong>{money(detail.total)}</strong>
                        </p>
                      )}
                      {values.some((v) => Number(v) !== 0) ? (
                        <svg
                          viewBox={`0 0 ${width} ${height}`}
                          role="img"
                          aria-label={'Biểu đồ ' + chartLabel}
                        >
                          <text x="5" y="16" fontSize="11">
                            {money(max)}
                          </text>
                          <line x1="50" y1={zero} x2="545" y2={zero} stroke="#94a3b8" />
                          {chart === 'line' && (
                            <polyline
                              fill="none"
                              stroke="#0d9488"
                              strokeWidth="3"
                              points={values
                                .map((v, i) => `${75 + i * step + barOff + barW / 2},${yp(v)}`)
                                .join(' ')}
                            />
                          )}
                          {values.map((v, i) => (
                            <g key={i}>
                              <rect
                                tabIndex="0"
                                role="button"
                                aria-label={chartColumns[i] + ': ' + money(v)}
                                x={75 + i * step + barOff}
                                y={Math.min(yp(v), zero)}
                                width={barW}
                                height={Math.max(4, Math.abs(yp(v) - zero))}
                                fill={
                                  chart === 'line'
                                    ? 'transparent'
                                    : point === i
                                      ? '#0f172a'
                                      : '#0d9488'
                                }
                                onMouseEnter={() => setPoint(i)}
                                onFocus={() => setPoint(i)}
                                onClick={() => setPoint(i)}
                                onKeyDown={(e) => {
                                  if (e.key === 'Enter') setPoint(i);
                                }}
                              >
                                <title>
                                  {chartColumns[i]}: {money(v)}
                                </title>
                              </rect>
                              <text
                                x={75 + i * step + barOff + barW / 2}
                                y="246"
                                textAnchor="end"
                                transform={`rotate(-35 ${75 + i * step + barOff + barW / 2} 246)`}
                                fontSize="11"
                              >
                                {values.length <= 12 || i % Math.ceil(values.length / 12) === 0
                                  ? chartColumns[i]
                                  : ''}
                              </text>
                            </g>
                          ))}
                        </svg>
                      ) : (
                        <p className="empty">Không có dữ liệu · 0 đ</p>
                      )}
                      {point !== null && (
                        <p className="stat-tooltip" role="status">
                          {chartColumns[point] + ': ' + money(values[point])}
                        </p>
                      )}
                      <small>● {chartLabel}</small>
                    </aside>
                  </div>
                </InlinePanel>
              )}
            </MainSubArea>
          </>
        )
      )}
    </section>
  );
}
