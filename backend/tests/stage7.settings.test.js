const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');
const bcrypt = require('bcryptjs');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage7-settings';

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

test('settings endpoints require authentication', async () => {
  await withServer(async (baseUrl) => {
    const r1 = await fetch(`${baseUrl}/api/users/me/settings`);
    const r2 = await fetch(`${baseUrl}/api/users/me/password`, { method: 'PATCH' });
    const r3 = await fetch(`${baseUrl}/api/users/me/email`, { method: 'PATCH' });
    const r4 = await fetch(`${baseUrl}/api/users/me/deletion-request`, { method: 'POST' });
    assert.equal(r1.status, 401);
    assert.equal(r2.status, 401);
    assert.equal(r3.status, 401);
    assert.equal(r4.status, 401);
  });
});

test('GET and PUT /api/users/me/settings return defaults and validate/save updates', async () => {
  const origQuery = db.query;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });

  db.query = async (sql) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users')) {
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    if (lower.includes('from user_preferences')) {
      return { rows: [] };
    }
    if (lower.includes('from user_devices')) {
      return { rows: [{ active_devices: 2 }] };
    }
    if (lower.includes('from account_deletion_requests')) {
      return { rows: [] };
    }
    if (lower.includes('insert into user_preferences')) {
      return {
        rows: [
          {
            notification_prefs: {
              booking_updates: true,
              provider_responses: true,
              messages: false,
              reminders: true,
              promotions: false,
            },
            theme_mode: 'dark',
            language: 'am',
            date_format: 'dd/MM/yyyy',
            currency_display: 'ETB',
          },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const getRes = await fetch(`${baseUrl}/api/users/me/settings`, {
        headers: { Authorization: `Bearer ${custToken}` },
      });
      assert.equal(getRes.status, 200);
      const getBody = await getRes.json();
      assert.equal(getBody.settings.theme_mode, 'system');
      assert.equal(getBody.settings.language, 'en');
      assert.equal(getBody.settings.active_devices, 2);

      const badPut = await fetch(`${baseUrl}/api/users/me/settings`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({ theme_mode: 'neon', language: 'en' }),
      });
      assert.equal(badPut.status, 400);

      const okPut = await fetch(`${baseUrl}/api/users/me/settings`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          theme_mode: 'dark',
          language: 'am',
          date_format: 'dd/MM/yyyy',
          currency_display: 'ETB',
          notification_preferences: { messages: false },
        }),
      });
      assert.equal(okPut.status, 200);
      const putBody = await okPut.json();
      assert.equal(putBody.settings.theme_mode, 'dark');
      assert.equal(putBody.settings.language, 'am');
    });
  } finally {
    db.query = origQuery;
  }
});

test('PATCH /api/users/me/password and /email enforce password verification', async () => {
  const origQuery = db.query;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  const hash = await bcrypt.hash('secret123', 4);

  db.query = async (sql) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('select password_hash from users')) {
      return { rows: [{ password_hash: hash }] };
    }
    if (lower.includes('from users where lower(email)')) {
      return { rows: [] };
    }
    if (lower.includes('update users set email')) {
      return {
        rows: [
          {
            id: 'cust-1',
            full_name: 'Hana',
            email: 'hana.new@example.com',
            phone: '+251900000000',
            role: 'customer',
            is_verified: true,
            is_active: true,
          },
        ],
      };
    }
    if (lower.includes('from users')) {
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const wrongPass = await fetch(`${baseUrl}/api/users/me/password`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          current_password: 'wrong',
          new_password: 'newpassword',
          confirm_password: 'newpassword',
        }),
      });
      assert.equal(wrongPass.status, 401);

      const okPass = await fetch(`${baseUrl}/api/users/me/password`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          current_password: 'secret123',
          new_password: 'newpassword',
          confirm_password: 'newpassword',
        }),
      });
      assert.equal(okPass.status, 200);

      const okEmail = await fetch(`${baseUrl}/api/users/me/email`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({
          current_password: 'secret123',
          email: 'hana.new@example.com',
        }),
      });
      assert.equal(okEmail.status, 200);
      const emailBody = await okEmail.json();
      assert.equal(emailBody.user.email, 'hana.new@example.com');
    });
  } finally {
    db.query = origQuery;
  }
});

test('POST /api/users/me/deletion-request blocks admin and accepts customer request', async () => {
  const origQuery = db.query;
  const adminToken = makeToken({ id: 'adm-1', role: 'admin', full_name: 'Admin', email: 'a@b.c' });
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  const hash = await bcrypt.hash('secret123', 4);

  db.query = async (sql, params) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('select password_hash from users')) {
      return { rows: [{ password_hash: hash }] };
    }
    if (lower.includes('from account_deletion_requests')) {
      return { rows: [] };
    }
    if (lower.includes('from users') && !lower.includes('role = \'admin\'')) {
      const id = params?.[0];
      if (id === 'adm-1') {
        return { rows: [{ id: 'adm-1', role: 'admin', full_name: 'Admin', email: 'a@b.c', is_active: true }] };
      }
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const admRes = await fetch(`${baseUrl}/api/users/me/deletion-request`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${adminToken}`,
        },
        body: JSON.stringify({ current_password: 'secret123', reason: 'test' }),
      });
      assert.equal(admRes.status, 403);

      const custRes = await fetch(`${baseUrl}/api/users/me/deletion-request`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${custToken}`,
        },
        body: JSON.stringify({ current_password: 'secret123', reason: 'No longer needed' }),
      });
      assert.equal(custRes.status, 201);
    });
  } finally {
    db.query = origQuery;
  }
});
