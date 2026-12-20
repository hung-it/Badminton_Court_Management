import React, { useEffect, useRef, useState } from 'react';
const money = (value) =>
  new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 2,
  }).format(value || 0);
const sorting = [
  ['REVENUE_DESC', 'Doanh thu: cao đến thấp'],
  ['REVENUE_ASC', 'Doanh thu: thấp đến cao'],
  ['NAME_ASC', 'Tên sân: A → Z'],
  ['NAME_DESC', 'Tên sân: Z → A'],
  ['DISTRICT_ASC', 'Quận / Huyện: A → Z'],
];
export default function CourtRevenue({ api, range }) {
  const initial = () => ({ ...range, district: '', search: '', slot: '', sort: 'REVENUE_DESC' });
  const [form, setForm] = useState(initial),
    [query, setQuery] = useState(initial),
    [page, setPage] = useState(0),
    [refresh, setRefresh] = useState(0);
  const [data, setData] = useState(null),
    [options, setOptions] = useState({ districts: [], timeSlots: [] }),
    [busy, setBusy] = useState(true),
    [error, setError] = useState('');
  const apiRef = useRef(api);
  apiRef.current = api;
  useEffect(() => {
    let active = true;
    setBusy(true);
    setError('');
    setData(null);
    const { slot, ...filters } = query,
      params = new URLSearchParams({ ...filters, page });
    if (slot) {
      const [startTime, endTime] = slot.split('|');
      params.set('startTime', startTime);
      params.set('endTime', endTime);
    }
    apiRef
      .current('/analytics/courts?' + params)
      .then((value) => {
        if (active) {
          setData(value);
          setOptions({ districts: value.districts, timeSlots: value.timeSlots });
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
  }, [query, page, refresh]);
  const change = (key, value) => setForm((current) => ({ ...current, [key]: value }));
  function submit(e) {
    e.preventDefault();
    if (!form.from || !form.to || form.from > form.to) {
      setError('Chọn khoảng ngày hóa đơn hợp lệ, Từ ngày không sau Đến ngày.');
      return;
    }
    if ((Date.parse(form.to) - Date.parse(form.from)) / 86400000 >= 3660) {
      setError('Khoảng ngày hóa đơn tối đa 3660 ngày.');
      return;
    }
    setPage(0);
    setQuery({ ...form });
  }
  function reset() {
    const next = initial();
    setForm(next);
    setPage(0);
    setQuery(next);
  }
  return (
    <article className="rd-panel rd-courts" aria-labelledby="court-revenue-title">
      <div className="rd-panel-head">
        <h2 id="court-revenue-title">Doanh thu từng sân</h2>
      </div>
      <form className="rd-court-filters" aria-label="Bộ lọc doanh thu sân" onSubmit={submit}>
        <label className="field">
          Quận / Huyện
          <select
            aria-label="Khu vực sân"
            value={form.district}
            onChange={(e) => change('district', e.target.value)}
          >
            <option value="">Tất cả khu vực</option>
            {options.districts.map((district) => (
              <option key={district} value={district}>
                {district}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          Tên / Mã sân
          <input
            aria-label="Tìm sân"
            maxLength={255}
            placeholder="Nhập tên hoặc mã sân"
            value={form.search}
            onChange={(e) => change('search', e.target.value)}
          />
        </label>
        <label className="field">
          Ngày hóa đơn từ
          <input
            aria-label="Doanh thu sân từ ngày"
            required
            type="date"
            min="0001-01-01"
            max="9998-12-31"
            value={form.from}
            onChange={(e) => change('from', e.target.value)}
          />
        </label>
        <label className="field">
          Ngày hóa đơn đến
          <input
            aria-label="Doanh thu sân đến ngày"
            required
            type="date"
            min="0001-01-01"
            max="9998-12-31"
            value={form.to}
            onChange={(e) => change('to', e.target.value)}
          />
        </label>
        <label className="field">
          Khung giờ chơi
          <select
            aria-label="Khung giờ chơi"
            value={form.slot}
            onChange={(e) => change('slot', e.target.value)}
          >
            <option value="">Tất cả khung giờ</option>
            {options.timeSlots.map((slot) => {
              const key = slot.startTime + '|' + slot.endTime;
              return (
                <option key={key} value={key}>
                  {slot.startTime.slice(0, 5)} – {slot.endTime.slice(0, 5)}
                </option>
              );
            })}
          </select>
        </label>
        <label className="field">
          Sắp xếp
          <select
            aria-label="Sắp xếp doanh thu sân"
            value={form.sort}
            onChange={(e) => change('sort', e.target.value)}
          >
            {sorting.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
        <div className="rd-court-actions">
          <button className="primary" disabled={busy}>
            Lọc doanh thu sân
          </button>
          <button type="button" className="secondary" disabled={busy} onClick={reset}>
            Đặt lại
          </button>
        </div>
      </form>
      {error && (
        <div className="alert error" role="alert">
          {error}{' '}
          <button
            type="button"
            className="secondary"
            disabled={busy}
            onClick={() => setRefresh((value) => value + 1)}
          >
            Thử lại
          </button>
        </div>
      )}
      {busy ? (
        <p className="rd-state" role="status">
          Đang tải doanh thu sân…
        </p>
      ) : (
        data && (
          <>
            <div className="rd-court-summary">
              <span>{data.totalElements} sân</span>
              <span>
                Tổng doanh thu sân: <strong>{money(data.totalRevenue)}</strong>
              </span>
            </div>
            <div className="rd-court-table">
              <table aria-label="Doanh thu từng sân">
                <thead>
                  <tr>
                    <th>Mã sân</th>
                    <th>Tên sân</th>
                    <th>Chi nhánh</th>
                    <th>Quận / Huyện</th>
                    <th>Doanh thu</th>
                  </tr>
                </thead>
                <tbody>
                  {data.courts.map((court) => (
                    <tr key={court.courtId}>
                      <td>{court.courtCode}</td>
                      <td>
                        {court.courtName}
                        {court.archived && <small>Đã lưu trữ</small>}
                      </td>
                      <td>{court.branchName}</td>
                      <td>{court.district}</td>
                      <td>{money(court.revenue)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {!data.courts.length && <p className="rd-state">Không có sân phù hợp với bộ lọc.</p>}
            </div>
            {Number(data.unallocatedRevenue) > 0 && (
              <p className="rd-note">
                Có {money(data.unallocatedRevenue)} tiền sân chưa đủ chi tiết để phân bổ theo sân và
                khung giờ.
              </p>
            )}
            {data.totalPages > 1 && (
              <nav className="rd-court-pagination" aria-label="Phân trang doanh thu sân">
                <button
                  type="button"
                  className="secondary"
                  disabled={busy || page === 0}
                  onClick={() => setPage((value) => value - 1)}
                >
                  Trang trước
                </button>
                <span>
                  Trang {page + 1} / {data.totalPages}
                </span>
                <button
                  type="button"
                  className="secondary"
                  disabled={busy || page + 1 >= data.totalPages}
                  onClick={() => setPage((value) => value + 1)}
                >
                  Trang sau
                </button>
              </nav>
            )}
          </>
        )
      )}
    </article>
  );
}
