const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage8-disputes';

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

test('POST /api/v1/media/evidence enforces auth and customer/provider role', async () => {
  const origQuery = db.query;
  const adminToken = makeToken({ id: 'adm-1', role: 'admin', full_name: 'Admin', email: 'a@b.c' });
  db.query = async (sql) => {
    if (String(sql).toLowerCase().includes('from users')) {
      return { rows: [{ id: 'adm-1', role: 'admin', full_name: 'Admin', email: 'a@b.c', is_active: true }] };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const unauth = await fetch(`${baseUrl}/api/v1/media/evidence`, { method: 'POST' });
      assert.equal(unauth.status, 401);

      const adminRes = await fetch(`${baseUrl}/api/v1/media/evidence`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${adminToken}` },
      });
      assert.equal(adminRes.status, 403);
    });
  } finally {
    db.query = origQuery;
  }
});

test('POST /api/bookings/:id/confirm-completion enforces ownership and confirms awaiting bookings', async () => {
  const origQuery = db.query;
  const origWithTx = db.withTransaction;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  const otherToken = makeToken({ id: 'cust-2', role: 'customer', full_name: 'Sara', email: 's@b.c' });

  db.query = async (sql, params) => {
    if (String(sql).toLowerCase().includes('from users')) {
      const id = params?.[0];
      return { rows: [{ id, role: 'customer', full_name: 'User', email: 'u@b.c', is_active: true }] };
    }
    return { rows: [] };
  };

  db.withTransaction = async (fn) => {
    const client = {
      query: async (sql) => {
        const lower = String(sql).toLowerCase();
        if (lower.includes('from bookings b')) {
          return {
            rows: [
              {
                id: 'b-1',
                booking_code: 'SL-100',
                customer_id: 'cust-1',
                provider_id: 'prov-1',
                service_id: 'svc-1',
                status: 'Completed',
                quality_status: 'awaiting_confirmation',
                service_title: 'Pipe Repair',
                category_name: 'Plumbing',
                customer_name: 'Hana',
                provider_name: 'Dawit Plumbing',
              },
            ],
          };
        }
        if (lower.includes('update bookings')) {
          return {
            rows: [
              {
                id: 'b-1',
                booking_code: 'SL-100',
                customer_id: 'cust-1',
                provider_id: 'prov-1',
                service_id: 'svc-1',
                status: 'Completed',
                quality_status: 'confirmed',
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
      const forbidden = await fetch(`${baseUrl}/api/bookings/b-1/confirm-completion`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${otherToken}` },
      });
      assert.equal(forbidden.status, 403);

      const ok = await fetch(`${baseUrl}/api/bookings/b-1/confirm-completion`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${custToken}` },
      });
      assert.equal(ok.status, 200);
      const body = await ok.json();
      assert.equal(body.booking.quality_status, 'confirmed');
    });
  } finally {
    db.query = origQuery;
    db.withTransaction = origWithTx;
  }
});

test('POST /api/complaints rejects duplicate active booking disputes with 409 and creates categorized disputes', async () => {
  const origQuery = db.query;
  const origWithTx = db.withTransaction;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  const bookingId = '11111111-1111-4111-8111-111111111111';

  db.query = async (sql) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users') && lower.includes('where id = $1')) {
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    if (lower.includes('from bookings')) {
      return { rows: [{ id: bookingId, customer_id: 'cust-1', provider_id: 'prov-1' }] };
    }
    if (lower.includes('role = \'provider\'')) {
      return { rows: [{ id: 'prov-1' }] };
    }
    return { rows: [] };
  };

  let throwDup = false;
  db.withTransaction = async (fn) => {
    if (throwDup) {
      const err = new Error('duplicate key');
      err.code = '23505';
      throw err;
    }
    const client = {
      query: async (sql) => {
        if (String(sql).toLowerCase().includes('insert into complaints')) {
          return {
            rows: [
              {
                id: 'cmp-1',
                complaint_code: 'CMP-123456',
                customer_id: 'cust-1',
                provider_id: 'prov-1',
                booking_id: bookingId,
                category: 'poor_quality',
                subject: 'Leaking pipe after fix',
                status: 'Open',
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
      const created = await fetch(`${baseUrl}/api/complaints`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          booking_id: bookingId,
          category: 'poor_quality',
          subject: 'Leaking pipe after fix',
          description: 'The pipe is still leaking after the provider left.',
        }),
      });
      assert.equal(created.status, 201);
      const body = await created.json();
      assert.equal(body.complaint.category, 'poor_quality');

      throwDup = true;
      const dupRes = await fetch(`${baseUrl}/api/complaints`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          booking_id: bookingId,
          category: 'poor_quality',
          subject: 'Leaking pipe again',
          description: 'Duplicate submission for the same booking.',
        }),
      });
      assert.equal(dupRes.status, 409);
    });
  } finally {
    db.query = origQuery;
    db.withTransaction = origWithTx;
  }
});

test('GET /api/complaints/:id blocks unrelated users and PATCH /api/admin/complaints/:id locks closed disputes', async () => {
  const origQuery = db.query;
  const origWithTx = db.withTransaction;
  const unrelatedToken = makeToken({ id: 'cust-9', role: 'customer', full_name: 'Other', email: 'o@b.c' });
  const adminToken = makeToken({ id: 'adm-1', role: 'admin', full_name: 'Admin', email: 'a@b.c' });

  db.query = async (sql, params) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users')) {
      const id = params?.[0];
      return {
        rows: [
          {
            id,
            role: id === 'adm-1' ? 'admin' : 'customer',
            full_name: 'User',
            email: 'u@b.c',
            is_active: true,
          },
        ],
      };
    }
    if (lower.includes('from complaints cp')) {
      return {
        rows: [
          {
            id: 'cmp-1',
            customer_id: 'cust-1',
            provider_id: 'prov-1',
            status: 'Open',
          },
        ],
      };
    }
    return { rows: [] };
  };

  db.withTransaction = async (fn) => {
    const client = {
      query: async (sql) => {
        if (String(sql).toLowerCase().includes('from complaints where id = $1 for update')) {
          return { rows: [{ id: 'cmp-1', status: 'Resolved', customer_id: 'cust-1', provider_id: 'prov-1' }] };
        }
        return { rows: [] };
      },
    };
    return fn(client);
  };

  try {
    await withServer(async (baseUrl) => {
      const forbidden = await fetch(`${baseUrl}/api/complaints/cmp-1`, {
        headers: { Authorization: `Bearer ${unrelatedToken}` },
      });
      assert.equal(forbidden.status, 403);

      const locked = await fetch(`${baseUrl}/api/admin/complaints/cmp-1`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${adminToken}`,
        },
        body: JSON.stringify({ status: 'Open', admin_notes: 'Trying to reopen' }),
      });
      assert.equal(locked.status, 409);
    });
  } finally {
    db.query = origQuery;
    db.withTransaction = origWithTx;
  }
});
