import { nextBookingDate } from './bookingTime.js';

export function monthlyDates(month, weekdays, today) {
  if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(month) || month < today.slice(0, 7)) return [];
  const dates = [];
  let date = month === today.slice(0, 7) ? today : `${month}-01`;
  while (date.startsWith(month)) {
    if (weekdays.includes(new Date(date).getUTCDay())) dates.push(date);
    date = nextBookingDate(date);
  }
  return dates;
}

// Chỉ lấy lịch của sân đã chọn, giới hạn số yêu cầu đồng thời khi xem cả tháng.
export async function checkMonth(api, dates, courtId, hours) {
  const rows = [];
  for (let i = 0; i < dates.length; i += 4) {
    const batch = await Promise.all(
      dates.slice(i, i + 4).map(async (date) => {
        const grid = await api(`/public/availability?date=${date}&courtId=${courtId}`, null);
        const slots = grid.courts.find((court) => court.courtId === courtId)?.slots;
        if (!slots || grid.date !== date)
          throw new Error('Không xác minh được lịch sân. Hãy thử lại.');
        let cents = 0;
        for (const hour of hours) {
          const slot = slots.find((item) => item.timeSlotId === hour.id);
          if (!slot?.available) return { date, cents: null };
          if (
            slot.startTime !== hour.startTime ||
            slot.endTime !== hour.endTime ||
            slot.price == null ||
            !Number.isFinite(Number(slot.price))
          ) {
            throw new Error('Giờ hoặc giá sân đã thay đổi. Vui lòng tải lại trang.');
          }
          cents += Math.round(Number(slot.price) * 100);
        }
        return { date, cents };
      }),
    );
    rows.push(...batch);
  }
  return rows;
}
