const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');
const WebSocket = require('ws');

const db = require('../src/config/db');
const messagingService = require('../src/services/messagingService');
const {
  attachChatSocketServer,
  closeChatSocketServer,
} = require('../src/realtime/chatSocketServer');

const CUST_1 = '11111111-1111-4111-8111-111111111111';
const PROV_1 = '22222222-2222-4222-8222-222222222222';
const OTHER_USER = '33333333-3333-4333-8333-333333333333';
const ADMIN_1 = '44444444-4444-4444-8444-444444444444';
const BOOKING_1 = '55555555-5555-4555-8555-555555555555';
const CONV_1 = '66666666-6666-4666-8666-666666666666';
const MSG_1 = '77777777-7777-4777-8777-777777777777';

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

test('messaging REST endpoints require authentication and customer/provider roles', async () => {
  const app = require('../src/app');

  const endpoints = [
    ['POST', '/api/conversations'],
    ['GET', '/api/conversations'],
    ['GET', `/api/conversations/${CONV_1}/messages`],
    ['POST', `/api/conversations/${CONV_1}/messages`],
    ['PATCH', `/api/conversations/${CONV_1}/read`],
    ['GET', '/api/messages/unread-count'],
  ];

  for (const [method, endpoint] of endpoints) {
    const res = await requestJson(app, method, endpoint, method === 'POST' ? {} : null);
    assert.equal(res.status, 401, `${method} ${endpoint} should require auth`);
  }

  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';
  db.query = async () => ({
    rows: [{ id: ADMIN_1, role: 'admin', is_active: true, full_name: 'Admin' }],
  });

  try {
    const adminToken = jwt.sign({ sub: ADMIN_1, role: 'admin' }, process.env.JWT_SECRET);
    const forbidden = await requestJson(app, 'GET', '/api/conversations', null, {
      Authorization: 'Bearer ' + adminToken,
    });
    assert.equal(forbidden.status, 403);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});

test('messaging REST API supports conversation creation, duplicate prevention, participant auth, messages, read status, unread count, and notification privacy', async () => {
  const app = require('../src/app');
  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';

  const custToken = jwt.sign({ sub: CUST_1, role: 'customer' }, process.env.JWT_SECRET);
  const otherToken = jwt.sign({ sub: OTHER_USER, role: 'customer' }, process.env.JWT_SECRET);

  let convExists = false;
  let insertedNotification = null;

  db.query = async (sql, params = []) => {
    const text = String(sql);

    if (text.includes('FROM users') && text.includes('WHERE id = $1')) {
      const uid = params[0];
      if (uid === CUST_1) return { rows: [{ id: CUST_1, full_name: 'Abebe', role: 'customer', is_active: true }] };
      if (uid === PROV_1) return { rows: [{ id: PROV_1, full_name: 'Samuel', role: 'provider', is_active: true }] };
      if (uid === OTHER_USER) return { rows: [{ id: OTHER_USER, full_name: 'Other', role: 'customer', is_active: true }] };
      return { rows: [] };
    }

    if (text.includes('FROM bookings') && text.includes('WHERE id = $1')) {
      return {
        rows: [{ id: BOOKING_1, customer_id: CUST_1, provider_id: PROV_1, booking_code: 'BK-100' }],
      };
    }

    if (text.includes('SELECT id FROM conversations WHERE booking_id = $1')) {
      return { rows: convExists ? [{ id: CONV_1 }] : [] };
    }

    if (text.includes('INSERT INTO conversations')) {
      convExists = true;
      return { rows: [{ id: CONV_1 }] };
    }

    if (text.includes('FROM conversations c') && text.includes('WHERE c.id = $1')) {
      return {
        rows: [
          {
            id: CONV_1,
            customer_id: CUST_1,
            provider_id: PROV_1,
            booking_id: BOOKING_1,
            booking_code: 'BK-100',
            customer_public_name: 'Abebe',
            provider_public_name: 'Samuel K. Plumbing',
            last_message_preview: 'Hello!',
            last_message_at: '2026-12-22T12:00:00Z',
            created_at: '2026-12-22T12:00:00Z',
            updated_at: '2026-12-22T12:00:00Z',
          },
        ],
      };
    }

    if (text.includes('FROM conversations c') && text.includes('WHERE c.customer_id = $1 OR c.provider_id = $1')) {
      return {
        rows: [
          {
            id: CONV_1,
            customer_id: CUST_1,
            provider_id: PROV_1,
            booking_id: BOOKING_1,
            booking_code: 'BK-100',
            customer_public_name: 'Abebe',
            provider_public_name: 'Samuel K. Plumbing',
            last_message_preview: 'Hello!',
            last_message_at: '2026-12-22T12:00:00Z',
            unread_count: 1,
            created_at: '2026-12-22T12:00:00Z',
            updated_at: '2026-12-22T12:00:00Z',
          },
        ],
      };
    }

    if (text.includes('INSERT INTO messages')) {
      return {
        rows: [
          {
            id: MSG_1,
            conversation_id: params[0],
            sender_id: params[1],
            message_text: params[2],
            message_type: params[3],
            is_read: false,
            created_at: '2026-12-22T12:01:00Z',
          },
        ],
      };
    }

    if (text.includes('UPDATE conversations')) {
      return { rowCount: 1, rows: [] };
    }

    if (text.includes('INSERT INTO notifications')) {
      insertedNotification = { userId: params[0], title: params[1], message: params[2], type: params[3] };
      return {
        rows: [
          {
            id: 'notif-1',
            user_id: params[0],
            title: params[1],
            message: params[2],
            type: params[3],
            category_tag: params[4],
            reference_id: params[5],
            data: {},
            is_read: false,
            created_at: '2026-12-22T12:01:00Z',
          },
        ],
      };
    }

    if (text.includes('FROM messages m') && text.includes('WHERE m.conversation_id = $1')) {
      return {
        rows: [
          {
            id: MSG_1,
            conversation_id: CONV_1,
            sender_id: CUST_1,
            sender_name: 'Abebe',
            message_text: 'Secret pipe details',
            message_type: 'text',
            is_read: false,
            created_at: '2026-12-22T12:01:00Z',
          },
        ],
      };
    }

    if (text.includes('UPDATE messages') && text.includes('SET is_read = TRUE')) {
      return { rowCount: 1, rows: [] };
    }

    if (text.includes('COUNT(*)::int AS unread_count')) {
      return { rows: [{ unread_count: 2 }] };
    }

    return { rows: [] };
  };

  try {
    // 1. Create booking conversation
    const created = await requestJson(
      app,
      'POST',
      '/api/conversations',
      { booking_id: BOOKING_1 },
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(created.status, 201);
    assert.equal(created.body.conversation.id, CONV_1);

    // 2. Duplicate prevention returns existing conversation (200)
    const duplicate = await requestJson(
      app,
      'POST',
      '/api/conversations',
      { booking_id: BOOKING_1 },
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(duplicate.status, 200);
    assert.equal(duplicate.body.conversation.id, CONV_1);

    // 3. Unauthorized user cannot create conversation for another person's booking
    const hijackedBooking = await requestJson(
      app,
      'POST',
      '/api/conversations',
      { booking_id: BOOKING_1 },
      { Authorization: 'Bearer ' + otherToken }
    );
    assert.equal(hijackedBooking.status, 403);

    // 4. Unauthorized user cannot read or send to CONV_1
    const unauthHistory = await requestJson(
      app,
      'GET',
      `/api/conversations/${CONV_1}/messages`,
      null,
      { Authorization: 'Bearer ' + otherToken }
    );
    assert.equal(unauthHistory.status, 403);

    // 5. Malformed conversation ID returns 400
    const badId = await requestJson(
      app,
      'GET',
      '/api/conversations/not-a-uuid/messages',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(badId.status, 400);

    // 6. Invalid message content returns 400
    const emptyMsg = await requestJson(
      app,
      'POST',
      `/api/conversations/${CONV_1}/messages`,
      { message_text: '   ' },
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(emptyMsg.status, 400);

    // 7. Send valid message (derives sender_id from JWT, triggers privacy-safe notification)
    const sent = await requestJson(
      app,
      'POST',
      `/api/conversations/${CONV_1}/messages`,
      { message_text: 'Secret pipe details', sender_id: OTHER_USER },
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(sent.status, 201);
    assert.equal(sent.body.message.sender_id, CUST_1);
    await new Promise((r) => setTimeout(r, 20));
    assert.ok(insertedNotification);
    assert.equal(insertedNotification.userId, PROV_1);
    assert.equal(insertedNotification.message.includes('Secret pipe details'), false);

    // 8. History, read status, and unread count
    const history = await requestJson(
      app,
      'GET',
      `/api/conversations/${CONV_1}/messages`,
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(history.status, 200);
    assert.equal(history.body.messages.length, 1);

    const readRes = await requestJson(
      app,
      'PATCH',
      `/api/conversations/${CONV_1}/read`,
      {},
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(readRes.status, 200);
    assert.equal(readRes.body.updated_count, 1);

    const unreadRes = await requestJson(
      app,
      'GET',
      '/api/messages/unread-count',
      null,
      { Authorization: 'Bearer ' + custToken }
    );
    assert.equal(unreadRes.status, 200);
    assert.equal(unreadRes.body.unread_count, 2);
  } finally {
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});

test('WebSocket server enforces JWT auth, room participant authorization, and broadcasts persisted messages', async () => {
  const prevSecret = process.env.JWT_SECRET;
  const origQuery = db.query;
  process.env.JWT_SECRET = 'test-secret-key-at-least-16-chars';

  const custToken = jwt.sign({ sub: CUST_1, role: 'customer' }, process.env.JWT_SECRET);
  const provToken = jwt.sign({ sub: PROV_1, role: 'provider' }, process.env.JWT_SECRET);
  const otherToken = jwt.sign({ sub: OTHER_USER, role: 'customer' }, process.env.JWT_SECRET);

  db.query = async (sql, params = []) => {
    const text = String(sql);
    if (text.includes('FROM users') && text.includes('WHERE id = $1')) {
      const uid = params[0];
      if (uid === CUST_1) return { rows: [{ id: CUST_1, full_name: 'Abebe', role: 'customer', is_active: true }] };
      if (uid === PROV_1) return { rows: [{ id: PROV_1, full_name: 'Samuel', role: 'provider', is_active: true }] };
      if (uid === OTHER_USER) return { rows: [{ id: OTHER_USER, full_name: 'Other', role: 'customer', is_active: true }] };
      return { rows: [] };
    }
    if (text.includes('FROM conversations c') && text.includes('WHERE c.id = $1')) {
      return {
        rows: [
          {
            id: CONV_1,
            customer_id: CUST_1,
            provider_id: PROV_1,
            booking_id: BOOKING_1,
            customer_public_name: 'Abebe',
            provider_public_name: 'Samuel K. Plumbing',
          },
        ],
      };
    }
    if (text.includes('INSERT INTO messages')) {
      return {
        rows: [
          {
            id: MSG_1,
            conversation_id: params[0],
            sender_id: params[1],
            message_text: params[2],
            message_type: params[3],
            is_read: false,
            created_at: '2026-12-22T12:02:00Z',
          },
        ],
      };
    }
    return { rows: [], rowCount: 1 };
  };

  const server = http.createServer((req, res) => res.end('ok'));
  attachChatSocketServer(server, messagingService);

  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  const wsBase = `ws://127.0.0.1:${port}/ws/chat`;

  let otherWs = null;
  let provWs = null;
  let custWs = null;

  try {
    // 1. Unauthenticated socket rejected with 401
    await assert.rejects(
      () =>
        new Promise((resolve, reject) => {
          const ws = new WebSocket(wsBase);
          ws.on('open', resolve);
          ws.on('error', reject);
          ws.on('unexpected-response', (_req, res) => {
            res.resume();
            reject(new Error('HTTP ' + res.statusCode));
          });
        })
    );

    // 2. Non-participant cannot join CONV_1 room
    otherWs = new WebSocket(wsBase, { headers: { Authorization: 'Bearer ' + otherToken } });
    await new Promise((resolve, reject) => {
      otherWs.on('open', resolve);
      otherWs.on('error', reject);
    });
    otherWs.send(JSON.stringify({ type: 'join', conversation_id: CONV_1 }));
    const joinErr = await new Promise((resolve) => {
      otherWs.on('message', (data) => {
        const parsed = JSON.parse(String(data));
        if (parsed.type === 'error') resolve(parsed);
      });
    });
    assert.equal(joinErr.status, 403);
    otherWs.close();

    // 3. Provider joins CONV_1 and receives broadcast when Customer sends message
    provWs = new WebSocket(wsBase, { headers: { Authorization: 'Bearer ' + provToken } });
    await new Promise((resolve, reject) => {
      provWs.on('open', resolve);
      provWs.on('error', reject);
    });
    provWs.send(JSON.stringify({ type: 'join', conversation_id: CONV_1 }));
    await new Promise((resolve) => {
      provWs.on('message', (data) => {
        const parsed = JSON.parse(String(data));
        if (parsed.type === 'joined') resolve();
      });
    });

    custWs = new WebSocket(wsBase, { headers: { Authorization: 'Bearer ' + custToken } });
    await new Promise((resolve, reject) => {
      custWs.on('open', resolve);
      custWs.on('error', reject);
    });

    const broadcastPromise = new Promise((resolve) => {
      provWs.on('message', (data) => {
        const parsed = JSON.parse(String(data));
        if (parsed.type === 'new_message') resolve(parsed);
      });
    });

    custWs.send(
      JSON.stringify({
        type: 'send_message',
        conversation_id: CONV_1,
        message_text: 'On my way now',
      })
    );

    const broadcasted = await broadcastPromise;
    assert.equal(broadcasted.conversation_id, CONV_1);
    assert.equal(broadcasted.message.sender_id, CUST_1);
    assert.equal(broadcasted.message.message_text, 'On my way now');
  } finally {
    if (otherWs) otherWs.terminate();
    if (provWs) provWs.terminate();
    if (custWs) custWs.terminate();
    closeChatSocketServer();
    if (typeof server.closeAllConnections === 'function') {
      server.closeAllConnections();
    }
    await new Promise((resolve) => server.close(resolve));
    db.query = origQuery;
    if (prevSecret === undefined) delete process.env.JWT_SECRET;
    else process.env.JWT_SECRET = prevSecret;
  }
});
