const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

const db = require('../src/config/db');
const { parseAssistantIntent } = require('../src/services/intentParser');
const { clearConversationContext } = require('../src/services/assistantService');

const SAMPLE_CATEGORIES = [
  { id: 'cat-plumbing', name: 'Plumbing', slug: 'plumbing' },
  { id: 'cat-electrical', name: 'Electrical', slug: 'electrical' },
  { id: 'cat-cleaning', name: 'Cleaning', slug: 'cleaning' },
  { id: 'cat-computer', name: 'Computer Repair', slug: 'computer-repair' },
  { id: 'cat-painting', name: 'Painting', slug: 'painting' },
];

function postJson(app, path, body, headers = {}) {
  return new Promise((resolve, reject) => {
    const server = http.createServer(app);
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      fetch('http://127.0.0.1:' + port + path, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...headers,
        },
        body: JSON.stringify(body),
      })
        .then(async (res) => {
          const json = await res.json().catch(() => null);
          server.close(() => resolve({ status: res.status, body: json }));
        })
        .catch((err) => server.close(() => reject(err)));
    });
    server.on('error', reject);
  });
}

test('intentParser extracts category, location, budget, currency, and handles unknown categories', () => {
  const plumber = parseAssistantIntent('I need a plumber in Debre Birhan', SAMPLE_CATEGORIES);
  assert.equal(plumber.categoryId, 'cat-plumbing');
  assert.equal(plumber.category, 'Plumbing');
  assert.equal(plumber.location, 'Debre Birhan');
  assert.equal(plumber.maxPrice, null);
  assert.equal(plumber.currency, null);

  const electrician = parseAssistantIntent(
    'I need an electrician near Debre Birhan below 2000 ETB',
    SAMPLE_CATEGORIES
  );
  assert.equal(electrician.categoryId, 'cat-electrical');
  assert.equal(electrician.location, 'Debre Birhan');
  assert.equal(electrician.maxPrice, 2000);
  assert.equal(electrician.currency, 'ETB');

  const computer = parseAssistantIntent('I need a computer repair service', SAMPLE_CATEGORIES);
  assert.equal(computer.categoryId, 'cat-computer');
  assert.equal(computer.category, 'Computer Repair');

  const unknown = parseAssistantIntent('I need a spaceship mechanic', SAMPLE_CATEGORIES);
  assert.equal(unknown.categoryId, null);
  assert.equal(unknown.mentionsUnknownService, true);
});

test('POST /api/assistant/chat enforces customer auth and validates message payload', async () => {
  const app = require('../src/app');

  const unauth = await postJson(app, '/api/assistant/chat', { message: 'I need a plumber' });
  assert.equal(unauth.status, 401);

  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';

  try {
    db.query = async () => ({
      rows: [{ id: 'prov-1', role: 'provider', is_active: true, email: 'p@test.com' }],
    });
    const providerToken = jwt.sign(
      { sub: 'prov-1', role: 'provider', email: 'p@test.com' },
      process.env.JWT_SECRET
    );
    const forbidden = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'I need a plumber' },
      { Authorization: 'Bearer ' + providerToken }
    );
    assert.equal(forbidden.status, 403);

    db.query = async () => ({
      rows: [{ id: 'cust-1', role: 'customer', is_active: true, full_name: 'Customer' }],
    });
    const customerToken = jwt.sign(
      { sub: 'cust-1', role: 'customer', email: 'c@test.com' },
      process.env.JWT_SECRET
    );

    const emptyMsg = await postJson(
      app,
      '/api/assistant/chat',
      { message: '   ' },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(emptyMsg.status, 400);

    const nonString = await postJson(
      app,
      '/api/assistant/chat',
      { message: 12345 },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(nonString.status, 400);

    const tooLong = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'a'.repeat(501) },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(tooLong.status, 400);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});

test('POST /api/assistant/chat returns real ranked public results, handles currency limitation, follow-ups, empty results, and DB failure', async () => {
  const app = require('../src/app');
  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';

  const customerToken = jwt.sign(
    { sub: 'cust-2', role: 'customer', email: 'c2@test.com' },
    process.env.JWT_SECRET
  );

  clearConversationContext('cust-2', 'conv-1');

  let mode = 'normal';
  db.query = async (sql) => {
    const text = String(sql);
    if (text.includes('FROM users')) {
      return {
        rows: [{ id: 'cust-2', full_name: 'Hanna', role: 'customer', is_active: true }],
      };
    }
    if (mode === 'db_error') {
      throw new Error('connection refused');
    }
    if (text.includes('FROM categories')) {
      return { rows: SAMPLE_CATEGORIES };
    }
    if (text.includes('FROM bookings b')) {
      return { rows: [] };
    }
    if (text.includes('FROM services s')) {
      if (mode === 'empty') return { rows: [] };
      return {
        rows: [
          {
            id: 'svc-elec-1',
            title: 'Home Wiring & Breaker Repair',
            description: 'Certified electrical repair',
            price: 1200,
            price_unit: '/ visit',
            rating: 4.9,
            review_count: 18,
            image_url: null,
            image_public_id: null,
            gallery_urls: [],
            availability_summary: 'Mon-Sat',
            is_active: true,
            category_id: 'cat-electrical',
            category_name: 'Electrical',
            category_is_active: true,
            provider_id: 'prov-elec-1',
            provider_is_active: true,
            provider_user_verified: true,
            provider_name: 'Dawit Electrical',
            provider_avatar_url: null,
            provider_description: 'Master electrician',
            provider_specialty: 'Electrical',
            provider_location: 'Debre Birhan',
            verification_status: 'verified',
            provider_rating: 4.9,
            provider_review_count: 18,
            provider_completed_jobs: 25,
            provider_accepting_bookings: true,
            provider_verified: true,
            available_day_count: 6,
            is_unavailable_today: false,
          },
          {
            id: 'svc-unverified',
            title: 'Unverified Electrical',
            description: 'Should be filtered out',
            price: 500,
            price_unit: '/ visit',
            rating: 5.0,
            review_count: 1,
            is_active: true,
            category_id: 'cat-electrical',
            category_name: 'Electrical',
            category_is_active: true,
            provider_id: 'prov-unv',
            provider_is_active: true,
            provider_name: 'Unverified Co',
            provider_location: 'Debre Birhan',
            verification_status: 'pending',
            provider_accepting_bookings: true,
            provider_verified: false,
            available_day_count: 5,
            is_unavailable_today: false,
          },
          {
            id: 'svc-inactive',
            title: 'Inactive Electrical',
            description: 'Should be filtered out',
            price: 500,
            price_unit: '/ visit',
            rating: 5.0,
            review_count: 1,
            is_active: false,
            category_id: 'cat-electrical',
            category_name: 'Electrical',
            category_is_active: true,
            provider_id: 'prov-inact',
            provider_is_active: true,
            provider_name: 'Inactive Co',
            provider_location: 'Debre Birhan',
            verification_status: 'verified',
            provider_accepting_bookings: true,
            provider_verified: true,
            available_day_count: 5,
            is_unavailable_today: false,
          },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    // 1. Natural query with ETB currency -> explains currency limitation, excludes unverified & inactive, protects privacy
    const res1 = await postJson(
      app,
      '/api/assistant/chat',
      {
        message: 'I need a verified electrician in Debre Birhan below 2000 ETB',
        conversation_id: 'conv-1',
      },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(res1.status, 200);
    assert.equal(res1.body.success, true);
    assert.equal(res1.body.intent.category, 'Electrical');
    assert.equal(res1.body.intent.location, 'Debre Birhan');
    assert.equal(res1.body.intent.currency, 'ETB');
    assert.ok(res1.body.message.includes('currency'));
    assert.equal(res1.body.recommendations.length, 1);
    const rec = res1.body.recommendations[0];
    assert.equal(rec.service.id, 'svc-elec-1');
    assert.equal(rec.provider.email, undefined);
    assert.equal(rec.provider.phone, undefined);
    assert.equal(rec.provider.password_hash, undefined);

    // 2. Follow-up: "Show me cheaper ones" retains Electrical + Debre Birhan and lowers maxPrice
    const res2 = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'Show me cheaper ones', conversation_id: 'conv-1' },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(res2.status, 200);
    assert.equal(res2.body.intent.category, 'Electrical');
    assert.equal(res2.body.intent.location, 'Debre Birhan');
    assert.ok(res2.body.intent.maxPrice < 2000);

    // 3. Follow-up: "What about plumbing?" updates category while retaining location
    const res3 = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'What about plumbing?', conversation_id: 'conv-1' },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(res3.status, 200);
    assert.equal(res3.body.intent.category, 'Plumbing');
    assert.equal(res3.body.intent.location, 'Debre Birhan');

    // 4. Unknown category asks clarification with no fabricated recommendations
    const unknownRes = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'I need a rocket engineer', conversation_id: 'conv-2' },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(unknownRes.status, 200);
    assert.equal(unknownRes.body.needs_clarification, true);
    assert.deepEqual(unknownRes.body.recommendations, []);

    // 5. Empty DB results
    mode = 'empty';
    const emptyRes = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'I need a plumber in Hawassa', conversation_id: 'conv-3' },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(emptyRes.status, 200);
    assert.deepEqual(emptyRes.body.recommendations, []);

    // 6. Database failure returns 500 safely
    mode = 'db_error';
    const errRes = await postJson(
      app,
      '/api/assistant/chat',
      { message: 'I need a plumber', conversation_id: 'conv-3' },
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(errRes.status, 500);
    assert.equal(errRes.body.success, false);
  } finally {
    clearConversationContext('cust-2', 'conv-1');
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});
