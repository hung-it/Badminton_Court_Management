import React, { useState } from 'react';
import {
  courtLabel,
  shortTime,
  surfaceLabel,
  compareCourtNumbers,
} from './lib/bookingPresentation';
import { venueKey } from './lib/courtSelection';
import { checkMonth, monthlyDates } from './lib/monthlyBooking';
import './monthly-booking.css';

const weekdays = [1, 2, 3, 4, 5, 6, 0];
const weekdayName = (day) => (day ? `Thứ ${day + 1}` : 'Chủ nhật');
const toggle = (items, value) =>
  items.includes(value) ? items.filter((item) => item !== value) : [...items, value];

export default function MonthlyBooking({
  courts,
  venues,
  slots,
  today,
  initialDate,
  api,
  money,
  busy,
  setBusy,
  loggedIn,
  onBook,
}) {
  const [month, setMonth] = useState((initialDate >= today ? initialDate : today).slice(0, 7));
  const [venue, setVenue] = useState('');
  const [courtId, setCourtId] = useState('');
  const [days, setDays] = useState([]);
  const [slotIds, setSlotIds] = useState([]);
  const [preview, setPreview] = useState([]);
  const [error, setError] = useState('');
  const options = courts.filter((item) => venueKey(item) === venue).sort(compareCourtNumbers);
  const court = options.find((item) => item.id === courtId);
  const hours = slots.filter((slot) => slotIds.includes(slot.id));
  const dates = monthlyDates(month, days, today);
  const free = preview.filter((row) => row.cents !== null);
  const total = free.reduce((sum, row) => sum + row.cents, 0) / 100;
  const ready = court && dates.length && hours.length;

  function resetPreview() {
    setPreview([]);
    setError('');
  }

  async function checkOrBook() {
    if (!ready || busy) return;
    setBusy(true);
    setError('');
    try {
      const rows = await checkMonth(api, dates, courtId, hours);
      setPreview(rows);
      if (!preview.length || !free.length) return;
      if (
        rows.length !== preview.length ||
        rows.some(
          (row, index) => row.date !== preview[index].date || row.cents !== preview[index].cents,
        )
      ) {
        setError('Lịch trống hoặc giá vừa thay đổi. Hãy xem lại trước khi đặt.');
        return;
      }
      const details = free.flatMap(({ date }) =>
        hours.map(({ id }) => ({
          bookingDate: date,
          courtId,
          timeSlotId: id,
        })),
      );
      await onBook(court, details);
    } catch (reason) {
      setPreview([]);
      setError(
        reason.status === 409
          ? 'Có khung giờ vừa được đặt. Vui lòng kiểm tra lại lịch tháng.'
          : reason.message,
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="customer-search-panel monthly-booking" aria-label="Lịch cố định">
      <h2>Đặt sân cố định theo tháng</h2>
      <p>
        Chọn một sân và khung giờ lặp lại mỗi tuần. Với tháng hiện tại, lịch bắt đầu từ hôm nay.
      </p>
      <fieldset disabled={busy} onChange={resetPreview}>
        <div className="monthly-fields">
          <label>
            Tháng chơi
            <input
              type="month"
              min={today.slice(0, 7)}
              value={month}
              onChange={(event) => setMonth(event.target.value)}
            />
          </label>
          <label>
            Chi nhánh
            <select
              value={venue}
              onChange={(event) => {
                setVenue(event.target.value);
                setCourtId('');
              }}
            >
              <option value="">Chọn chi nhánh</option>
              {venues.map((item) => (
                <option key={venueKey(item)} value={venueKey(item)}>
                  {item.branchName || item.name} · {item.district}
                </option>
              ))}
            </select>
          </label>
          <label>
            Sân cố định
            <select
              value={courtId}
              disabled={!venue}
              onChange={(event) => setCourtId(event.target.value)}
            >
              <option value="">Chọn sân</option>
              {options.map((item) => (
                <option key={item.id} value={item.id}>
                  {courtLabel(item)} · {surfaceLabel(item.type)}
                </option>
              ))}
            </select>
          </label>
        </div>
        <fieldset>
          <legend>Ngày chơi trong tuần</legend>
          {weekdays.map((day) => (
            <button
              type="button"
              key={day}
              aria-pressed={days.includes(day)}
              onClick={() => {
                resetPreview();
                setDays(toggle(days, day));
              }}
            >
              {weekdayName(day)}
            </button>
          ))}
        </fieldset>
        <fieldset>
          <legend>Khung giờ mỗi buổi</legend>
          {slots.map((slot) => (
            <button
              type="button"
              key={slot.id}
              aria-pressed={slotIds.includes(slot.id)}
              onClick={() => {
                resetPreview();
                setSlotIds(toggle(slotIds, slot.id));
              }}
            >
              {shortTime(slot.startTime)} – {shortTime(slot.endTime)}
            </button>
          ))}
        </fieldset>
      </fieldset>
      <div aria-live="polite">
        {!venues.length || !slots.length ? (
          <p>Chưa có sân hoặc khung giờ. Hãy tải lại trang.</p>
        ) : (
          days.length > 0 &&
          !dates.length && <p>Không còn ngày phù hợp. Hãy chọn tháng hoặc thứ khác.</p>
        )}
        {preview.length > 0 && (
          <>
            <h3>
              Đủ giờ cho {free.length}/{preview.length} buổi
            </h3>
            <div className="monthly-dates">
              {preview.map(({ date, cents }) => (
                <div key={date} className={cents === null ? 'unavailable' : ''}>
                  <strong>
                    {weekdayName(new Date(date).getUTCDay())} · {date.slice(8)}/{date.slice(5, 7)}
                  </strong>
                  {cents === null ? 'Không đủ giờ trống' : money(cents / 100)}
                </div>
              ))}
            </div>
            {free.length < preview.length && (
              <p>Buổi thiếu giờ trống hoặc đã bắt đầu sẽ được bỏ qua toàn bộ.</p>
            )}
          </>
        )}
      </div>
      {error && <p role="alert">{error}</p>}
      <div className="monthly-actions">
        <strong>
          {preview.length
            ? `Tạm tính trước ưu đãi · ${money(total)}`
            : `${dates.length} buổi dự kiến`}
        </strong>
        <button
          type="button"
          className="customer-button customer-button-primary"
          disabled={!ready || busy}
          onClick={checkOrBook}
        >
          {busy
            ? 'Đang kiểm tra…'
            : !preview.length
              ? 'Kiểm tra lịch tháng'
              : !free.length
                ? 'Kiểm tra lại'
                : `${loggedIn ? 'Đặt' : 'Đăng nhập để đặt'} ${free.length} buổi còn trống`}
        </button>
      </div>
    </section>
  );
}
