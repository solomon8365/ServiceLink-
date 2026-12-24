const DEFAULT_BOOKING_SLOTS = ['09:00 AM', '11:00 AM', '02:00 PM', '04:00 PM'];
const ACTIVE_BOOKING_STATUSES = ['Pending', 'Accepted', 'In Progress'];
const VALID_SLOT_DURATIONS = new Set([30, 60, 90, 120, 180]);
const DEFAULT_TIMEZONE = process.env.APP_TIMEZONE || 'Africa/Addis_Ababa';
const CANCELLATION_CUTOFF_HOURS = 2;

function getLocalNow(timeZone = DEFAULT_TIMEZONE) {
  try {
    const now = new Date();
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    }).formatToParts(now);
    const map = {};
    for (const p of parts) map[p.type] = p.value;
    const hour = Number(map.hour === '24' ? 0 : map.hour);
    const minute = Number(map.minute || 0);
    return {
      dateStr: `${map.year}-${map.month}-${map.day}`,
      minutesOfDay: hour * 60 + minute,
    };
  } catch {
    const now = new Date();
    return {
      dateStr: now.toISOString().slice(0, 10),
      minutesOfDay: now.getUTCHours() * 60 + now.getUTCMinutes(),
    };
  }
}

function parseTimeToMinutes(value) {
  const raw = String(value || '').trim().toUpperCase().replace(/\s+/g, ' ');
  if (!raw) return null;

  const match12 = raw.match(/^(\d{1,2}):(\d{2})\s*(AM|PM)$/);
  if (match12) {
    let h = Number(match12[1]);
    const m = Number(match12[2]);
    const period = match12[3];
    if (h < 1 || h > 12 || m < 0 || m > 59) return null;
    if (period === 'AM') {
      if (h === 12) h = 0;
    } else if (h !== 12) {
      h += 12;
    }
    return h * 60 + m;
  }

  const match24 = raw.match(/^(\d{1,2}):(\d{2})$/);
  if (match24) {
    const h = Number(match24[1]);
    const m = Number(match24[2]);
    if (h < 0 || h > 23 || m < 0 || m > 59) return null;
    return h * 60 + m;
  }

  return null;
}

function formatMinutesToSlotLabel(totalMinutes) {
  const mins = Number(totalMinutes);
  if (!Number.isFinite(mins) || mins < 0 || mins >= 24 * 60) return '';
  const h24 = Math.floor(mins / 60);
  const m = mins % 60;
  const period = h24 >= 12 ? 'PM' : 'AM';
  let h12 = h24 % 12;
  if (h12 === 0) h12 = 12;
  return `${String(h12).padStart(2, '0')}:${String(m).padStart(2, '0')} ${period}`;
}

function generateSlotsForWindow(startTime, endTime, durationMinutes = 120) {
  const start = parseTimeToMinutes(startTime);
  const end = parseTimeToMinutes(endTime);
  const duration = VALID_SLOT_DURATIONS.has(Number(durationMinutes)) ? Number(durationMinutes) : 120;
  if (start === null || end === null || start >= end) return [];

  if (start === 540 && end === 1020 && duration === 120) {
    return [...DEFAULT_BOOKING_SLOTS];
  }

  const slots = [];
  for (let cur = start; cur + duration <= end && slots.length < 48; cur += duration) {
    slots.push(formatMinutesToSlotLabel(cur));
  }
  return slots;
}

function isSlotInPastForDate(bookingDate, slotLabel, nowLocal = getLocalNow()) {
  if (!isValidIsoDate(bookingDate)) return true;
  if (bookingDate < nowLocal.dateStr) return true;
  if (bookingDate > nowLocal.dateStr) return false;
  const slotMinutes = parseTimeToMinutes(slotLabel);
  if (slotMinutes === null) return true;
  return slotMinutes <= nowLocal.minutesOfDay;
}

function isValidIsoDate(value) {
  const raw = String(value || '').trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(raw)) return false;
  const dt = new Date(`${raw}T00:00:00Z`);
  if (Number.isNaN(dt.getTime())) return false;
  return dt.toISOString().slice(0, 10) === raw;
}

function normalizeSlotLabel(value) {
  return String(value || '').trim().replace(/\s+/g, ' ').toUpperCase();
}

function isAllowedBookingSlot(value) {
  const normalized = normalizeSlotLabel(value);
  return DEFAULT_BOOKING_SLOTS.some((slot) => normalizeSlotLabel(slot) === normalized);
}

function isValidDynamicSlotFormat(value) {
  const normalized = normalizeSlotLabel(value);
  return /^\d{2}:\d{2}\s+(AM|PM)$/.test(normalized) && parseTimeToMinutes(normalized) !== null;
}

function assertValidSlotFormat(requestedTime) {
  if (!isValidDynamicSlotFormat(requestedTime)) {
    const err = new Error('Selected time slot is invalid. Please choose an available slot.');
    err.statusCode = 400;
    throw err;
  }
}

function getIsoWeekday(dateStr) {
  const jsDay = new Date(`${dateStr}T00:00:00Z`).getUTCDay(); // 0 Sun..6 Sat
  return jsDay === 0 ? 7 : jsDay; // 1 Mon..7 Sun
}

function assertBookingTimeAllowed(requestedTime) {
  if (!isAllowedBookingSlot(requestedTime)) {
    const err = new Error('Selected time slot is invalid. Please choose an available slot.');
    err.statusCode = 400;
    throw err;
  }
}

function assertBookingDateNotPast(bookingDate, todayStr) {
  if (!isValidIsoDate(bookingDate)) {
    const err = new Error('Invalid booking_date format (YYYY-MM-DD).');
    err.statusCode = 400;
    throw err;
  }
  if (bookingDate < todayStr) {
    const err = new Error('Booking date cannot be in the past.');
    err.statusCode = 400;
    throw err;
  }
}

function isProviderVerified(providerProfileRow) {
  if (!providerProfileRow) return false;
  return (
    providerProfileRow.verification_status === 'verified' ||
    providerProfileRow.user_is_verified === true ||
    providerProfileRow.is_verified === true
  );
}

function buildVerifiedProviderSql(alias = 'pp', userAlias = 'u') {
  return `(${alias}.verification_status = 'verified' OR ${userAlias}.is_verified = TRUE)`;
}

function validateComplaintPayload({ subject, description }) {
  const cleanSubject = String(subject || '').trim();
  const cleanDescription = String(description || '').trim();
  if (cleanSubject.length < 5 || cleanSubject.length > 160) {
    const err = new Error('Complaint subject must be between 5 and 160 characters.');
    err.statusCode = 400;
    throw err;
  }
  if (cleanDescription.length < 10 || cleanDescription.length > 4000) {
    const err = new Error('Complaint description must be between 10 and 4000 characters.');
    err.statusCode = 400;
    throw err;
  }
  return { subject: cleanSubject, description: cleanDescription };
}

async function getServiceBookingContext(client, serviceId) {
  const { rows } = await client.query(
    `SELECT s.id, s.title, s.price, s.provider_id, s.is_active, s.category_id,
            COALESCE(s.moderation_status, 'approved') AS moderation_status,
            c.name AS category_name, c.is_active AS category_is_active,
            u.full_name AS provider_name, u.is_active AS provider_is_active, u.is_verified AS provider_user_verified,
            pp.verification_status, pp.is_accepting_bookings, pp.user_id AS provider_profile_user_id
     FROM services s
     JOIN categories c ON c.id = s.category_id
     JOIN users u ON u.id = s.provider_id
     LEFT JOIN provider_profiles pp ON pp.user_id = s.provider_id
     WHERE s.id = $1`,
    [serviceId]
  );
  return rows[0] || null;
}

async function assertProviderBookableForSlot(
  client,
  { providerId, bookingDate, preferredTime, excludeBookingId = null }
) {
  const providerLock = await client.query(
    `SELECT u.id, u.is_active, u.is_verified,
            pp.verification_status, pp.is_accepting_bookings
     FROM users u
     LEFT JOIN provider_profiles pp ON pp.user_id = u.id
     WHERE u.id = $1 AND u.role = 'provider'
     FOR UPDATE OF u`,
    [providerId]
  );
  if (providerLock.rows.length === 0) {
    const err = new Error('Selected provider was not found.');
    err.statusCode = 404;
    throw err;
  }
  const provider = providerLock.rows[0];
  if (!provider.is_active) {
    const err = new Error('This provider account is not active.');
    err.statusCode = 409;
    throw err;
  }
  if (!isProviderVerified({ verification_status: provider.verification_status, user_is_verified: provider.is_verified })) {
    const err = new Error('This provider is not verified for public bookings.');
    err.statusCode = 409;
    throw err;
  }
  if (!provider.is_accepting_bookings) {
    const err = new Error('This provider is not currently accepting new bookings.');
    err.statusCode = 409;
    throw err;
  }

  const blockedRes = await client.query(
    `SELECT 1 FROM provider_unavailable_dates WHERE provider_id = $1 AND unavailable_date = $2`,
    [providerId, bookingDate]
  );
  if (blockedRes.rows.length > 0) {
    const err = new Error('Provider is unavailable on the selected date.');
    err.statusCode = 409;
    throw err;
  }

  const isoDay = getIsoWeekday(bookingDate);
  const dayRes = await client.query(
    `SELECT is_available, start_time, end_time,
            COALESCE(slot_duration_minutes, 120) AS slot_duration_minutes
     FROM provider_availability
     WHERE provider_id = $1 AND day_of_week = $2`,
    [providerId, isoDay]
  );
  if (dayRes.rows.length === 0 || !dayRes.rows[0].is_available) {
    const err = new Error('Provider is not available on the selected day.');
    err.statusCode = 409;
    throw err;
  }

  const day = dayRes.rows[0];
  const validDaySlots = generateSlotsForWindow(day.start_time, day.end_time, day.slot_duration_minutes);
  const normalizedRequested = normalizeSlotLabel(preferredTime);
  const matchesWindow = validDaySlots.some(
    (slot) => normalizeSlotLabel(slot) === normalizedRequested
  );
  if (!matchesWindow) {
    const err = new Error('Selected time slot is outside the provider working hours.');
    err.statusCode = 409;
    throw err;
  }

  const conflictParams = [providerId, bookingDate, normalizedRequested];
  let excludeSql = '';
  if (excludeBookingId) {
    conflictParams.push(excludeBookingId);
    excludeSql = ` AND id <> $${conflictParams.length}`;
  }
  const slotConflict = await client.query(
    `SELECT id FROM bookings
     WHERE provider_id = $1
       AND booking_date = $2
       AND UPPER(TRIM(preferred_time)) = $3
       AND status IN ('Pending', 'Accepted', 'In Progress')${excludeSql}
     LIMIT 1`,
    conflictParams
  );
  if (slotConflict.rows.length > 0) {
    const err = new Error('Selected time slot is no longer available.');
    err.statusCode = 409;
    throw err;
  }

  return { provider, day };
}

async function assertNoDuplicateCustomerBooking(
  client,
  { customerId, serviceId, bookingDate, preferredTime, excludeBookingId = null }
) {
  const params = [customerId, serviceId, bookingDate, normalizeSlotLabel(preferredTime)];
  let excludeSql = '';
  if (excludeBookingId) {
    params.push(excludeBookingId);
    excludeSql = ` AND id <> $${params.length}`;
  }
  const dupRes = await client.query(
    `SELECT id FROM bookings
     WHERE customer_id = $1
       AND service_id = $2
       AND booking_date = $3
       AND UPPER(TRIM(preferred_time)) = $4
       AND status IN ('Pending', 'Accepted', 'In Progress')${excludeSql}
     LIMIT 1`,
    params
  );
  if (dupRes.rows.length > 0) {
    const err = new Error('You already have an active booking for this service at the selected time.');
    err.statusCode = 409;
    throw err;
  }
}

function assertCancellationAllowed(
  bookingRow,
  { role = 'customer', cutoffHours = CANCELLATION_CUTOFF_HOURS, nowLocal = getLocalNow() } = {}
) {
  const status = String(bookingRow?.status || '');
  if (role === 'provider') {
    if (status !== 'Accepted') {
      const err = new Error('Only Accepted bookings can be cancelled by the provider.');
      err.statusCode = 409;
      throw err;
    }
    return;
  }

  if (!['Pending', 'Accepted'].includes(status)) {
    const err = new Error('Only Pending or Accepted bookings can be cancelled.');
    err.statusCode = 409;
    throw err;
  }

  if (status === 'Accepted') {
    const dateStr =
      bookingRow.booking_date instanceof Date
        ? bookingRow.booking_date.toISOString().slice(0, 10)
        : String(bookingRow.booking_date || '').slice(0, 10);
    const slotMins = parseTimeToMinutes(bookingRow.preferred_time);
    if (isValidIsoDate(dateStr) && slotMins !== null) {
      if (dateStr < nowLocal.dateStr) {
        const err = new Error('Past bookings cannot be cancelled.');
        err.statusCode = 409;
        throw err;
      }
      if (dateStr === nowLocal.dateStr && slotMins - nowLocal.minutesOfDay < cutoffHours * 60) {
        const err = new Error(
          `Accepted bookings cannot be cancelled within ${cutoffHours} hours of the scheduled start time.`
        );
        err.statusCode = 409;
        throw err;
      }
    }
  }
}

function isPubliclyVisibleProviderRow(row) {
  return Boolean(row) && row.provider_is_active !== false && row.category_is_active !== false && isProviderVerified({
    verification_status: row.verification_status,
    user_is_verified: row.provider_user_verified,
  });
}

module.exports = {
  DEFAULT_BOOKING_SLOTS,
  ACTIVE_BOOKING_STATUSES,
  VALID_SLOT_DURATIONS,
  CANCELLATION_CUTOFF_HOURS,
  getLocalNow,
  parseTimeToMinutes,
  formatMinutesToSlotLabel,
  generateSlotsForWindow,
  isSlotInPastForDate,
  isValidIsoDate,
  normalizeSlotLabel,
  isAllowedBookingSlot,
  isValidDynamicSlotFormat,
  assertValidSlotFormat,
  getIsoWeekday,
  assertBookingTimeAllowed,
  assertBookingDateNotPast,
  isProviderVerified,
  buildVerifiedProviderSql,
  validateComplaintPayload,
  getServiceBookingContext,
  assertProviderBookableForSlot,
  assertNoDuplicateCustomerBooking,
  assertCancellationAllowed,
  isPubliclyVisibleProviderRow,
};
