const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });
const bcrypt = require('bcryptjs');
const db = require('../src/config/db');

const TEST_PASSWORD = process.env.DEMO_SEED_PASSWORD || 'DemoPass123!';

const MAP_TEST_PROVIDERS = [
  {
    code: 'MAP_TEST_01',
    full_name: 'Selamawit Bekele',
    business_name: 'Selamawit Pipe Care (TEST DATA)',
    email: 'selamawit.maptest@demo.servicelink.local',
    phone: '+251900003001',
    specialty: 'Plumbing & Leak Repair',
    location: 'Debre Berhan - ~1 km North (TEST DATA)',
    latitude: 9.6870,
    longitude: 39.5370,
    rating: 4.9,
    review_count: 14,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Plumbing', title: 'Leak Repair (TEST DATA)', price: 850 },
    ],
  },
  {
    code: 'MAP_TEST_02',
    full_name: 'Tewodros Alemu',
    business_name: 'Tewodros Power Fix (TEST DATA)',
    email: 'tewodros.maptest@demo.servicelink.local',
    phone: '+251900003002',
    specialty: 'Electrical & Breakers',
    location: 'Debre Berhan - ~2 km South (TEST DATA)',
    latitude: 9.6640,
    longitude: 39.5410,
    rating: 4.7,
    review_count: 11,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Electrical', title: 'Breaker Setup (TEST DATA)', price: 1100 },
    ],
  },
  {
    code: 'MAP_TEST_03',
    full_name: 'Tigist Haile',
    business_name: 'Tigist Sparkle Clean (TEST DATA)',
    email: 'tigist.maptest@demo.servicelink.local',
    phone: '+251900003003',
    specialty: 'Residential Deep Cleaning',
    location: 'Debre Berhan - ~4 km North-East (TEST DATA)',
    latitude: 9.7110,
    longitude: 39.5500,
    rating: 4.8,
    review_count: 9,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Cleaning', title: 'Home Deep Clean (TEST DATA)', price: 1400 },
    ],
  },
  {
    code: 'MAP_TEST_04',
    full_name: 'Getachew Tadesse',
    business_name: 'Getachew Woodcraft (TEST DATA)',
    email: 'getachew.maptest@demo.servicelink.local',
    phone: '+251900003004',
    specialty: 'Carpentry & Door Repair',
    location: 'Debre Berhan - ~6 km South-East (TEST DATA)',
    latitude: 9.6290,
    longitude: 39.5530,
    rating: 4.6,
    review_count: 7,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Carpentry', title: 'Door & Hinge Fix (TEST DATA)', price: 950 },
    ],
  },
  {
    code: 'MAP_TEST_05',
    full_name: 'Rahel Girma',
    business_name: 'Rahel Color Studio (TEST DATA)',
    email: 'rahel.maptest@demo.servicelink.local',
    phone: '+251900003005',
    specialty: 'Interior & Exterior Painting',
    location: 'Debre Berhan - ~9 km North-East (TEST DATA)',
    latitude: 9.7520,
    longitude: 39.5700,
    rating: 4.5,
    review_count: 6,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Painting', title: 'Room Painting (TEST DATA)', price: 2200 },
    ],
  },
  {
    code: 'MAP_TEST_06',
    full_name: 'Biruk Solomon',
    business_name: 'Biruk Tech Clinic (TEST DATA)',
    email: 'biruk.maptest@demo.servicelink.local',
    phone: '+251900003006',
    specialty: 'Computer Repair & IT',
    location: 'Debre Berhan - ~12 km South-West (TEST DATA)',
    latitude: 9.5800,
    longitude: 39.4900,
    rating: 4.9,
    review_count: 16,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Computer Repair', title: 'Laptop Diagnostics (TEST DATA)', price: 700 },
      { category: 'Computer Repair', title: 'SSD & RAM Upgrade (TEST DATA)', price: 1500 },
    ],
  },
  {
    code: 'MAP_TEST_07',
    full_name: 'Yared Mekonnen',
    business_name: 'Yared Home Plumb (TEST DATA)',
    email: 'yared.maptest@demo.servicelink.local',
    phone: '+251900003007',
    specialty: 'Plumbing Installations',
    location: 'Debre Berhan - ~18 km South-West (TEST DATA)',
    latitude: 9.5300,
    longitude: 39.4700,
    rating: 4.4,
    review_count: 5,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Plumbing', title: 'Pipe Fitting (TEST DATA)', price: 1050 },
    ],
  },
  {
    code: 'MAP_TEST_08',
    full_name: 'Chaltu Kebede',
    business_name: 'Chaltu Wire Pro (TEST DATA)',
    email: 'chaltu.maptest@demo.servicelink.local',
    phone: '+251900003008',
    specialty: 'Outdoor & Solar Wiring',
    location: 'Debre Berhan - ~25 km South-West (TEST DATA)',
    latitude: 9.4700,
    longitude: 39.4500,
    rating: 4.7,
    review_count: 8,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Electrical', title: 'Outdoor Lighting (TEST DATA)', price: 1500 },
    ],
  },
  {
    code: 'MAP_TEST_09',
    full_name: 'Kaleb Tesfaye',
    business_name: 'Kaleb Unverified (TEST DATA)',
    email: 'kaleb.maptest@demo.servicelink.local',
    phone: '+251900003009',
    specialty: 'Window Cleaning',
    location: 'Debre Berhan - Unverified (TEST DATA)',
    latitude: 9.6810,
    longitude: 39.5340,
    rating: 4.0,
    review_count: 2,
    is_active: true,
    is_verified: false,
    verification_status: 'pending',
    services: [
      { category: 'Cleaning', title: 'Window Wash (TEST DATA)', price: 600 },
    ],
  },
  {
    code: 'MAP_TEST_10',
    full_name: 'Fikru Desta',
    business_name: 'Fikru Inactive (TEST DATA)',
    email: 'fikru.maptest@demo.servicelink.local',
    phone: '+251900003010',
    specialty: 'Woodwork',
    location: 'Debre Berhan - Inactive (TEST DATA)',
    latitude: 9.6820,
    longitude: 39.5310,
    rating: 4.1,
    review_count: 3,
    is_active: false,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Carpentry', title: 'Shelf Repair (TEST DATA)', price: 800 },
    ],
  },
  {
    code: 'MAP_TEST_11',
    full_name: 'Marta Abebe',
    business_name: 'Marta No-Service (TEST DATA)',
    email: 'marta.maptest@demo.servicelink.local',
    phone: '+251900003011',
    specialty: 'Wall Painting',
    location: 'Debre Berhan - No Services (TEST DATA)',
    latitude: 9.6780,
    longitude: 39.5335,
    rating: 4.2,
    review_count: 4,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [],
  },
  {
    code: 'MAP_TEST_12',
    full_name: 'Girma Bekele',
    business_name: 'Girma Multi-Service (TEST DATA)',
    email: 'girma.maptest@demo.servicelink.local',
    phone: '+251900003012',
    specialty: 'PC & Network Support',
    location: 'Debre Berhan - ~2.2 km North-East (TEST DATA)',
    latitude: 9.6950,
    longitude: 39.5450,
    rating: 4.8,
    review_count: 12,
    is_active: true,
    is_verified: true,
    verification_status: 'verified',
    services: [
      { category: 'Computer Repair', title: 'OS Recovery (TEST DATA)', price: 750 },
      { category: 'Computer Repair', title: 'Hardware Clean (TEST DATA)', price: 550 },
    ],
  },
];

async function cleanup() {
  const res = await db.query(
    `DELETE FROM users WHERE email LIKE '%.maptest@demo.servicelink.local' RETURNING email`
  );
  console.log(`Cleaned up ${res.rows.length} MAP_TEST records.`);
}

async function seed() {
  const passwordHash = await bcrypt.hash(TEST_PASSWORD, 10);
  const catRes = await db.query('SELECT id, name FROM categories');
  const categoryMap = new Map(catRes.rows.map((c) => [c.name.toLowerCase(), c.id]));

  let inserted = 0;
  let updated = 0;

  for (const p of MAP_TEST_PROVIDERS) {
    const existing = await db.query('SELECT id FROM users WHERE email = $1', [p.email]);
    let userId;
    if (existing.rows.length > 0) {
      userId = existing.rows[0].id;
      await db.query(
        `UPDATE users SET full_name = $1, phone = $2, is_active = $3, is_verified = $4, updated_at = NOW() WHERE id = $5`,
        [p.full_name, p.phone, p.is_active, p.is_verified, userId]
      );
      updated += 1;
    } else {
      const ins = await db.query(
        `INSERT INTO users (full_name, email, phone, password_hash, role, is_verified, is_active)
         VALUES ($1, $2, $3, $4, 'provider', $5, $6)
         RETURNING id`,
        [p.full_name, p.email, p.phone, passwordHash, p.is_verified, p.is_active]
      );
      userId = ins.rows[0].id;
      inserted += 1;
    }

    await db.query(
      `INSERT INTO provider_profiles (
         user_id, business_name, specialty, bio, location, latitude, longitude,
         verification_status, is_accepting_bookings, average_rating, total_reviews
       )
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, TRUE, $9, $10)
       ON CONFLICT (user_id) DO UPDATE SET
         business_name = EXCLUDED.business_name,
         specialty = EXCLUDED.specialty,
         bio = EXCLUDED.bio,
         location = EXCLUDED.location,
         latitude = EXCLUDED.latitude,
         longitude = EXCLUDED.longitude,
         verification_status = EXCLUDED.verification_status,
         is_accepting_bookings = TRUE,
         average_rating = EXCLUDED.average_rating,
         total_reviews = EXCLUDED.total_reviews,
         updated_at = NOW()`,
      [
        userId,
        p.business_name,
        p.specialty,
        `${p.code} — Isolated map E2E test provider`,
        p.location,
        p.latitude,
        p.longitude,
        p.verification_status,
        p.rating,
        p.review_count,
      ]
    );

    for (const s of p.services) {
      const catId = categoryMap.get(s.category.toLowerCase());
      if (!catId) continue;
      const svcExists = await db.query(
        'SELECT id FROM services WHERE provider_id = $1 AND title = $2',
        [userId, s.title]
      );
      if (svcExists.rows.length === 0) {
        await db.query(
          `INSERT INTO services (provider_id, category_id, title, description, price, price_unit, is_active)
           VALUES ($1, $2, $3, $4, $5, 'ETB / visit', TRUE)`,
          [userId, catId, s.title, `${p.code} test service`, s.price]
        );
      }
    }
  }

  console.log(`Seed complete: ${inserted} inserted, ${updated} updated.`);
}

(async () => {
  if (process.argv.includes('--cleanup')) {
    await cleanup();
  } else {
    await seed();
  }
  process.exit(0);
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
