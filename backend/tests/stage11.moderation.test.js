const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage11-moderation';

const db = require('../src/config/db');
const app = require('../src/app');
const { evaluateServiceModeration } = require('../src/services/moderationService');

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

test('evaluateServiceModeration flags at threshold 3 and auto-suspends at threshold 5', async () => {
  let count = 3;
  const actions = [];
  const fakeClient = {
    query: async (sql, params) => {
      if (sql.includes('FROM moderation_settings')) {
        return {
          rows: [
            { key: 'flag_threshold', int_value: 3 },
            { key: 'auto_suspend_threshold', int_value: 5 },
          ],
        };
      }
      if (sql.includes('COUNT(DISTINCT customer_id)')) {
        return { rows: [{ active_report_count: count }] };
      }
      if (sql.includes('UPDATE services')) {
        actions.push({ type: 'update', params });
        return { rows: [] };
      }
      if (sql.includes('INSERT INTO service_moderation_events')) {
        actions.push({ type: 'event', params });
        return { rows: [] };
      }
      return { rows: [] };
    },
  };

  const flagRes = await evaluateServiceModeration(fakeClient, 'svc-1', 'approved');
  assert.equal(flagRes.transition, 'flagged');
  assert.equal(flagRes.nextStatus, 'flagged');

  count = 5;
  const suspendRes = await evaluateServiceModeration(fakeClient, 'svc-1', 'flagged');
  assert.equal(suspendRes.transition, 'temporarily_suspended');
  assert.equal(suspendRes.nextStatus, 'temporarily_suspended');
  assert.equal(actions.filter((a) => a.type === 'event').length, 2);
});

test('POST /api/services/:id/report blocks self-reporting and duplicate reports', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;

  let duplicateFound = false;
  db.query = async (sql, params) => {
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'customer', full_name: 'Customer', is_active: true }] };
    }
    return { rows: [] };
  };
  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql) => {
        if (sql.includes('FROM services') && sql.includes('FOR UPDATE')) {
          return { rows: [{ id: 'svc-1', provider_id: 'prov-1', title: 'Wiring', is_active: true, moderation_status: 'approved' }] };
        }
        if (sql.includes('FROM service_reports WHERE service_id')) {
          return { rows: duplicateFound ? [{ id: 'rep-1' }] : [] };
        }
        if (sql.includes('INSERT INTO service_reports')) {
          return { rows: [{ id: 'rep-1', service_id: 'svc-1', reason: 'incorrect_pricing', status: 'pending' }] };
        }
        if (sql.includes('FROM moderation_settings')) {
          return { rows: [{ key: 'flag_threshold', int_value: 3 }, { key: 'auto_suspend_threshold', int_value: 5 }] };
        }
        if (sql.includes('COUNT(DISTINCT customer_id)')) {
          return { rows: [{ active_report_count: 1 }] };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const selfToken = makeToken({ id: 'prov-1', role: 'customer', full_name: 'Self' });
      const selfRes = await fetch(`${baseUrl}/api/services/svc-1/report`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${selfToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'incorrect_pricing' }),
      });
      assert.equal(selfRes.status, 400);

      const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Sara' });
      const okRes = await fetch(`${baseUrl}/api/services/svc-1/report`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${custToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'incorrect_pricing', details: 'Price doubled on arrival' }),
      });
      assert.equal(okRes.status, 201);

      duplicateFound = true;
      const dupRes = await fetch(`${baseUrl}/api/services/svc-1/report`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${custToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ reason: 'incorrect_pricing' }),
      });
      assert.equal(dupRes.status, 409);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});

test('POST /api/provider/services/:id/appeal enforces ownership and suspended/flagged status', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;

  db.query = async (sql, params) => {
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'provider', full_name: 'Provider', is_active: true }] };
    }
    if (sql.includes('INSERT INTO notifications')) {
      return { rows: [] };
    }
    return { rows: [] };
  };
  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql) => {
        if (sql.includes('FROM services') && sql.includes('FOR UPDATE')) {
          return { rows: [{ id: 'svc-1', provider_id: 'prov-1', title: 'Wiring', moderation_status: 'temporarily_suspended' }] };
        }
        if (sql.includes('FROM service_moderation_appeals')) {
          return { rows: [] };
        }
        if (sql.includes('INSERT INTO service_moderation_appeals')) {
          return { rows: [{ id: 'app-1', service_id: 'svc-1', status: 'pending' }] };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const otherToken = makeToken({ id: 'prov-2', role: 'provider' });
      const forbidden = await fetch(`${baseUrl}/api/provider/services/svc-1/appeal`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${otherToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ message: 'Please review my updated pricing details.' }),
      });
      assert.equal(forbidden.status, 403);

      const ownerToken = makeToken({ id: 'prov-1', role: 'provider' });
      const ok = await fetch(`${baseUrl}/api/provider/services/svc-1/appeal`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${ownerToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ message: 'Updated description and transparent pricing.' }),
      });
      assert.equal(ok.status, 201);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});

test('PATCH /api/admin/moderation/appeals/:appealId restores service and logs audit', async () => {
  const originalQuery = db.query;
  const originalWithTx = db.withTransaction;
  let auditLogged = false;

  db.query = async (sql, params) => {
    if (sql.includes('FROM users') && sql.includes('WHERE id = $1')) {
      return { rows: [{ id: params[0], role: 'admin', full_name: 'Admin', is_active: true }] };
    }
    if (sql.includes('INSERT INTO notifications')) {
      return { rows: [] };
    }
    return { rows: [] };
  };
  db.withTransaction = async (fn) => {
    const fakeClient = {
      query: async (sql) => {
        if (sql.includes('UPDATE service_moderation_appeals')) {
          return { rows: [{ id: 'app-1', service_id: 'svc-1', provider_id: 'prov-1', status: 'approved' }] };
        }
        if (sql.includes('COUNT(DISTINCT customer_id)')) {
          return { rows: [{ active_report_count: 5 }] };
        }
        if (sql.includes('INSERT INTO admin_audit_logs')) {
          auditLogged = true;
          return { rows: [] };
        }
        return { rows: [] };
      },
    };
    return fn(fakeClient);
  };

  try {
    await withServer(async (baseUrl) => {
      const adminToken = makeToken({ id: 'adm-1', role: 'admin' });
      const res = await fetch(`${baseUrl}/api/admin/moderation/appeals/app-1`, {
        method: 'PATCH',
        headers: { Authorization: `Bearer ${adminToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'approved', admin_note: 'Verified fix' }),
      });
      assert.equal(res.status, 200);
      assert.equal(auditLogged, true);
    });
  } finally {
    db.query = originalQuery;
    db.withTransaction = originalWithTx;
  }
});
