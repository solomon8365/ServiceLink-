const test = require('node:test');
const assert = require('node:assert/strict');

const {
  assertBookingDateNotPast,
  assertBookingTimeAllowed,
  assertNoDuplicateCustomerBooking,
  assertProviderBookableForSlot,
  buildVerifiedProviderSql,
  getIsoWeekday,
  isAllowedBookingSlot,
  isProviderVerified,
  validateComplaintPayload,
} = require('../src/utils/bookingValidation');

function makeClient(responses) {
  const calls = [];
  return {
    calls,
    async query(sql, params) {
      calls.push({ sql: String(sql), params });
      if (responses.length === 0) throw new Error('Unexpected query: ' + sql);
      const next = responses.shift();
      if (typeof next === 'function') return await next(sql, params);
      return next;
    },
  };
}

test('booking slot validation rejects invalid slots', () => {
  assert.equal(isAllowedBookingSlot('09:00 AM'), true);
  assert.equal(isAllowedBookingSlot('9:00 am'), false); // must match allowed slot format exactly after normalization rules
  assert.throws(() => assertBookingTimeAllowed('10:00 AM'), /invalid/i);
});

test('booking date validation rejects past/invalid dates', () => {
  assert.throws(() => assertBookingDateNotPast('2020-01-01', '2026-03-17'), /past/i);
  assert.throws(() => assertBookingDateNotPast('2026-2-1', '2026-03-17'), /format/i);
  assert.doesNotThrow(() => assertBookingDateNotPast('2026-03-17', '2026-03-17'));
});

test('provider verification helper enforces verified status', () => {
  assert.equal(isProviderVerified({ verification_status: 'verified', user_is_verified: false }), true);
  assert.equal(isProviderVerified({ verification_status: 'pending', user_is_verified: true }), true);
  assert.equal(isProviderVerified({ verification_status: 'pending', user_is_verified: false }), false);
  assert.match(buildVerifiedProviderSql('pp', 'u'), /pp\.verification_status = 'verified'/);
});

test('duplicate active booking is rejected (same customer/service/date/time)', async () => {
  const client = makeClient([
    { rows: [{ id: 'booking-1' }] }, // duplicate found
  ]);
  await assert.rejects(
    () => assertNoDuplicateCustomerBooking(client, {
      customerId: 'c1',
      serviceId: 's1',
      bookingDate: '2026-03-20',
      preferredTime: '09:00 AM',
    }),
    (err) => err.statusCode === 409 && /already have an active booking/i.test(err.message)
  );
  assert.match(client.calls[0].sql, /FROM bookings/);
  assert.deepEqual(client.calls[0].params.slice(0, 4), ['c1', 's1', '2026-03-20', '09:00 AM']);
});

test('unavailable provider date blocks booking', async () => {
  const client = makeClient([
    { rows: [{ id: 'p1', is_active: true, is_verified: true, verification_status: 'verified', is_accepting_bookings: true }] }, // provider lock
    { rows: [{ '?column?': 1 }] }, // unavailable date found
  ]);
  await assert.rejects(
    () => assertProviderBookableForSlot(client, { providerId: 'p1', bookingDate: '2026-03-20', preferredTime: '09:00 AM' }),
    (err) => err.statusCode === 409 && /unavailable on the selected date/i.test(err.message)
  );
  assert.match(client.calls[0].sql, /FOR UPDATE OF u/);
});

test('occupied slot is rejected for concurrent/conflicting booking protection', async () => {
  const client = makeClient([
    { rows: [{ id: 'p1', is_active: true, is_verified: true, verification_status: 'verified', is_accepting_bookings: true }] }, // lock provider
    { rows: [] }, // no unavailable date
    { rows: [{ is_available: true, start_time: '09:00', end_time: '17:00' }] }, // day available
    { rows: [{ id: 'existing-booking' }] }, // slot conflict
  ]);
  await assert.rejects(
    () => assertProviderBookableForSlot(client, { providerId: 'p1', bookingDate: '2026-03-20', preferredTime: '09:00 AM' }),
    (err) => err.statusCode === 409 && /no longer available/i.test(err.message)
  );
  assert.match(client.calls[3].sql, /status IN \('Pending', 'Accepted', 'In Progress'\)/);
});

test('unverified provider cannot be publicly bookable', async () => {
  const client = makeClient([
    { rows: [{ id: 'p1', is_active: true, is_verified: false, verification_status: 'pending', is_accepting_bookings: true }] },
  ]);
  await assert.rejects(
    () => assertProviderBookableForSlot(client, { providerId: 'p1', bookingDate: '2026-03-20', preferredTime: '09:00 AM' }),
    (err) => err.statusCode === 409 && /not verified/i.test(err.message)
  );
});

test('complaint validation enforces subject/description limits', () => {
  assert.throws(() => validateComplaintPayload({ subject: 'Hi', description: 'Too short' }), /subject/i);
  assert.throws(() => validateComplaintPayload({ subject: 'Valid subject', description: 'short' }), /description/i);
  const ok = validateComplaintPayload({ subject: '  Valid subject  ', description: '  This is a valid complaint description.  ' });
  assert.equal(ok.subject, 'Valid subject');
  assert.match(ok.description, /valid complaint/);
});

test('weekday helper maps Sunday to ISO 7', () => {
  assert.equal(getIsoWeekday('2026-03-15'), 7); // Sunday
  assert.equal(getIsoWeekday('2026-03-16'), 1); // Monday
});
