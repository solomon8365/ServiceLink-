const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

const db = require('../src/config/db');
const {
  DEFAULT_WEIGHTS,
  getRecommendationWeights,
  computeLocationScore,
  computeCategoryScore,
  computePriceScore,
  computeRatingScore,
  scoreRecommendationCandidate,
} = require('../src/services/recommendationService');

function requestJson(app, method, path, headers = {}) {
  return new Promise((resolve, reject) => {
    const server = http.createServer(app);
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      fetch('http://127.0.0.1:' + port + path, { method, headers })
        .then(async (res) => {
          const body = await res.json().catch(() => null);
          server.close(() => resolve({ status: res.status, body }));
        })
        .catch((err) => server.close(() => reject(err)));
    });
    server.on('error', reject);
  });
}

function makeCandidate(overrides = {}) {
  return {
    id: 'svc-1',
    title: 'Emergency Pipe & Leak Repair',
    description: 'Fast leak repair',
    price: 45,
    price_unit: '/ visit',
    rating: 4.8,
    review_count: 14,
    category_id: 'cat-plumbing',
    category_name: 'Plumbing',
    category_is_active: true,
    provider_id: 'prov-1',
    provider_name: 'Samuel K. Plumbing',
    provider_location: 'Bole, Addis Ababa',
    provider_verified: true,
    provider_is_active: true,
    service_is_active: true,
    provider_accepting_bookings: true,
    provider_completed_jobs: 22,
    available_day_count: 5,
    is_unavailable_today: false,
    ...overrides,
  };
}

test('getRecommendationWeights normalizes default and custom weights to 100', () => {
  const original = {
    RECOMMENDATION_WEIGHT_CATEGORY: process.env.RECOMMENDATION_WEIGHT_CATEGORY,
    RECOMMENDATION_WEIGHT_LOCATION: process.env.RECOMMENDATION_WEIGHT_LOCATION,
    RECOMMENDATION_WEIGHT_AVAILABILITY: process.env.RECOMMENDATION_WEIGHT_AVAILABILITY,
    RECOMMENDATION_WEIGHT_CUSTOMER_RATING: process.env.RECOMMENDATION_WEIGHT_CUSTOMER_RATING,
    RECOMMENDATION_WEIGHT_PRICE_SUITABILITY: process.env.RECOMMENDATION_WEIGHT_PRICE_SUITABILITY,
    RECOMMENDATION_WEIGHT_PROVIDER_RELIABILITY: process.env.RECOMMENDATION_WEIGHT_PROVIDER_RELIABILITY,
  };

  try {
    const defaults = getRecommendationWeights();
    const defaultSum = Object.values(defaults).reduce((a, b) => a + b, 0);
    assert.ok(Math.abs(defaultSum - 100) < 0.01);
    assert.equal(defaults.categoryRelevance, DEFAULT_WEIGHTS.categoryRelevance);

    process.env.RECOMMENDATION_WEIGHT_CATEGORY = '50';
    process.env.RECOMMENDATION_WEIGHT_LOCATION = '50';
    process.env.RECOMMENDATION_WEIGHT_AVAILABILITY = '0';
    process.env.RECOMMENDATION_WEIGHT_CUSTOMER_RATING = '0';
    process.env.RECOMMENDATION_WEIGHT_PRICE_SUITABILITY = '0';
    process.env.RECOMMENDATION_WEIGHT_PROVIDER_RELIABILITY = '0';

    const custom = getRecommendationWeights();
    assert.equal(custom.categoryRelevance, 50);
    assert.equal(custom.locationRelevance, 50);
    assert.equal(custom.availability, 0);
  } finally {
    for (const [key, val] of Object.entries(original)) {
      if (val === undefined) delete process.env[key];
      else process.env[key] = val;
    }
  }
});

test('scoreRecommendationCandidate computes normalized 0-100 score and explanation', () => {
  const result = scoreRecommendationCandidate(makeCandidate(), {
    categoryId: 'cat-plumbing',
    location: 'Bole',
    minPrice: 30,
    maxPrice: 60,
  });

  assert.equal(result.eligible, true);
  assert.ok(result.score > 90 && result.score <= 100);
  assert.ok(result.reason.startsWith('Recommended because this provider'));
  assert.equal(result.factors.category_relevance, 100);
  assert.equal(result.factors.location_relevance, 100);
});

test('verified provider filtering excludes unverified providers', () => {
  const unverified = scoreRecommendationCandidate(
    makeCandidate({ provider_verified: false }),
    {}
  );
  assert.equal(unverified.eligible, false);
});

test('inactive service, inactive provider, or paused bookings are excluded', () => {
  assert.equal(
    scoreRecommendationCandidate(makeCandidate({ service_is_active: false }), {}).eligible,
    false
  );
  assert.equal(
    scoreRecommendationCandidate(makeCandidate({ provider_is_active: false }), {}).eligible,
    false
  );
  assert.equal(
    scoreRecommendationCandidate(makeCandidate({ category_is_active: false }), {}).eligible,
    false
  );
  assert.equal(
    scoreRecommendationCandidate(makeCandidate({ provider_accepting_bookings: false }), {}).eligible,
    false
  );
});

test('location matching scores exact/overlap, excludes explicit mismatch, and prefers inferred history without excluding others', () => {
  assert.equal(computeLocationScore('Bole', 'Bole, Addis Ababa').score, 1);
  assert.equal(computeLocationScore('Addis Ababa Downtown', 'Bole, Addis Ababa').score, 0.75);
  assert.equal(computeLocationScore('', 'Bole').neutral, true);

  const mismatchedExplicit = scoreRecommendationCandidate(
    makeCandidate({ provider_location: 'Hawassa' }),
    { location: 'Bole' }
  );
  assert.equal(mismatchedExplicit.eligible, false);

  const preferredMatch = scoreRecommendationCandidate(
    makeCandidate({ provider_location: 'Bole, Addis Ababa' }),
    { preferredLocation: 'Bole' }
  );
  const preferredOther = scoreRecommendationCandidate(
    makeCandidate({ provider_location: 'Hawassa' }),
    { preferredLocation: 'Bole' }
  );
  assert.equal(preferredMatch.eligible, true);
  assert.equal(preferredOther.eligible, true);
  assert.ok(preferredMatch.score > preferredOther.score);
  assert.ok(preferredMatch.reason.includes('previous booking area'));
});

test('category matching scores requested category and preferred booking history', () => {
  const direct = computeCategoryScore({
    requestedCategoryId: 'cat-plumbing',
    serviceCategoryId: 'cat-plumbing',
    serviceCategoryName: 'Plumbing',
  });
  assert.equal(direct.score, 1);

  const mismatch = scoreRecommendationCandidate(makeCandidate(), {
    categoryId: 'cat-electrical',
  });
  assert.equal(mismatch.eligible, false);

  const history = computeCategoryScore({
    serviceCategoryId: 'cat-plumbing',
    serviceCategoryName: 'Plumbing',
    preferredCategoryIds: new Set(['cat-plumbing']),
  });
  assert.equal(history.score, 1);
});

test('price filtering scores in-range vs out-of-range prices safely', () => {
  assert.equal(computePriceScore({ price: 45, minPrice: 30, maxPrice: 60 }).score, 1);
  assert.equal(computePriceScore({ price: 90, minPrice: 30, maxPrice: 60 }).score, 0);
  assert.equal(computePriceScore({ price: 50, historyAvgPrice: 50 }).score, 1);
});

test('missing rating information is handled neutrally without inventing ratings', () => {
  const missing = computeRatingScore(0, 0);
  assert.equal(missing.score, 0.5);
  assert.equal(missing.neutral, true);
  assert.equal(missing.reason, null);

  const scored = scoreRecommendationCandidate(
    makeCandidate({ rating: 0, review_count: 0 }),
    {}
  );
  assert.equal(scored.eligible, true);
  assert.equal(scored.factors.customer_rating, 50);
});

test('GET /api/recommendations rejects unauthorized and non-customer requests', async () => {
  const app = require('../src/app');

  const unauth = await requestJson(app, 'GET', '/api/recommendations');
  assert.equal(unauth.status, 401);
  assert.equal(unauth.body && unauth.body.success, false);

  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';
  db.query = async () => ({
    rows: [{ id: 'prov-1', role: 'provider', is_active: true, email: 'p@test.com' }],
  });

  try {
    const providerToken = jwt.sign(
      { sub: 'prov-1', role: 'provider', email: 'p@test.com' },
      process.env.JWT_SECRET
    );
    const forbidden = await requestJson(app, 'GET', '/api/recommendations', {
      Authorization: 'Bearer ' + providerToken,
    });
    assert.equal(forbidden.status, 403);
    assert.equal(forbidden.body && forbidden.body.success, false);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});

test('GET /api/recommendations returns ranked results without private fields and handles empty results', async () => {
  const app = require('../src/app');
  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';

  const customerToken = jwt.sign(
    { sub: 'cust-1', role: 'customer', email: 'c@test.com' },
    process.env.JWT_SECRET
  );

  let mode = 'populated';
  db.query = async (sql) => {
    const text = String(sql);
    if (text.includes('FROM users')) {
      return {
        rows: [{ id: 'cust-1', full_name: 'Abebe', role: 'customer', is_active: true }],
      };
    }
    if (text.includes('FROM bookings b')) {
      return {
        rows: mode === 'populated'
          ? [{ location: 'Bole', category_id: 'cat-plumbing', category_name: 'Plumbing', price: 45 }]
          : [],
      };
    }
    if (text.includes('FROM services s')) {
      if (mode === 'empty') return { rows: [] };
      return {
        rows: [
          {
            id: 'svc-1',
            title: 'Emergency Pipe & Leak Repair',
            description: 'Fast repair',
            price: 45,
            price_unit: '/ visit',
            rating: 4.8,
            review_count: 14,
            image_url: null,
            image_public_id: null,
            gallery_urls: [],
            availability_summary: 'Mon-Sat',
            is_active: true,
            category_id: 'cat-plumbing',
            category_name: 'Plumbing',
            category_is_active: true,
            provider_id: 'prov-1',
            provider_is_active: true,
            provider_user_verified: true,
            provider_name: 'Samuel K. Plumbing',
            provider_avatar_url: null,
            provider_description: 'Experienced plumber',
            provider_specialty: 'Plumbing',
            provider_location: 'Bole, Addis Ababa',
            provider_public_contact: '+251900000000',
            verification_status: 'verified',
            provider_rating: 4.9,
            provider_review_count: 14,
            provider_completed_jobs: 22,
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
    const okRes = await requestJson(
      app,
      'GET',
      '/api/recommendations?categoryId=cat-plumbing&location=Bole&minPrice=30&maxPrice=60',
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(okRes.status, 200);
    assert.equal(okRes.body.success, true);
    assert.equal(okRes.body.recommendations.length, 1);

    const rec = okRes.body.recommendations[0];
    assert.ok(rec.recommendation_score > 0 && rec.recommendation_score <= 100);
    assert.ok(rec.recommendation_reason.includes('Recommended because'));
    assert.equal(rec.provider.is_verified, true);
    assert.equal(rec.provider.email, undefined);
    assert.equal(rec.provider.password_hash, undefined);

    const badPrice = await requestJson(
      app,
      'GET',
      '/api/recommendations?minPrice=100&maxPrice=50',
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(badPrice.status, 400);

    mode = 'empty';
    const emptyRes = await requestJson(
      app,
      'GET',
      '/api/recommendations',
      { Authorization: 'Bearer ' + customerToken }
    );
    assert.equal(emptyRes.status, 200);
    assert.equal(emptyRes.body.success, true);
    assert.deepEqual(emptyRes.body.recommendations, []);
    assert.equal(emptyRes.body.meta.count, 0);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});
