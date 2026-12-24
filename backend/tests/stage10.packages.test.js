const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage10-packages';

const db = require('../src/config/db');
const app = require('../src/app');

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

test('POST /api/provider/packages blocks unverified providers with 403', async () => {
  const originalQuery = db.query;
  db.query = async (sql, params) => {
    if (sql.includes('FROM users u') && sql.includes('LEFT JOIN provider_profiles pp')) {
      return { rows: [{ is_active: true, is_verified: false, verification_status: 'pending' }] };
    }
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'provider', full_name: 'Abebe', is_active: true, is_verified: false }] };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const token = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', is_verified: false });
      const res = await fetch(`${baseUrl}/api/provider/packages`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          title: 'Home Care Bundle',
          service_ids: ['svc-1', 'svc-2'],
          discount_percent: 15,
        }),
      });
      assert.equal(res.status, 403);
      const body = await res.json();
      assert.equal(body.success, false);
    });
  } finally {
    db.query = originalQuery;
  }
});

test('POST /api/provider/packages rejects <2 services, invalid discount, and cross-provider services', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;

  db.query = async (sql, params) => {
    if (sql.includes('FROM users u') && sql.includes('LEFT JOIN provider_profiles pp')) {
      return { rows: [{ is_active: true, is_verified: true, verification_status: 'verified' }] };
    }
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'provider', full_name: 'Abebe', is_active: true, is_verified: true }] };
    }
    return { rows: [] };
  };

  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql) => {
        if (sql.includes('FROM services') && sql.includes('WHERE provider_id = $1')) {
          return { rows: [{ id: '11111111-1111-1111-1111-111111111111', title: 'S1', price: 500, is_active: true }] };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const token = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', is_verified: true });

      const fewRes = await fetch(`${baseUrl}/api/provider/packages`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ title: 'Single Item', service_ids: ['11111111-1111-1111-1111-111111111111'] }),
      });
      assert.equal(fewRes.status, 400);

      const crossRes = await fetch(`${baseUrl}/api/provider/packages`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          title: 'Cross Provider Bundle',
          service_ids: ['11111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222'],
        }),
      });
      assert.equal(crossRes.status, 403);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});

test('POST /api/provider/packages rejects invalid discount > 90% and creates valid bundle with computed price', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;

  db.query = async (sql, params) => {
    if (sql.includes('FROM users u') && sql.includes('LEFT JOIN provider_profiles pp')) {
      return { rows: [{ is_active: true, is_verified: true, verification_status: 'verified' }] };
    }
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'provider', full_name: 'Abebe', is_active: true, is_verified: true }] };
    }
    if (sql.includes('FROM service_package_items')) {
      return {
        rows: [
          { package_id: 'pkg-1', service_id: 's1', sort_order: 0, title: 'Wiring', price: '1000.00', category_name: 'Electrical', is_active: true },
          { package_id: 'pkg-1', service_id: 's2', sort_order: 1, title: 'Socket Fix', price: '500.00', category_name: 'Electrical', is_active: true },
        ],
      };
    }
    if (sql.includes('FROM service_packages sp')) {
      return {
        rows: [{
          id: 'pkg-1',
          provider_id: 'prov-1',
          title: 'Full Electrical Check',
          description: 'Complete checkup',
          original_price: '1500.00',
          package_price: '1200.00',
          discount_percent: '20.00',
          duration_minutes: 120,
          is_active: true,
          moderation_status: 'approved',
          provider_name: 'Abebe Electrical',
          provider_verified: true,
          provider_rating: '4.80',
        }],
      };
    }
    return { rows: [] };
  };

  let insertedPackagePrice = null;
  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql, params) => {
        if (sql.includes('FROM services') && sql.includes('WHERE provider_id = $1')) {
          return {
            rows: [
              { id: 's1', title: 'Wiring', price: 1000, is_active: true },
              { id: 's2', title: 'Socket Fix', price: 500, is_active: true },
            ],
          };
        }
        if (sql.includes('INSERT INTO service_packages')) {
          insertedPackagePrice = Number(params[5]);
          return { rows: [{ id: 'pkg-1' }] };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const token = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', is_verified: true });

      const badDisc = await fetch(`${baseUrl}/api/provider/packages`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          title: 'Too Cheap',
          service_ids: ['s1', 's2'],
          discount_percent: 95,
        }),
      });
      assert.equal(badDisc.status, 400);

      const okRes = await fetch(`${baseUrl}/api/provider/packages`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          title: 'Full Electrical Check',
          description: 'Complete checkup',
          service_ids: ['s1', 's2'],
          discount_percent: 20,
          duration_minutes: 120,
        }),
      });
      assert.equal(okRes.status, 201);
      const body = await okRes.json();
      assert.equal(body.success, true);
      assert.equal(insertedPackagePrice, 1200);
      assert.equal(body.package.services.length, 2);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});

test('POST /api/packages/:id/book enforces self-booking block, inactive block, and server price snapshot', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;

  let packageRow = {
    id: 'pkg-1',
    provider_id: 'prov-1',
    title: 'Home Bundle',
    package_price: '1200.00',
    is_active: true,
    moderation_status: 'approved',
    provider_is_active: true,
    provider_user_verified: true,
    verification_status: 'verified',
    is_accepting_bookings: true,
    provider_name: 'Abebe Electrical',
  };

  let insertedPrice = null;

  db.query = async (sql, params) => {
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'customer', full_name: 'Sara', is_active: true, is_verified: true }] };
    }
    if (sql.includes('INSERT INTO notifications')) {
      return { rows: [{ id: 'notif-1' }] };
    }
    return { rows: [] };
  };

  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql, params) => {
        if (sql.includes('FROM service_packages sp')) {
          return { rows: [packageRow] };
        }
        if (sql.includes('FROM users u') && sql.includes('LEFT JOIN provider_profiles pp')) {
          return {
            rows: [{
              id: 'prov-1',
              is_active: true,
              is_verified: true,
              verification_status: 'verified',
              is_accepting_bookings: true,
            }],
          };
        }
        if (sql.includes('FROM provider_unavailable_dates')) {
          return { rows: [] };
        }
        if (sql.includes('FROM provider_availability')) {
          return { rows: [{ id: 'av-1', day_of_week: 3, is_available: true, start_time: '09:00', end_time: '17:00', slot_duration_minutes: 120 }] };
        }
        if (sql.includes('FROM bookings')) {
          return { rows: [] };
        }
        if (sql.includes('INSERT INTO bookings')) {
          insertedPrice = Number(params[8]);
          return {
            rows: [{
              id: 'bk-1',
              booking_code: params[0],
              service_id: null,
              package_id: 'pkg-1',
              customer_id: params[1],
              provider_id: params[2],
              booking_date: params[4],
              preferred_time: params[5],
              price: params[8],
              status: 'Pending',
              created_at: new Date().toISOString(),
            }],
          };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const selfToken = makeToken({ id: 'prov-1', role: 'customer', full_name: 'Self User' });
      const selfRes = await fetch(`${baseUrl}/api/packages/pkg-1/book`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${selfToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          booking_date: '2099-06-10',
          preferred_time: '09:00 AM',
          location: 'Debre Berhan',
        }),
      });
      assert.equal(selfRes.status, 400);

      const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Sara' });
      const okRes = await fetch(`${baseUrl}/api/packages/pkg-1/book`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${custToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          booking_date: '2099-06-10',
          preferred_time: '09:00 AM',
          location: 'Debre Berhan',
          price: 1,
        }),
      });
      assert.equal(okRes.status, 201);
      const okBody = await okRes.json();
      assert.equal(okBody.booking.package_id, 'pkg-1');
      assert.equal(okBody.booking.service_id, null);
      assert.equal(insertedPrice, 1200);

      packageRow = { ...packageRow, is_active: false, moderation_status: 'removed' };
      const removedRes = await fetch(`${baseUrl}/api/packages/pkg-1/book`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${custToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          booking_date: '2099-06-10',
          preferred_time: '11:00 AM',
          location: 'Debre Berhan',
        }),
      });
      assert.equal(removedRes.status, 409);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});

test('PATCH /api/admin/packages/:id/moderate enforces admin role and logs removal', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;

  let auditInserted = false;
  db.query = async (sql, params) => {
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      const id = params[0];
      return {
        rows: [{
          id,
          role: id === 'adm-1' ? 'admin' : 'customer',
          full_name: id === 'adm-1' ? 'Admin' : 'Sara',
          is_active: true,
          is_verified: true,
        }],
      };
    }
    if (sql.includes('INSERT INTO notifications')) {
      return { rows: [{ id: 'notif-1' }] };
    }
    return { rows: [] };
  };
  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql) => {
        if (sql.includes('UPDATE service_packages')) {
          return {
            rows: [{
              id: 'pkg-1',
              provider_id: 'prov-1',
              title: 'Home Bundle',
              moderation_status: 'removed',
              is_active: false,
            }],
          };
        }
        if (sql.includes('INSERT INTO admin_audit_logs')) {
          auditInserted = true;
          return { rows: [] };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const custToken = makeToken({ id: 'cust-1', role: 'customer' });
      const forbidden = await fetch(`${baseUrl}/api/admin/packages/pkg-1/moderate`, {
        method: 'PATCH',
        headers: { Authorization: `Bearer ${custToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ moderation_status: 'removed', moderation_reason: 'Spam' }),
      });
      assert.equal(forbidden.status, 403);

      const adminToken = makeToken({ id: 'adm-1', role: 'admin', full_name: 'Admin' });
      const ok = await fetch(`${baseUrl}/api/admin/packages/pkg-1/moderate`, {
        method: 'PATCH',
        headers: { Authorization: `Bearer ${adminToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ moderation_status: 'removed', moderation_reason: 'Policy violation' }),
      });
      assert.equal(ok.status, 200);
      assert.equal(auditInserted, true);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});
