const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage9-analytics';

const db = require('../src/config/db');
const app = require('../src/app');
const { resolveAnalyticsPeriod, buildBusinessInsights } = require('../src/services/analyticsService');

function makeToken(user) {
  return jwt.sign({ sub: user.id, ...user }, process.env.JWT_SECRET, { expiresIn: '1h' });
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

test('resolveAnalyticsPeriod handles week/month/year/custom and rejects invalid ranges', () => {
  const week = resolveAnalyticsPeriod({ period: 'week', todayStr: '2026-06-15' });
  assert.equal(week.start_date, '2026-06-09');
  assert.equal(week.end_date, '2026-06-15');
  assert.equal(week.trunc_unit, 'day');

  const custom = resolveAnalyticsPeriod({
    period: 'custom',
    startDate: '2026-01-01',
    endDate: '2026-06-01',
  });
  assert.equal(custom.trunc_unit, 'week');

  assert.throws(
    () => resolveAnalyticsPeriod({ period: 'custom', startDate: '2026-06-10', endDate: '2026-06-01' }),
    { statusCode: 400 }
  );
  assert.throws(() => resolveAnalyticsPeriod({ period: 'decade' }), { statusCode: 400 });
});

test('buildBusinessInsights handles empty activity and real performance signals', () => {
  const emptyInsights = buildBusinessInsights({
    summary: { total_bookings: 0 },
    comparison: {},
    servicePerformance: [],
    satisfaction: { total_reviews: 0 },
  });
  assert.equal(emptyInsights.length, 1);
  assert.equal(emptyInsights[0].type, 'info');

  const activeInsights = buildBusinessInsights({
    summary: {
      total_bookings: 10,
      completed_bookings: 8,
      completion_rate: 80,
      avg_response_minutes: 35,
      response_sample_size: 8,
    },
    comparison: { bookings_delta_pct: 25 },
    servicePerformance: [
      { title: 'Pipe Repair', total_requests: 6, completion_rate: 83.3, cancellation_rate: 0 },
      { title: 'Drain Cleaning', total_requests: 4, completion_rate: 50, cancellation_rate: 50 },
    ],
    satisfaction: { average_rating: 4.8, total_reviews: 6 },
  });
  assert.ok(activeInsights.some((i) => i.title === 'Growing Demand'));
  assert.ok(activeInsights.some((i) => i.title === 'Top Service'));
  assert.ok(activeInsights.some((i) => i.title === 'High Cancellation Rate'));
  assert.ok(activeInsights.some((i) => i.title === 'Fast Responsiveness'));
  assert.ok(activeInsights.some((i) => i.title === 'Strong Customer Rating'));
});

test('GET /api/provider/analytics enforces provider role and returns aggregated insights', async () => {
  const origQuery = db.query;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  const provToken = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c' });

  db.query = async (sql, params) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users')) {
      const id = params?.[0];
      return {
        rows: [
          {
            id,
            role: id === 'prov-1' ? 'provider' : 'customer',
            full_name: 'User',
            email: 'u@b.c',
            is_active: true,
          },
        ],
      };
    }
    if (lower.includes('with period_bookings')) {
      return {
        rows: [
          {
            total_bookings: 5,
            completed_bookings: 4,
            pending_bookings: 0,
            accepted_bookings: 0,
            in_progress_bookings: 0,
            cancelled_bookings: 1,
            rejected_bookings: 0,
            accepted_total: 4,
            avg_response_minutes: 42.5,
            response_sample_size: 4,
          },
        ],
      };
    }
    if (lower.includes('as avg_rating') && lower.includes('from bookings')) {
      return { rows: [{ total_bookings: 2, completed_bookings: 2, avg_rating: 4.5 }] };
    }
    if (lower.includes('as bucket_label') && lower.includes('from bookings')) {
      return { rows: [{ bucket_label: '2026-06-10', total: 5, completed: 4, cancelled: 1, rejected: 0 }] };
    }
    if (lower.includes('from services s')) {
      return {
        rows: [
          {
            service_id: 'svc-1',
            title: 'Electrical Wiring',
            total_requests: 5,
            completed_count: 4,
            cancelled_count: 1,
            avg_rating: 4.8,
          },
        ],
      };
    }
    if (lower.includes('as star_5')) {
      return {
        rows: [
          {
            total_reviews: 4,
            average_rating: 4.8,
            star_5: 3,
            star_4: 1,
            star_3: 0,
            star_2: 0,
            star_1: 0,
          },
        ],
      };
    }
    if (lower.includes('as bucket_label') && lower.includes('from reviews')) {
      return { rows: [{ bucket_label: '2026-06-10', avg_rating: 4.8, review_count: 4 }] };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const unauth = await fetch(`${baseUrl}/api/provider/analytics`);
      assert.equal(unauth.status, 401);

      const custRes = await fetch(`${baseUrl}/api/provider/analytics`, {
        headers: { Authorization: `Bearer ${custToken}` },
      });
      assert.equal(custRes.status, 403);

      const badRange = await fetch(
        `${baseUrl}/api/provider/analytics?period=custom&start_date=2026-07-01&end_date=2026-06-01`,
        { headers: { Authorization: `Bearer ${provToken}` } }
      );
      assert.equal(badRange.status, 400);

      const ok = await fetch(`${baseUrl}/api/provider/analytics?period=month`, {
        headers: { Authorization: `Bearer ${provToken}` },
      });
      assert.equal(ok.status, 200);
      const body = await ok.json();
      assert.equal(body.success, true);
      assert.equal(body.analytics.summary.total_bookings, 5);
      assert.equal(body.analytics.summary.completion_rate, 80);
      assert.equal(body.analytics.summary.acceptance_rate, 100);
      assert.equal(body.analytics.satisfaction.distribution['5'], 3);
      assert.equal(body.analytics.service_performance.length, 1);
      assert.ok(body.analytics.insights.length > 0);
    });
  } finally {
    db.query = origQuery;
  }
});
