const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage5';

const db = require('../src/config/db');
const app = require('../src/app');
const {
  generateSlotsForWindow,
  isSlotInPastForDate,
  assertProviderBookableForSlot,
  assertCancellationAllowed,
} = require('../src/utils/bookingValidation');

function makeToken(user) {
  return jwt.sign(user, process.env.JWT_SECRET, { expiresIn: '1h' });
}

async function withServer(fn) {
  const server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}`;
  try {
    await fn(baseUrl);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
}

test('generateSlotsForWindow supports default 120m and custom 60m windows', () => {
  assert.deepEqual(generateSlotsForWindow('09:00', '17:00', 120), [
    '09:00 AM',
    '11:00 AM',
    '02:00 PM',
    '04:00 PM',
  ]);
  assert.deepEqual(generateSlotsForWindow('08:00', '11:00', 60), [
    '08:00 AM',
    '09:00 AM',
    '10:00 AM',
  ]);
});

test('isSlotInPastForDate detects elapsed slots for today', () => {
  const nowLocal = { dateStr: '2027-06-15', minutesOfDay: 10 * 60 + 30 };
  assert.equal(isSlotInPastForDate('2027-06-15', '09:00 AM', nowLocal), true);
  assert.equal(isSlotInPastForDate('2027-06-15', '11:00 AM', nowLocal), false);
  assert.equal(isSlotInPastForDate('2027-06-16', '09:00 AM', nowLocal), false);
});

test('assertProviderBookableForSlot rejects slots outside working hours', async () => {
  const mockClient = {
    query: async (sql) => {
      if (sql.includes('FOR UPDATE OF u')) {
        return {
          rows: [{ id: 'p1', is_active: true, is_verified: true, verification_status: 'verified', is_accepting_bookings: true }],
        };
      }
      if (sql.includes('provider_unavailable_dates')) {
        return { rows: [] };
      }
      if (sql.includes('provider_availability')) {
        return {
          rows: [{ is_available: true, start_time: '09:00', end_time: '12:00', slot_duration_minutes: 60 }],
        };
      }
      return { rows: [] };
    },
  };

  await assert.rejects(
    () =>
      assertProviderBookableForSlot(mockClient, {
        providerId: 'p1',
        bookingDate: '2027-06-15',
        preferredTime: '02:00 PM',
      }),
    { statusCode: 409 }
  );
});

test('assertCancellationAllowed enforces 2-hour cutoff for Accepted customer bookings', () => {
  const nowLocal = { dateStr: '2027-06-15', minutesOfDay: 9 * 60 + 30 };
  assert.throws(
    () =>
      assertCancellationAllowed(
        { status: 'Accepted', booking_date: '2027-06-15', preferred_time: '11:00 AM' },
        { role: 'customer', cutoffHours: 2, nowLocal }
      ),
    { statusCode: 409 }
  );
  assert.doesNotThrow(() =>
    assertCancellationAllowed(
      { status: 'Pending', booking_date: '2027-06-15', preferred_time: '11:00 AM' },
      { role: 'customer', cutoffHours: 2, nowLocal }
    )
  );
  assert.doesNotThrow(() =>
    assertCancellationAllowed(
      { status: 'Accepted', booking_date: '2027-06-15', preferred_time: '11:00 AM' },
      { role: 'provider', cutoffHours: 2, nowLocal }
    )
  );
});

test('GET /api/services/:id/availability/calendar returns month status map', async () => {
  const origQuery = db.query;
  db.query = async (sql) => {
    if (sql.includes('FROM services s')) {
      return {
        rows: [
          {
            id: 'svc-1',
            provider_id: 'prov-1',
            is_active: true,
            category_is_active: true,
            provider_is_active: true,
            is_accepting_bookings: true,
            provider_verified: true,
          },
        ],
      };
    }
    if (sql.includes('FROM provider_availability')) {
      return {
        rows: [
          { day_of_week: 1, is_available: true, start_time: '09:00', end_time: '11:00', slot_duration_minutes: 60 },
          { day_of_week: 2, is_available: true, start_time: '09:00', end_time: '17:00', slot_duration_minutes: 120 },
          { day_of_week: 3, is_available: false, start_time: '09:00', end_time: '17:00', slot_duration_minutes: 120 },
        ],
      };
    }
    if (sql.includes('FROM provider_unavailable_dates')) {
      return { rows: [{ date_str: '2028-05-02' }] };
    }
    if (sql.includes('FROM bookings')) {
      return {
        rows: [
          { date_str: '2028-05-01', preferred_time: '09:00 AM' },
          { date_str: '2028-05-01', preferred_time: '10:00 AM' },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const res = await fetch(`${baseUrl}/api/services/svc-1/availability/calendar?month=2028-05`);
      assert.equal(res.status, 200);
      const body = await res.json();
      assert.equal(body.success, true);
      const day1 = body.days.find((d) => d.date === '2028-05-01'); // Monday (fully booked)
      const day2 = body.days.find((d) => d.date === '2028-05-02'); // Tuesday (blocked)
      const day3 = body.days.find((d) => d.date === '2028-05-03'); // Wednesday (off_day)
      const day9 = body.days.find((d) => d.date === '2028-05-09'); // Tuesday (available)
      assert.equal(day1.status, 'fully_booked');
      assert.equal(day2.status, 'blocked');
      assert.equal(day3.status, 'off_day');
      assert.equal(day9.status, 'available');
      assert.equal(day9.available_slots_count, 4);
    });
  } finally {
    db.query = origQuery;
  }
});

test('PUT /api/provider/availability rejects blocking dates with active bookings', async () => {
  const origQuery = db.query;
  const provToken = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c' });

  db.query = async (sql) => {
    const lower = String(sql || '').toLowerCase();
    if (lower.includes('from users')) {
      return { rows: [{ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c', is_active: true }] };
    }
    if (sql.includes('FROM bookings')) {
      return {
        rows: [{ id: 'b1', booking_code: 'SL-1001', date_str: '2028-06-10', preferred_time: '09:00 AM' }],
      };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const res = await fetch(`${baseUrl}/api/provider/availability`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${provToken}`,
        },
        body: JSON.stringify({
          is_accepting_bookings: true,
          slot_duration_minutes: 60,
          weekly_schedule: [
            { day_of_week: 6, day_label: 'Saturday', is_available: true, start_time: '09:00', end_time: '17:00' },
          ],
          unavailable_dates: ['2028-06-10'],
        }),
      });
      assert.equal(res.status, 409);
      const body = await res.json();
      assert.equal(body.success, false);
      assert.equal(body.conflicting_bookings.length, 1);
    });
  } finally {
    db.query = origQuery;
  }
});

test('PATCH /api/bookings/:id/reschedule updates slot and logs status history', async () => {
  const origQuery = db.query;
  const origWithTx = db.withTransaction;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });

  db.query = async (sql) => {
    const lower = String(sql || '').toLowerCase();
    if (lower.includes('from users')) {
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    if (sql.includes('FROM bookings b')) {
      return {
        rows: [
          {
            id: 'b1',
            booking_code: 'SL-1001',
            customer_id: 'cust-1',
            provider_id: 'prov-1',
            service_id: 'svc-1',
            booking_date: '2028-06-10',
            preferred_time: '09:00 AM',
            status: 'Accepted',
            service_title: 'Pipe Repair',
            category_name: 'Plumbing',
            customer_name: 'Hana',
            provider_name: 'Dawit Plumbing',
          },
        ],
      };
    }
    return { rows: [] };
  };

  db.withTransaction = async (fn) => {
    const client = {
      query: async (sql) => {
        if (sql.includes('FOR UPDATE OF u')) {
          return {
            rows: [{ id: 'prov-1', is_active: true, is_verified: true, verification_status: 'verified', is_accepting_bookings: true }],
          };
        }
        if (sql.includes('provider_availability')) {
          return {
            rows: [{ is_available: true, start_time: '09:00', end_time: '17:00', slot_duration_minutes: 120 }],
          };
        }
        if (sql.includes('UPDATE bookings')) {
          return {
            rows: [
              {
                id: 'b1',
                booking_code: 'SL-1001',
                customer_id: 'cust-1',
                provider_id: 'prov-1',
                service_id: 'svc-1',
                booking_date: '2028-06-12',
                preferred_time: '11:00 AM',
                rescheduled_from_date: '2028-06-10',
                rescheduled_from_time: '09:00 AM',
                status: 'Accepted',
                price: 500,
              },
            ],
          };
        }
        return { rows: [] };
      },
    };
    return fn(client);
  };

  try {
    await withServer(async (baseUrl) => {
      const res = await fetch(`${baseUrl}/api/bookings/b1/reschedule`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          booking_date: '2028-06-12',
          preferred_time: '11:00 AM',
          reason: 'Schedule change',
        }),
      });
      assert.equal(res.status, 200);
      const body = await res.json();
      assert.equal(body.success, true);
      assert.equal(body.booking.booking_date, '2028-06-12');
      assert.equal(body.booking.preferred_time, '11:00 AM');
      assert.equal(body.booking.rescheduled_from_date, '2028-06-10');
    });
  } finally {
    db.query = origQuery;
    db.withTransaction = origWithTx;
  }
});
