const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');

function requestJson(app, method, path) {
  return new Promise((resolve, reject) => {
    const server = http.createServer(app);
    server.listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      fetch('http://127.0.0.1:' + port + path, { method })
        .then(async (res) => {
          const body = await res.json().catch(() => null);
          server.close(() => resolve({ status: res.status, body }));
        })
        .catch((err) => server.close(() => reject(err)));
    });
    server.on('error', reject);
  });
}

test('notification and device token routes require auth', async () => {
  const app = require('../src/app');
  const endpoints = [
    ['POST', '/api/v1/devices/fcm-token'],
    ['DELETE', '/api/v1/devices/fcm-token?fcm_token=test-token'],
    ['GET', '/api/v1/notifications'],
    ['GET', '/api/v1/notifications/unread-count'],
    ['PATCH', '/api/v1/notifications/00000000-0000-0000-0000-000000000000/read'],
    ['PATCH', '/api/v1/notifications/read-all'],
  ];

  for (const [method, endpointPath] of endpoints) {
    const res = await requestJson(app, method, endpointPath);
    assert.equal(res.status, 401, method + ' ' + endpointPath + ' should require auth');
    assert.equal(res.body && res.body.success, false);
  }
});
