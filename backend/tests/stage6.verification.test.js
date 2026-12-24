const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET = process.env.JWT_SECRET || 'test-jwt-secret-stage6';

const db = require('../src/config/db');
const app = require('../src/app');
const { ALLOWED_DOCUMENT_MIME_TYPES } = require('../src/services/mediaService');

function makeToken(user) {
  return jwt.sign(user, process.env.JWT_SECRET, { expiresIn: '1h' });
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

test('ALLOWED_DOCUMENT_MIME_TYPES accepts images and PDF only', () => {
  assert.equal(ALLOWED_DOCUMENT_MIME_TYPES.has('image/jpeg'), true);
  assert.equal(ALLOWED_DOCUMENT_MIME_TYPES.has('image/png'), true);
  assert.equal(ALLOWED_DOCUMENT_MIME_TYPES.has('image/webp'), true);
  assert.equal(ALLOWED_DOCUMENT_MIME_TYPES.has('application/pdf'), true);
  assert.equal(ALLOWED_DOCUMENT_MIME_TYPES.has('text/html'), false);
  assert.equal(ALLOWED_DOCUMENT_MIME_TYPES.has('application/javascript'), false);
});

test('POST /api/v1/media/documents enforces provider role', async () => {
  const origQuery = db.query;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  db.query = async (sql) => {
    if (String(sql).toLowerCase().includes('from users')) {
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const unauth = await fetch(`${baseUrl}/api/v1/media/documents`, { method: 'POST' });
      assert.equal(unauth.status, 401);

      const forbidden = await fetch(`${baseUrl}/api/v1/media/documents`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${custToken}` },
      });
      assert.equal(forbidden.status, 403);
    });
  } finally {
    db.query = origQuery;
  }
});

test('GET /api/v1/media/documents/:docId/access blocks non-owner customers', async () => {
  const origQuery = db.query;
  const custToken = makeToken({ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c' });
  db.query = async (sql) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users')) {
      return { rows: [{ id: 'cust-1', role: 'customer', full_name: 'Hana', email: 'h@b.c', is_active: true }] };
    }
    if (lower.includes('from provider_verification_documents')) {
      return {
        rows: [
          {
            id: 'doc-1',
            provider_id: 'prov-1',
            title: 'National ID',
            document_type: 'national_id',
            file_url: 'https://res.cloudinary.com/demo/image/upload/doc.png',
            public_id: '',
            resource_type: 'image',
            mime_type: 'image/png',
          },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const res = await fetch(`${baseUrl}/api/v1/media/documents/doc-1/access`, {
        headers: { Authorization: `Bearer ${custToken}` },
      });
      assert.equal(res.status, 403);
    });
  } finally {
    db.query = origQuery;
  }
});

test('GET /api/provider/verification returns status, documents, and history', async () => {
  const origQuery = db.query;
  const provToken = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c' });
  db.query = async (sql) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users') && !lower.includes('provider_profiles')) {
      return { rows: [{ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c', is_active: true }] };
    }
    if (lower.includes('from users u') && lower.includes('provider_profiles')) {
      return {
        rows: [
          {
            is_verified: false,
            verification_status: 'rejected',
            rejection_reason: 'Blurry ID photo',
            verification_notes: '',
            verified_at: null,
            submitted_at: '2026-06-01T10:00:00Z',
            resubmission_count: 1,
          },
        ],
      };
    }
    if (lower.includes('from provider_verification_documents')) {
      return {
        rows: [
          {
            id: 'doc-1',
            document_type: 'national_id',
            title: 'National ID',
            file_url: 'https://res.cloudinary.com/demo/image/upload/id.png',
            public_id: '',
            resource_type: 'image',
            mime_type: 'image/png',
            status: 'rejected',
            created_at: '2026-06-01T10:00:00Z',
          },
        ],
      };
    }
    if (lower.includes('from verification_history')) {
      return {
        rows: [
          { decision: 'rejected', reason: 'Blurry ID photo', decided_by: 'Admin', decided_at: '2026-06-02T10:00:00Z' },
        ],
      };
    }
    return { rows: [] };
  };

  try {
    await withServer(async (baseUrl) => {
      const res = await fetch(`${baseUrl}/api/provider/verification`, {
        headers: { Authorization: `Bearer ${provToken}` },
      });
      assert.equal(res.status, 200);
      const body = await res.json();
      assert.equal(body.success, true);
      assert.equal(body.verification.verification_status, 'rejected');
      assert.equal(body.verification.rejection_reason, 'Blurry ID photo');
      assert.equal(body.verification.documents.length, 1);
      assert.equal(body.verification.verification_history.length, 1);
    });
  } finally {
    db.query = origQuery;
  }
});

test('POST /api/provider/verification/submit requires documents and allows resubmission', async () => {
  const origQuery = db.query;
  const origWithTx = db.withTransaction;
  const provToken = makeToken({ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c' });

  db.query = async (sql) => {
    const lower = String(sql).toLowerCase();
    if (lower.includes('from users') && !lower.includes('role = \'admin\'')) {
      return { rows: [{ id: 'prov-1', role: 'provider', full_name: 'Abebe', email: 'a@b.c', is_active: true }] };
    }
    return { rows: [] };
  };

  let docCount = 0;
  db.withTransaction = async (fn) => {
    const client = {
      query: async (sql) => {
        const lower = String(sql).toLowerCase();
        if (lower.includes('from provider_profiles')) {
          return { rows: [{ verification_status: 'rejected', resubmission_count: 0 }] };
        }
        if (lower.includes('count(*)::int as cnt')) {
          return { rows: [{ cnt: docCount }] };
        }
        return { rows: [] };
      },
    };
    return fn(client);
  };

  try {
    await withServer(async (baseUrl) => {
      docCount = 0;
      const missingDocs = await fetch(`${baseUrl}/api/provider/verification/submit`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${provToken}`,
        },
        body: JSON.stringify({ note: 'Please review' }),
      });
      assert.equal(missingDocs.status, 400);

      docCount = 1;
      const resubmitted = await fetch(`${baseUrl}/api/provider/verification/submit`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${provToken}`,
        },
        body: JSON.stringify({ note: 'Uploaded clearer ID' }),
      });
      assert.equal(resubmitted.status, 200);
      const body = await resubmitted.json();
      assert.equal(body.success, true);
      assert.equal(body.verification_status, 'pending');
    });
  } finally {
    db.query = origQuery;
    db.withTransaction = origWithTx;
  }
});
