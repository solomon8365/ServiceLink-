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

test('app loads and mounts complaint routes behind auth', async () => {
  const app = require('../src/app');
  assert.equal(typeof app, 'function');

  const postRes = await requestJson(app, 'POST', '/api/complaints');
  assert.equal(postRes.status, 401);
  assert.equal(postRes.body && postRes.body.success, false);

  const getRes = await requestJson(app, 'GET', '/api/complaints/my');
  assert.equal(getRes.status, 401);
  assert.equal(getRes.body && getRes.body.success, false);
});
