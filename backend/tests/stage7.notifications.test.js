const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');

function freshRequire(file) {
  const p = path.resolve(__dirname, '..', file);
  delete require.cache[p];
  return p;
}

function loadNotificationService({ insertRow, tokenRows = [], adminRows = [], firebaseReady = false, sendResult, sendThrows }) {
  const dbPath = freshRequire('src/config/db.js');
  const fbPath = freshRequire('src/config/firebase.js');
  const svcPath = freshRequire('src/services/notificationService.js');

  const calls = { queries: [], sends: [] };
  const dbMock = {
    query: async (sql, params) => {
      calls.queries.push({ sql: String(sql), params });
      const s = String(sql);
      if (s.includes('INSERT INTO notifications')) return { rows: [insertRow] };
      if (s.includes('FROM device_fcm_tokens')) return { rows: tokenRows };
      if (s.includes("FROM users WHERE role = 'admin'")) return { rows: adminRows };
      if (s.includes('UPDATE device_fcm_tokens')) return { rows: [] };
      return { rows: [] };
    },
  };
  const firebaseMock = {
    isFirebaseReady: () => firebaseReady,
    admin: {
      messaging: () => ({
        sendEachForMulticast: async (payload) => {
          calls.sends.push(payload);
          if (sendThrows) throw sendThrows;
          return sendResult || { failureCount: 0, responses: (payload.tokens || []).map(() => ({ success: true })) };
        },
      }),
    },
  };

  require.cache[dbPath] = { id: dbPath, filename: dbPath, loaded: true, exports: dbMock };
  require.cache[fbPath] = { id: fbPath, filename: fbPath, loaded: true, exports: firebaseMock };

  const svc = require(svcPath);
  return { svc, calls, dbPath, fbPath, svcPath };
}

function cleanup(paths) {
  for (const p of paths) delete require.cache[p];
}

async function waitTick() {
  await new Promise((resolve) => setImmediate(resolve));
  await new Promise((resolve) => setImmediate(resolve));
}

test('createAndSendNotification stores DB notification and does not require FCM', async () => {
  const insertRow = {
    id: 'n1', user_id: 'u1', title: 'T', message: 'M', type: 'booking', category_tag: 'Booking', reference_id: 'b1', data: {}, is_read: false,
  };
  const { svc, calls, dbPath, fbPath, svcPath } = loadNotificationService({ insertRow, firebaseReady: false });
  try {
    const result = await svc.createAndSendNotification({
      userId: 'u1', title: 'T', message: 'M', type: 'booking', categoryTag: 'Booking', referenceId: 'b1',
    });
    assert.equal(result.id, 'n1');
    assert.equal(calls.queries.filter(q => q.sql.includes('INSERT INTO notifications')).length, 1);
    await waitTick();
    assert.equal(calls.sends.length, 0);
  } finally {
    cleanup([dbPath, fbPath, svcPath]);
  }
});

test('createAndSendNotification still succeeds when FCM dispatch throws', async () => {
  const insertRow = {
    id: 'n2', user_id: 'u2', title: 'Hi', message: 'Body', type: 'booking', category_tag: 'Booking', reference_id: 'b2', data: {}, is_read: false,
  };
  const { svc, calls, dbPath, fbPath, svcPath } = loadNotificationService({
    insertRow,
    tokenRows: [{ id: 't1', fcm_token: 'tok-1' }],
    firebaseReady: true,
    sendThrows: new Error('fcm down'),
  });
  try {
    const result = await svc.createAndSendNotification({
      userId: 'u2', title: 'Hi', message: 'Body', type: 'booking', categoryTag: 'Booking', referenceId: 'b2',
    });
    assert.equal(result.id, 'n2');
    await waitTick();
    assert.equal(calls.sends.length, 1);
    // No throw escaped; invalid-token cleanup not attempted because send threw before response.
    assert.equal(calls.queries.filter(q => q.sql.includes('UPDATE device_fcm_tokens')).length, 0);
  } finally {
    cleanup([dbPath, fbPath, svcPath]);
  }
});

test('createAndSendNotification removes invalid FCM tokens after partial failure', async () => {
  const insertRow = {
    id: 'n3', user_id: 'u3', title: 'T', message: 'M', type: 'general', category_tag: 'Update', reference_id: '', data: {}, is_read: false,
  };
  const { svc, calls, dbPath, fbPath, svcPath } = loadNotificationService({
    insertRow,
    tokenRows: [{ id: 't1', fcm_token: 'bad-token' }, { id: 't2', fcm_token: 'good-token' }],
    firebaseReady: true,
    sendResult: {
      failureCount: 1,
      responses: [
        { success: false, error: { code: 'messaging/registration-token-not-registered' } },
        { success: true },
      ],
    },
  });
  try {
    await svc.createAndSendNotification({ userId: 'u3', title: 'T', message: 'M' });
    await waitTick();
    const cleanupQueries = calls.queries.filter(q => q.sql.includes('UPDATE device_fcm_tokens'));
    assert.equal(cleanupQueries.length, 1);
    assert.deepEqual(cleanupQueries[0].params, [['bad-token']]);
  } finally {
    cleanup([dbPath, fbPath, svcPath]);
  }
});

test('notifyAllAdmins creates notification for each active admin', async () => {
  const insertRow = { id: 'n4', user_id: 'admin1', title: 'A', message: 'M', type: 'admin_alert', category_tag: 'System', reference_id: '', data: {}, is_read: false };
  const { svc, calls, dbPath, fbPath, svcPath } = loadNotificationService({
    insertRow,
    adminRows: [{ id: 'admin1' }, { id: 'admin2' }],
    firebaseReady: false,
  });
  try {
    await svc.notifyAllAdmins({ title: 'A', message: 'M', referenceId: 'r1' });
    const inserts = calls.queries.filter(q => q.sql.includes('INSERT INTO notifications'));
    assert.equal(inserts.length, 2);
    assert.equal(inserts[0].params[0], 'admin1');
    assert.equal(inserts[1].params[0], 'admin2');
  } finally {
    cleanup([dbPath, fbPath, svcPath]);
  }
});
