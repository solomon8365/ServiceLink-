const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

const db = require('../src/config/db');
const {
  validateCoordinates,
  validateRadius,
  haversineDistanceKm,
} = require('../src/services/locationService');

function requestJson(app, method, path, body = null, headers = {}) {
  return new Promise((resolve, reject) => {
    const server = http.createServer(app);
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      const opts = {
        method,
        headers: {
          'Content-Type': 'application/json',
          ...headers,
        },
      };
      if (body !== null) {
        opts.body = JSON.stringify(body);
      }
      fetch('http://127.0.0.1:' + port + path, opts)
        .then(async (res) => {
          const json = await res.json().catch(() => null);
          server.close(() => resolve({ status: res.status, body: json }));
        })
        .catch((err) => server.close(() => reject(err)));
    });
    server.on('error', reject);
  });
}

test('validateCoordinates and validateRadius reject invalid bounds and accept valid values', () => {
  const valid = validateCoordinates(9.03, 38.74);
  assert.equal(valid.latitude, 9.03);
  assert.equal(valid.longitude, 38.74);

  assert.throws(() => validateCoordinates(91, 38.74), { statusCode: 400 });
  assert.throws(() => validateCoordinates(-91, 38.74), { statusCode: 400 });
  assert.throws(() => validateCoordinates(9.03, 181), { statusCode: 400 });
  assert.throws(() => validateCoordinates(9.03, -181), { statusCode: 400 });
  assert.throws(() => validateCoordinates('abc', 38.74), { statusCode: 400 });

  assert.equal(validateRadius(undefined), 10);
  assert.equal(validateRadius('25'), 25);
  assert.throws(() => validateRadius(0), { statusCode: 400 });
  assert.throws(() => validateRadius(-5), { statusCode: 400 });
  assert.throws(() => validateRadius(150), { statusCode: 400 });
});

test('haversineDistanceKm computes accurate straight-line distance in kilometers', () => {
  assert.equal(haversineDistanceKm(9.03, 38.74, 9.03, 38.74), 0);
  const dist = haversineDistanceKm(9.03, 38.74, 9.04, 38.75);
  assert.ok(dist > 1.0 && dist < 2.0);
});

test('GET /api/providers/nearby enforces auth, validates query params, excludes unverified/inactive/missing-coords, and sorts by distance', async () => {
  const app = require('../src/app');

  const unauth = await requestJson(app, 'GET', '/api/providers/nearby?latitude=9.03&longitude=38.74');
  assert.equal(unauth.status, 401);

  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';
  const custToken = jwt.sign({ sub: 'cust-1', role: 'customer' }, process.env.JWT_SECRET);

  db.query = async (sql) => {
    const text = String(sql);
    if (text.includes('FROM users') && text.includes('WHERE id = $1')) {
      return { rows: [{ id: 'cust-1', role: 'customer', is_active: true, full_name: 'Customer' }] };
    }
    if (text.includes('FROM users u') && text.includes('JOIN provider_profiles pp')) {
      return {
        rows: [
          {
            id: 'prov-far',
            provider_name: 'Far Plumbing',
            specialty: 'Plumbing',
            location: 'Bole',
            latitude: 9.07,
            longitude: 38.78,
            verification_status: 'verified',
            provider_verified: true,
            is_accepting_bookings: true,
            average_rating: 4.9,
            total_reviews: 20,
            completed_jobs: 15,
            active_service_count: 2,
            primary_service_id: 'svc-far',
            primary_service_title: 'Pipe Fix',
            primary_service_price: 500,
          },
          {
            id: 'prov-near',
            provider_name: 'Near Plumbing',
            specialty: 'Plumbing',
            location: 'Piassa',
            latitude: 9.035,
            longitude: 38.745,
            verification_status: 'verified',
            provider_verified: true,
            is_accepting_bookings: true,
            average_rating: 4.7,
            total_reviews: 10,
            completed_jobs: 8,
            active_service_count: 1,
            primary_service_id: 'svc-near',
            primary_service_title: 'Leak Fix',
            primary_service_price: 400,
          },
          {
            id: 'prov-unverified',
            provider_name: 'Unverified Co',
            latitude: 9.031,
            longitude: 38.741,
            verification_status: 'pending',
            provider_verified: false,
            is_accepting_bookings: true,
            active_service_count: 1,
          },
          {
            id: 'prov-missing-coords',
            provider_name: 'No Coords Co',
            latitude: null,
            longitude: null,
            verification_status: 'verified',
            provider_verified: true,
            is_accepting_bookings: true,
            active_service_count: 1,
          },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    const badLat = await requestJson(
      app,
      'GET',
      '/api/providers/nearby?latitude=95&longitude=38.74',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(badLat.status, 400);

    const badLng = await requestJson(
      app,
      'GET',
      '/api/providers/nearby?latitude=9.03&longitude=200',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(badLng.status, 400);

    const badRadius = await requestJson(
      app,
      'GET',
      '/api/providers/nearby?latitude=9.03&longitude=38.74&radius=0',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(badRadius.status, 400);

    const ok = await requestJson(
      app,
      'GET',
      '/api/providers/nearby?latitude=9.03&longitude=38.74&radius=10',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(ok.status, 200);
    assert.equal(ok.body.success, true);
    assert.equal(ok.body.providers.length, 2);
    assert.equal(ok.body.providers[0].id, 'prov-near');
    assert.equal(ok.body.providers[1].id, 'prov-far');
    assert.ok(ok.body.providers[0].distance_km < ok.body.providers[1].distance_km);
    assert.equal(ok.body.providers[0].distance_type, 'straight_line');
    assert.equal(ok.body.providers[0].email, undefined);
    assert.equal(ok.body.providers[0].phone, undefined);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});

test('PUT /api/provider/location enforces provider role, validates coords, and updates only authenticated provider', async () => {
  const app = require('../src/app');
  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';

  const custToken = jwt.sign({ sub: 'cust-1', role: 'customer' }, process.env.JWT_SECRET);
  const provToken = jwt.sign({ sub: 'prov-1', role: 'provider' }, process.env.JWT_SECRET);

  let updatedUserId = null;
  db.query = async (sql, params = []) => {
    const text = String(sql);
    if (text.includes('FROM users') && text.includes('WHERE id = $1')) {
      const uid = params[0];
      if (uid === 'cust-1') return { rows: [{ id: 'cust-1', role: 'customer', is_active: true }] };
      if (uid === 'prov-1') return { rows: [{ id: 'prov-1', role: 'provider', is_active: true }] };
    }
    if (text.includes('UPDATE provider_profiles')) {
      updatedUserId = params[0];
      return {
        rows: [
          {
            user_id: params[0],
            latitude: params[1],
            longitude: params[2],
            location: params[3] || 'Debre Birhan',
            updated_at: '2026-12-22T12:00:00Z',
          },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    const forbidden = await requestJson(
      app,
      'PUT',
      '/api/provider/location',
      { latitude: 9.03, longitude: 38.74 },
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(forbidden.status, 403);

    const invalid = await requestJson(
      app,
      'PUT',
      '/api/provider/location',
      { latitude: 99, longitude: 38.74 },
      { Authorization: 'Bearer ' + provToken }
    );
    assert.equal(invalid.status, 400);

    const ok = await requestJson(
      app,
      'PUT',
      '/api/provider/location',
      { latitude: 9.6795, longitude: 39.5326, location: 'Debre Birhan', user_id: 'other-provider' },
      { Authorization: 'Bearer ' + provToken }
    );
    assert.equal(ok.status, 200);
    assert.equal(ok.body.success, true);
    assert.equal(updatedUserId, 'prov-1');
    assert.equal(ok.body.latitude, 9.6795);
    assert.equal(ok.body.longitude, 39.5326);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});

test('GET /api/providers/nearby filters out suspended services in SQL and honors limit', async () => {
  const app = require('../src/app');
  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';
  const custToken = jwt.sign({ sub: 'cust-1', role: 'customer' }, process.env.JWT_SECRET);

  let capturedNearbySql = '';
  db.query = async (sql) => {
    const text = String(sql);
    if (text.includes('FROM users') && text.includes('WHERE id = $1')) {
      return { rows: [{ id: 'cust-1', role: 'customer', is_active: true, full_name: 'Customer' }] };
    }
    if (text.includes('FROM users u') && text.includes('JOIN provider_profiles pp')) {
      capturedNearbySql = text;
      return {
        rows: [
          { id: 'p1', provider_name: 'P1', latitude: 9.03, longitude: 38.74, provider_verified: true, is_accepting_bookings: true, active_service_count: 1, average_rating: 4.5 },
          { id: 'p2', provider_name: 'P2', latitude: 9.031, longitude: 38.741, provider_verified: true, is_accepting_bookings: true, active_service_count: 1, average_rating: 4.0 },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    const res = await requestJson(
      app,
      'GET',
      '/api/providers/nearby?latitude=9.03&longitude=38.74&radius=10&limit=1',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(res.status, 200);
    assert.ok(capturedNearbySql.includes("COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')"));
    assert.equal(res.body.providers.length, 1);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});
