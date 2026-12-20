import test from 'node:test';
import assert from 'node:assert/strict';
import { checkMonth, monthlyDates } from './src/lib/monthlyBooking.js';

test('Thứ 2, 4, 6 trong tháng 1, không lấn sang tháng 2', () => {
  const dates = monthlyDates('2027-01', [1, 3, 5], '2026-12-19');
  assert.deepEqual(
    dates.map((date) => Number(date.slice(-2))),
    [1, 4, 6, 8, 11, 13, 15, 18, 20, 22, 25, 27, 29],
  );
});

test('Loại ngày đã qua, giữ hôm nay và ngày nhuận theo lịch Việt Nam', () => {
  assert.deepEqual(monthlyDates('2028-02', [2, 0], '2028-02-27'), ['2028-02-27', '2028-02-29']);
  assert.deepEqual(monthlyDates('2028-01', [2], '2028-02-27'), []);
  assert.deepEqual(monthlyDates('', [2], '2028-02-27'), []);
  assert.deepEqual(monthlyDates('2028-02', [], '2028-02-27'), []);
});

test('Giữ đúng sân và toàn bộ giờ trong một buổi, cộng giá từng khung', async () => {
  const hours = [
    { id: 'a', startTime: '08:00', endTime: '09:00' },
    { id: 'b', startTime: '09:00', endTime: '10:00' },
  ];
  const dates = ['2027-01-04', '2027-01-06'];
  const api = async (path) => {
    const params = new URL(path, 'http://localhost').searchParams;
    assert.equal(params.get('courtId'), 'court2');
    const date = params.get('date');
    const slots = hours.map((hour) => ({
      ...hour,
      timeSlotId: hour.id,
      available: true,
      price: hour.id === 'a' ? 90000 : 120000,
    }));
    return {
      date,
      courts: [
        { courtId: 'court1', slots },
        { courtId: 'court2', slots: [slots[0], { ...slots[1], available: date === dates[0] }] },
      ],
    };
  };
  assert.deepEqual(await checkMonth(api, dates, 'court2', hours), [
    { date: dates[0], cents: 21000000 },
    { date: dates[1], cents: null },
  ]);
  await assert.rejects(
    checkMonth(
      async () => {
        throw Error('offline');
      },
      dates,
      'court2',
      hours,
    ),
  );
});
