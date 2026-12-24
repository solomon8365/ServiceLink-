const db = require('../config/db');
const { buildVerifiedProviderSql } = require('../utils/bookingValidation');

const EARTH_RADIUS_KM = 6371;
const MIN_RADIUS_KM = 0.5;
const MAX_RADIUS_KM = 100;
const DEFAULT_RADIUS_KM = 10;

function createHttpError(statusCode, message) {
  const err = new Error(message);
  err.statusCode = statusCode;
  return err;
}

function parseCoordinate(raw, min, max, label) {
  if (raw === undefined || raw === null || String(raw).trim() === '') {
    throw createHttpError(400, `${label} is required.`);
  }
  const value = Number(raw);
  if (!Number.isFinite(value) || value < min || value > max) {
    throw createHttpError(400, `${label} must be a valid number between ${min} and ${max}.`);
  }
  return value;
}

function validateCoordinates(latitude, longitude) {
  return {
    latitude: parseCoordinate(latitude, -90, 90, 'Latitude'),
    longitude: parseCoordinate(longitude, -180, 180, 'Longitude'),
  };
}

function validateRadius(rawRadius, fallback = DEFAULT_RADIUS_KM) {
  if (rawRadius === undefined || rawRadius === null || String(rawRadius).trim() === '') {
    return fallback;
  }
  const value = Number(rawRadius);
  if (!Number.isFinite(value) || value < MIN_RADIUS_KM || value > MAX_RADIUS_KM) {
    throw createHttpError(400, `Radius must be between ${MIN_RADIUS_KM} and ${MAX_RADIUS_KM} km.`);
  }
  return value;
}

function toRadians(deg) {
  return (deg * Math.PI) / 180;
}

/**
 * Computes straight-line (great-circle) distance in kilometers using the Haversine formula.
 */
function haversineDistanceKm(lat1, lng1, lat2, lng2) {
  const dLat = toRadians(lat2 - lat1);
  const dLng = toRadians(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRadians(lat1)) * Math.cos(toRadians(lat2)) *
    Math.sin(dLng / 2) * Math.sin(dLng / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Number((EARTH_RADIUS_KM * c).toFixed(2));
}

function buildBoundingBox(lat, lng, radiusKm) {
  const latDelta = radiusKm / 111.045;
  const cosLat = Math.max(0.01, Math.abs(Math.cos(toRadians(lat))));
  const lngDelta = radiusKm / (111.045 * cosLat);
  return {
    minLat: Math.max(-90, lat - latDelta),
    maxLat: Math.min(90, lat + latDelta),
    minLng: Math.max(-180, lng - lngDelta),
    maxLng: Math.min(180, lng + lngDelta),
  };
}

function formatNearbyProviderRow(row, distanceKm) {
  return {
    id: row.id,
    user_id: row.id,
    name: row.provider_name || '',
    business_name: row.provider_name || '',
    avatar_url: row.avatar_url || null,
    specialty: row.specialty || '',
    description: row.bio || '',
    location: row.location || '',
    latitude: Number(row.latitude),
    longitude: Number(row.longitude),
    distance_km: distanceKm,
    distance_type: 'straight_line',
    rating: Number(row.average_rating || 0),
    review_count: Number(row.total_reviews || 0),
    completed_jobs: Number(row.completed_jobs || 0),
    verification_status: row.verification_status || (row.provider_verified ? 'verified' : 'pending'),
    is_verified: Boolean(row.provider_verified),
    is_accepting_bookings: row.is_accepting_bookings !== false,
    active_service_count: Number(row.active_service_count || 0),
    primary_service_id: row.primary_service_id || null,
    primary_service_title: row.primary_service_title || null,
    primary_service_price: row.primary_service_price !== null && row.primary_service_price !== undefined
      ? Number(row.primary_service_price)
      : null,
  };
}

async function findNearbyProviders({ latitude, longitude, radiusKm = DEFAULT_RADIUS_KM, categoryId = '', search = '', limit = 100 }) {
  const coords = validateCoordinates(latitude, longitude);
  const safeRadius = validateRadius(radiusKm, DEFAULT_RADIUS_KM);
  const safeLimit = Math.min(100, Math.max(1, Number.parseInt(limit, 10) || 100));
  const box = buildBoundingBox(coords.latitude, coords.longitude, safeRadius);
  const verifiedSql = buildVerifiedProviderSql('pp', 'u');

  const conditions = [
    "u.role = 'provider'",
    'u.is_active = TRUE',
    verifiedSql,
    'COALESCE(pp.is_accepting_bookings, TRUE) = TRUE',
    'pp.latitude IS NOT NULL',
    'pp.longitude IS NOT NULL',
    'pp.latitude BETWEEN $1 AND $2',
    'pp.longitude BETWEEN $3 AND $4',
  ];
  const params = [box.minLat, box.maxLat, box.minLng, box.maxLng];

  let serviceFilterSql = "s.provider_id = u.id AND s.is_active = TRUE AND COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')";
  if (categoryId && String(categoryId).trim()) {
    params.push(String(categoryId).trim());
    serviceFilterSql += ` AND s.category_id = $${params.length}`;
  }

  if (search && String(search).trim()) {
    params.push(`%${String(search).trim()}%`);
    const p = `$${params.length}`;
    conditions.push(
      `(COALESCE(NULLIF(pp.business_name, ''), u.full_name) ILIKE ${p} OR pp.specialty ILIKE ${p} OR pp.location ILIKE ${p})`
    );
  }

  conditions.push(`EXISTS (SELECT 1 FROM services s WHERE ${serviceFilterSql})`);

  const whereClause = 'WHERE ' + conditions.join(' AND ');
  const { rows } = await db.query(
    `SELECT u.id,
            COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
            COALESCE(pp.avatar_url, u.avatar_url) AS avatar_url,
            pp.bio,
            pp.specialty,
            pp.location,
            pp.latitude,
            pp.longitude,
            pp.verification_status,
            (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified,
            COALESCE(pp.is_accepting_bookings, TRUE) AS is_accepting_bookings,
            pp.average_rating,
            pp.total_reviews,
            pp.completed_jobs,
            (SELECT COUNT(*)::int FROM services s WHERE ${serviceFilterSql}) AS active_service_count,
            ps.id AS primary_service_id,
            ps.title AS primary_service_title,
            ps.price AS primary_service_price
     FROM users u
     JOIN provider_profiles pp ON pp.user_id = u.id
     LEFT JOIN LATERAL (
       SELECT s.id, s.title, s.price
       FROM services s
       WHERE ${serviceFilterSql}
       ORDER BY s.rating DESC, s.review_count DESC, s.created_at DESC
       LIMIT 1
     ) ps ON TRUE
     ${whereClause}
     LIMIT 100`,
    params
  );

  const providers = [];
  for (const row of rows || []) {
    const provLat = Number(row.latitude);
    const provLng = Number(row.longitude);
    if (!Number.isFinite(provLat) || !Number.isFinite(provLng) || provLat < -90 || provLat > 90 || provLng < -180 || provLng > 180) {
      continue;
    }
    if (!row.provider_verified || row.is_accepting_bookings === false || Number(row.active_service_count || 0) <= 0) {
      continue;
    }
    const dist = haversineDistanceKm(coords.latitude, coords.longitude, provLat, provLng);
    if (dist <= safeRadius) {
      providers.push(formatNearbyProviderRow(row, dist));
    }
  }

  providers.sort((a, b) => {
    if (a.distance_km !== b.distance_km) return a.distance_km - b.distance_km;
    return b.rating - a.rating;
  });

  return {
    center: {
      latitude: coords.latitude,
      longitude: coords.longitude,
      radius_km: safeRadius,
    },
    providers: providers.slice(0, safeLimit),
  };
}

async function updateProviderLocation({ providerId, latitude, longitude, location = '' }) {
  const coords = validateCoordinates(latitude, longitude);
  const cleanLocation = typeof location === 'string' ? location.trim().slice(0, 200) : '';

  const { rows } = await db.query(
    `UPDATE provider_profiles
     SET latitude = $2,
         longitude = $3,
         location = CASE WHEN $4 <> '' THEN $4 ELSE location END,
         updated_at = NOW()
     WHERE user_id = $1
     RETURNING user_id, location, latitude, longitude, updated_at`,
    [providerId, coords.latitude, coords.longitude, cleanLocation]
  );

  if (!rows || rows.length === 0) {
    throw createHttpError(404, 'Provider profile not found.');
  }

  return {
    user_id: rows[0].user_id,
    location: rows[0].location || '',
    latitude: Number(rows[0].latitude),
    longitude: Number(rows[0].longitude),
    updated_at: rows[0].updated_at,
  };
}

module.exports = {
  DEFAULT_RADIUS_KM,
  MIN_RADIUS_KM,
  MAX_RADIUS_KM,
  validateCoordinates,
  validateRadius,
  haversineDistanceKm,
  findNearbyProviders,
  updateProviderLocation,
};
