const { Pool } = require('pg');

function parseBoolean(value, fallback = false) {
  if (value === undefined || value === null) {
    return fallback;
  }

  const normalized = String(value).trim().toLowerCase();
  if (['true', '1', 'yes', 'on'].includes(normalized)) {
    return true;
  }
  if (['false', '0', 'no', 'off'].includes(normalized)) {
    return false;
  }
  return fallback;
}

function parsePositiveInteger(value, fallback) {
  const parsed = Number.parseInt(String(value ?? ''), 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

function parseHostFromConnectionString(connectionString) {
  try {
    return new URL(connectionString).hostname;
  } catch (err) {
    return '';
  }
}

function resolveSslConfig(connectionString) {
  const poolerHost = parseHostFromConnectionString(connectionString);
  const connectionStringRequiresSsl = /[?&]sslmode=require(?:&|$)/i.test(connectionString || '');
  const supabaseHost = /(^|\.)supabase\.com$/i.test(poolerHost);
  const sslRequested = parseBoolean(process.env.PGSSL, false);
  const sslModeDisabled = ['disable', 'allow', 'prefer']
    .includes(String(process.env.PGSSLMODE || '').trim().toLowerCase());
  const shouldUseSsl = (sslRequested || connectionStringRequiresSsl || supabaseHost) && !sslModeDisabled;

  if (!shouldUseSsl) {
    return false;
  }

  return {
    rejectUnauthorized: parseBoolean(process.env.PGSSL_REJECT_UNAUTHORIZED, true),
  };
}

function validateDatabaseConfig(connectionString, explicitConfig) {
  const hasExplicitConfig = Boolean(explicitConfig.host && explicitConfig.database && explicitConfig.user);
  if (!connectionString && !hasExplicitConfig) {
    console.warn('[PostgreSQL] DATABASE_URL and PG* host/database/user settings are missing; using localhost defaults.');
  }
}

const databaseUrl = String(process.env.DATABASE_URL || '').trim();
const ssl = resolveSslConfig(databaseUrl);
const explicitConfig = {
  host: process.env.PGHOST || 'localhost',
  port: parsePositiveInteger(process.env.PGPORT, 5432),
  database: process.env.PGDATABASE || 'servicelink',
  user: process.env.PGUSER || 'postgres',
  password: process.env.PGPASSWORD || '',
};

validateDatabaseConfig(databaseUrl, explicitConfig);

const poolConfig = databaseUrl
  ? {
      connectionString: databaseUrl,
      ssl,
      max: parsePositiveInteger(process.env.PGPOOL_MAX, 10),
      idleTimeoutMillis: parsePositiveInteger(process.env.PGPOOL_IDLE_TIMEOUT_MS, 30000),
      connectionTimeoutMillis: parsePositiveInteger(process.env.PGPOOL_CONNECTION_TIMEOUT_MS, 10000),
    }
  : {
      ...explicitConfig,
      ssl,
      max: parsePositiveInteger(process.env.PGPOOL_MAX, 10),
      idleTimeoutMillis: parsePositiveInteger(process.env.PGPOOL_IDLE_TIMEOUT_MS, 30000),
      connectionTimeoutMillis: parsePositiveInteger(process.env.PGPOOL_CONNECTION_TIMEOUT_MS, 10000),
    };

const pool = new Pool(poolConfig);

pool.on('error', (err) => {
  console.error('[PostgreSQL] Unexpected idle client error:', err.message);
});

async function query(text, params = []) {
  return pool.query(text, params);
}

async function withTransaction(callback) {
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const result = await callback(client);
    await client.query('COMMIT');
    return result;
  } catch (err) {
    try {
      await client.query('ROLLBACK');
    } catch (rollbackErr) {
      console.error('[PostgreSQL] Rollback failed:', rollbackErr.message);
    }
    throw err;
  } finally {
    client.release();
  }
}

async function closePool() {
  await pool.end();
}

module.exports = {
  pool,
  query,
  withTransaction,
  closePool,
};
