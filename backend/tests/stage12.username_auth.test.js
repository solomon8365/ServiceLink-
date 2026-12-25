const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const bcrypt = require('bcryptjs');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'servicelink-test-jwt-secret-123456';

const db = require('../src/config/db');
const { normalizeUsername, isValidUsername, serializeUser } = require('../src/routes/authRoutes');
const app = require('../src/app');

function postJson(path, payload) {
  return new Promise((resolve, reject) => {
    const server = http.createServer(app);
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      fetch('http://127.0.0.1:' + port + path, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })
        .then(async (res) => {
          const body = await res.json().catch(() => null);
          server.close(() => resolve({ status: res.status, body }));
        })
        .catch((err) => server.close(() => reject(err)));
    });
    server.on('error', reject);
  });
}

test('normalizeUsername and isValidUsername validate and normalize properly', () => {
  assert.equal(normalizeUsername('  Admin.User  '), 'admin.user');
  assert.equal(isValidUsername('admin'), true);
  assert.equal(isValidUsername('abebe.electrical'), true);
  assert.equal(isValidUsername('user_01-test'), true);
  assert.equal(isValidUsername('ab'), false);
  assert.equal(isValidUsername('user@email.com'), false);
  assert.equal(isValidUsername('user..name'), false);
  assert.equal(isValidUsername('.username'), false);
  assert.equal(isValidUsername('username-'), false);
  assert.equal(isValidUsername('user name'), false);
});

test('serializeUser exposes username without password_hash', () => {
  const serialized = serializeUser({
    id: 'u-1',
    full_name: 'Test User',
    username: 'test.user',
    email: 'test@example.com',
    phone: '0911000000',
    role: 'customer',
    password_hash: 'secret-hash',
    is_verified: true,
    is_active: true,
  });
  assert.equal(serialized.username, 'test.user');
  assert.equal('password_hash' in serialized, false);
});

test('POST /api/auth/login rejects empty or email-like usernames with 400', async () => {
  const emptyRes = await postJson('/api/auth/login', { username: '', password: 'Password1' });
  assert.equal(emptyRes.status, 400);
  assert.equal(emptyRes.body.success, false);

  const emailRes = await postJson('/api/auth/login', {
    username: 'user@example.com',
    password: 'Password1',
  });
  assert.equal(emailRes.status, 400);
  assert.equal(emailRes.body.success, false);
});

test('POST /api/auth/login authenticates admin, customer, and provider by case-insensitive username', async () => {
  const originalQuery = db.query;
  const passHash = await bcrypt.hash('Secret123!', 10);

  const mockUsers = {
    admin: {
      id: '00000000-0000-0000-0000-000000000001',
      full_name: 'System Admin',
      username: 'admin',
      email: 'admin@servicelink.com',
      phone: '+1234567890',
      password_hash: passHash,
      role: 'admin',
      is_verified: true,
      is_active: true,
      created_at: new Date().toISOString(),
    },
    solomon: {
      id: '00000000-0000-0000-0000-000000000002',
      full_name: 'Solomon',
      username: 'solomon',
      email: 'solomon@example.com',
      phone: '+251911000001',
      password_hash: passHash,
      role: 'customer',
      is_verified: true,
      is_active: true,
      created_at: new Date().toISOString(),
    },
    'abebe.elec': {
      id: '00000000-0000-0000-0000-000000000003',
      full_name: 'Abebe',
      username: 'abebe.elec',
      email: 'abebe@example.com',
      phone: '+251911000002',
      password_hash: passHash,
      role: 'provider',
      is_verified: true,
      is_active: true,
      created_at: new Date().toISOString(),
    },
  };

  db.query = async (sql, params) => {
    if (String(sql).includes('FROM users') && String(sql).includes('LOWER(username)')) {
      const key = String(params[0] || '').toLowerCase();
      return { rows: mockUsers[key] ? [mockUsers[key]] : [] };
    }
    return { rows: [] };
  };

  try {
    for (const [inputUsername, expectedRole] of [
      ['Admin', 'admin'],
      ['SOLOMON', 'customer'],
      ['Abebe.Elec', 'provider'],
    ]) {
      const res = await postJson('/api/auth/login', {
        username: inputUsername,
        password: 'Secret123!',
      });
      assert.equal(res.status, 200);
      assert.equal(res.body.success, true);
      assert.ok(res.body.token);
      assert.equal(res.body.user.role, expectedRole);
      assert.equal(res.body.user.username, inputUsername.toLowerCase());
      assert.equal('password_hash' in res.body.user, false);
    }

    const wrongPass = await postJson('/api/auth/login', {
      username: 'admin',
      password: 'WrongPassword',
    });
    assert.equal(wrongPass.status, 401);

    const unknownUser = await postJson('/api/auth/login', {
      username: 'nonexistent.user',
      password: 'Secret123!',
    });
    assert.equal(unknownUser.status, 401);
  } finally {
    db.query = originalQuery;
  }
});

test('POST /api/auth/register rejects invalid or duplicate usernames', async () => {
  const originalQuery = db.query;
  db.query = async (sql, params) => {
    if (String(sql).includes('LOWER(username)')) {
      return { rows: params[0] === 'taken.user' ? [{ id: 'existing-id' }] : [] };
    }
    return { rows: [] };
  };

  try {
    const invalidRes = await postJson('/api/auth/register', {
      full_name: 'Test User',
      username: 'bad@user',
      email: 'new@example.com',
      phone: '0911223344',
      password: 'Password1',
      confirm_password: 'Password1',
      role: 'customer',
    });
    assert.equal(invalidRes.status, 400);

    const dupRes = await postJson('/api/auth/register', {
      full_name: 'Test User',
      username: 'Taken.User',
      email: 'new@example.com',
      phone: '0911223344',
      password: 'Password1',
      confirm_password: 'Password1',
      role: 'customer',
    });
    assert.equal(dupRes.status, 409);
  } finally {
    db.query = originalQuery;
  }
});
