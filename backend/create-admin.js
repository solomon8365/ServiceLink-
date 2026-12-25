require('dotenv').config();
const { Pool } = require('pg');
const bcrypt = require('bcryptjs');

const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: { rejectUnauthorized: false }
});

async function createAdmin() {
  try {
    const passHash = await bcrypt.hash('Admin@123', 10);
    const res = await pool.query(`
      INSERT INTO users (full_name, username, email, password_hash, role, phone, is_active)
      VALUES ('System Admin', 'admin', 'admin@servicelink.com', $1, 'admin', '+1234567890', true)
      ON CONFLICT (email) DO UPDATE
      SET role = 'admin', username = 'admin', password_hash = $1, is_active = true
      RETURNING id, full_name, username, email, role, is_active;
    `, [passHash]);

    console.log('Admin user successfully created/updated:');
    console.log(res.rows[0]);
  } catch (err) {
    console.error('Error creating admin user:', err);
  } finally {
    await pool.end();
  }
}

createAdmin();
