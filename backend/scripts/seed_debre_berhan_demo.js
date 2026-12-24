const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });
const bcrypt = require('bcryptjs');
const db = require('../src/config/db');

const DEMO_PASSWORD = process.env.DEMO_SEED_PASSWORD || 'DemoPass123!';
const DEMO_MARKER = 'DEMO_ACCOUNT_DEBRE_BERHAN';

const DEMO_CUSTOMERS = [
  { full_name: 'Kidist Tadesse', email: 'kidist.customer@demo.servicelink.local', phone: '+251900001001' },
  { full_name: 'Yosef Bekele', email: 'yosef.customer@demo.servicelink.local', phone: '+251900001002' },
  { full_name: 'Meron Alemu', email: 'meron.customer@demo.servicelink.local', phone: '+251900001003' },
  { full_name: 'Nahom Girma', email: 'nahom.customer@demo.servicelink.local', phone: '+251900001004' },
];

const DEMO_PROVIDERS = [
  {
    full_name: 'Abebe Tesfaye',
    business_name: 'Abebe Electrical Services',
    email: 'abebe.electrical@demo.servicelink.local',
    phone: '+251900002001',
    specialty: 'Residential Electrical & Wiring',
    bio: 'Demo provider specializing in home wiring, breaker panels, and lighting installation.',
    location: 'Debre Berhan, Amhara, Ethiopia - Tebase Area (Demo Location)',
    latitude: 9.6795,
    longitude: 39.5326,
    years_of_experience: 7,
    days: [1, 2, 3, 4, 5, 6],
    start_time: '08:00',
    end_time: '18:00',
    services: [
      { category: 'Electrical', title: 'Home Wiring & Socket Installation', description: 'Safe residential wiring inspection, outlet replacement, and breaker setup.', price: 1200, price_unit: '/ visit', availability_summary: 'Mon-Sat 08:00-18:00' },
      { category: 'Electrical', title: 'Circuit Breaker & Panel Repair', description: 'Troubleshooting tripped breakers and upgrading distribution boards.', price: 1600, price_unit: '/ visit', availability_summary: 'Mon-Sat 08:00-18:00' },
    ],
  },
  {
    full_name: 'Dawit Mekonnen',
    business_name: 'Dawit Plumbing Services',
    email: 'dawit.plumbing@demo.servicelink.local',
    phone: '+251900002002',
    specialty: 'Pipe Repair & Water Fixtures',
    bio: 'Demo provider offering leak detection, sink installation, and pipe repairs.',
    location: 'Debre Berhan, Amhara, Ethiopia - Kebele 04 (Demo Location)',
    latitude: 9.6832,
    longitude: 39.5284,
    years_of_experience: 6,
    days: [1, 2, 3, 4, 5, 6],
    start_time: '08:30',
    end_time: '17:30',
    services: [
      { category: 'Plumbing', title: 'Pipe Leak Repair & Replacement', description: 'Fast repair for kitchen, bathroom, and main water supply leaks.', price: 950, price_unit: '/ visit', availability_summary: 'Mon-Sat 08:30-17:30' },
      { category: 'Plumbing', title: 'Bathroom & Sink Fixture Setup', description: 'Faucet, sink, and drainage fitting for homes and apartments.', price: 1350, price_unit: '/ job', availability_summary: 'Mon-Sat 08:30-17:30' },
    ],
  },
  {
    full_name: 'Solomon Desta',
    business_name: 'Solomon Carpentry',
    email: 'solomon.carpentry@demo.servicelink.local',
    phone: '+251900002003',
    specialty: 'Custom Woodwork & Door Repair',
    bio: 'Demo provider handling door alignment, cabinet repairs, and shelving.',
    location: 'Debre Berhan, Amhara, Ethiopia - Atse Zerayacob Area (Demo Location)',
    latitude: 9.6748,
    longitude: 39.5389,
    years_of_experience: 9,
    days: [1, 2, 3, 4, 5],
    start_time: '09:00',
    end_time: '17:00',
    services: [
      { category: 'Carpentry', title: 'Door, Lock & Hinge Repair', description: 'Repairing wooden doors, frames, hinges, and interior locks.', price: 1100, price_unit: '/ visit', availability_summary: 'Mon-Fri 09:00-17:00' },
      { category: 'Carpentry', title: 'Custom Kitchen & Closet Shelving', description: 'Building and fitting wooden shelves and cabinet repairs.', price: 2400, price_unit: '/ project', availability_summary: 'Mon-Fri 09:00-17:00' },
    ],
  },
  {
    full_name: 'Mekdes Haile',
    business_name: 'Mekdes Computer Repair',
    email: 'mekdes.computer@demo.servicelink.local',
    phone: '+251900002004',
    specialty: 'Laptop & Desktop Diagnostics',
    bio: 'Demo provider for hardware upgrades, OS recovery, and laptop maintenance.',
    location: 'Debre Berhan, Amhara, Ethiopia - University Road (Demo Location)',
    latitude: 9.6695,
    longitude: 39.5218,
    years_of_experience: 5,
    days: [1, 2, 3, 4, 5, 6],
    start_time: '09:00',
    end_time: '18:00',
    services: [
      { category: 'Computer Repair', title: 'Laptop Diagnostics & OS Recovery', description: 'System cleanup, driver repair, and operating system recovery.', price: 850, price_unit: '/ service', availability_summary: 'Mon-Sat 09:00-18:00' },
      { category: 'Computer Repair', title: 'SSD & RAM Hardware Upgrade', description: 'Performance upgrades and thermal cleaning for laptops and desktops.', price: 1400, price_unit: '/ service', availability_summary: 'Mon-Sat 09:00-18:00' },
    ],
  },
  {
    full_name: 'Hana Girma',
    business_name: 'Hana Cleaning Services',
    email: 'hana.cleaning@demo.servicelink.local',
    phone: '+251900002005',
    specialty: 'Home & Office Deep Cleaning',
    bio: 'Demo provider for thorough residential and small-office cleaning.',
    location: 'Debre Berhan, Amhara, Ethiopia - Kebele 07 (Demo Location)',
    latitude: 9.6871,
    longitude: 39.5364,
    years_of_experience: 4,
    days: [1, 2, 3, 4, 5, 6, 7],
    start_time: '08:00',
    end_time: '17:00',
    services: [
      { category: 'Cleaning', title: 'Full Home Deep Cleaning', description: 'Room-by-room dusting, floor scrubbing, kitchen, and bathroom sanitizing.', price: 1300, price_unit: '/ visit', availability_summary: 'Daily 08:00-17:00' },
      { category: 'Cleaning', title: 'Move-In / Move-Out Cleaning', description: 'Detailed apartment preparation before moving in or after moving out.', price: 1900, price_unit: '/ visit', availability_summary: 'Daily 08:00-17:00' },
    ],
  },
  {
    full_name: 'Bereket Alemu',
    business_name: 'Bereket Painting Services',
    email: 'bereket.painting@demo.servicelink.local',
    phone: '+251900002006',
    specialty: 'Interior & Exterior Wall Painting',
    bio: 'Demo provider offering clean interior wall prep and repainting.',
    location: 'Debre Berhan, Amhara, Ethiopia - Chacha Road (Demo Location)',
    latitude: 9.6624,
    longitude: 39.5152,
    years_of_experience: 8,
    days: [1, 2, 3, 4, 5, 6],
    start_time: '08:00',
    end_time: '17:00',
    services: [
      { category: 'Painting', title: 'Interior Room Repainting', description: 'Surface preparation, crack filling, and two-coat interior painting.', price: 2200, price_unit: '/ room', availability_summary: 'Mon-Sat 08:00-17:00' },
    ],
  },
  {
    full_name: 'Bethlehem Tadesse',
    business_name: 'Bethlehem Electrical Services',
    email: 'bethlehem.electrical@demo.servicelink.local',
    phone: '+251900002007',
    specialty: 'Lighting & Appliance Wiring',
    bio: 'Demo provider specializing in LED lighting, water heater wiring, and surge protection.',
    location: 'Debre Berhan, Amhara, Ethiopia - Kebele 02 (Demo Location)',
    latitude: 9.6918,
    longitude: 39.5415,
    years_of_experience: 5,
    days: [1, 2, 3, 4, 5, 6],
    start_time: '08:30',
    end_time: '18:00',
    services: [
      { category: 'Electrical', title: 'LED Lighting & Switch Upgrade', description: 'Installing modern LED fixtures, dimmers, and wall switches.', price: 900, price_unit: '/ visit', availability_summary: 'Mon-Sat 08:30-18:00' },
    ],
  },
  {
    full_name: 'Daniel Bekele',
    business_name: 'Daniel Home Maintenance',
    email: 'daniel.maintenance@demo.servicelink.local',
    phone: '+251900002008',
    specialty: 'General Plumbing & Carpentry',
    bio: 'Demo provider for everyday household plumbing and woodwork fixes.',
    location: 'Debre Berhan, Amhara, Ethiopia - Menaheria Area (Demo Location)',
    latitude: 9.6762,
    longitude: 39.5471,
    years_of_experience: 6,
    days: [2, 3, 4, 5, 6, 7],
    start_time: '09:00',
    end_time: '17:30',
    services: [
      { category: 'Plumbing', title: 'Drain Unclogging & Valve Check', description: 'Clearing blocked sinks, floor drains, and replacing worn valves.', price: 800, price_unit: '/ visit', availability_summary: 'Tue-Sun 09:00-17:30' },
      { category: 'Carpentry', title: 'Furniture & Window Frame Fix', description: 'Tightening joints, repairing window latches, and wooden trims.', price: 1050, price_unit: '/ visit', availability_summary: 'Tue-Sun 09:00-17:30' },
    ],
  },
];

const DAY_LABELS = {
  1: 'Monday',
  2: 'Tuesday',
  3: 'Wednesday',
  4: 'Thursday',
  5: 'Friday',
  6: 'Saturday',
  7: 'Sunday',
};

const DEMO_BOOKINGS = [
  {
    booking_code: 'DEMO-DB-001',
    customer_email: 'kidist.customer@demo.servicelink.local',
    provider_email: 'abebe.electrical@demo.servicelink.local',
    service_title: 'Home Wiring & Socket Installation',
    booking_date: '2026-12-10',
    preferred_time: '10:00 AM',
    location: 'Tebase Area, Debre Berhan',
    notes: 'Demo completed booking for living room sockets.',
    rating: 5,
    comment: 'Clean wiring work and arrived on time.',
  },
  {
    booking_code: 'DEMO-DB-002',
    customer_email: 'yosef.customer@demo.servicelink.local',
    provider_email: 'dawit.plumbing@demo.servicelink.local',
    service_title: 'Pipe Leak Repair & Replacement',
    booking_date: '2026-12-11',
    preferred_time: '11:30 AM',
    location: 'Kebele 04, Debre Berhan',
    notes: 'Demo completed booking for kitchen pipe leak.',
    rating: 5,
    comment: 'Fixed the leak quickly and tested pressure.',
  },
  {
    booking_code: 'DEMO-DB-003',
    customer_email: 'meron.customer@demo.servicelink.local',
    provider_email: 'mekdes.computer@demo.servicelink.local',
    service_title: 'Laptop Diagnostics & OS Recovery',
    booking_date: '2026-12-12',
    preferred_time: '02:00 PM',
    location: 'University Road, Debre Berhan',
    notes: 'Demo completed booking for laptop recovery.',
    rating: 4,
    comment: 'Helpful diagnostics and clear explanation.',
  },
  {
    booking_code: 'DEMO-DB-004',
    customer_email: 'nahom.customer@demo.servicelink.local',
    provider_email: 'hana.cleaning@demo.servicelink.local',
    service_title: 'Full Home Deep Cleaning',
    booking_date: '2026-12-13',
    preferred_time: '09:00 AM',
    location: 'Kebele 07, Debre Berhan',
    notes: 'Demo completed booking for apartment cleaning.',
    rating: 5,
    comment: 'Very thorough cleaning across all rooms.',
  },
];

async function runSeed() {
  const stats = {
    customers: { inserted: 0, skipped: 0, updated: 0 },
    providers: { inserted: 0, skipped: 0, updated: 0 },
    services: { inserted: 0, skipped: 0, updated: 0 },
    availability: { inserted: 0, skipped: 0, updated: 0 },
    bookings: { inserted: 0, skipped: 0, updated: 0 },
    reviews: { inserted: 0, skipped: 0, updated: 0 },
  };

  const passwordHash = await bcrypt.hash(DEMO_PASSWORD, 10);

  const catRes = await db.query('SELECT id, name FROM categories WHERE is_active = TRUE');
  const categoryMap = new Map();
  for (const row of catRes.rows) {
    categoryMap.set(String(row.name).trim().toLowerCase(), row.id);
  }

  const userByEmail = new Map();

  // 1. Seed Demo Customers
  for (const c of DEMO_CUSTOMERS) {
    const existing = await db.query('SELECT id FROM users WHERE LOWER(email) = LOWER($1)', [c.email]);
    if (existing.rows.length > 0) {
      userByEmail.set(c.email, existing.rows[0].id);
      stats.customers.skipped += 1;
      continue;
    }
    const inserted = await db.query(
      `INSERT INTO users (full_name, email, phone, password_hash, role, is_verified, is_active)
       VALUES ($1, $2, $3, $4, 'customer', TRUE, TRUE)
       RETURNING id`,
      [c.full_name, c.email, c.phone, passwordHash]
    );
    userByEmail.set(c.email, inserted.rows[0].id);
    stats.customers.inserted += 1;
  }

  // 2. Seed Demo Providers + Profiles + Services + Availability
  const serviceByKey = new Map();

  for (const p of DEMO_PROVIDERS) {
    let providerId;
    const existingUser = await db.query('SELECT id FROM users WHERE LOWER(email) = LOWER($1)', [p.email]);
    if (existingUser.rows.length > 0) {
      providerId = existingUser.rows[0].id;
      stats.providers.skipped += 1;
    } else {
      const insertedUser = await db.query(
        `INSERT INTO users (full_name, email, phone, password_hash, role, is_verified, is_active)
         VALUES ($1, $2, $3, $4, 'provider', TRUE, TRUE)
         RETURNING id`,
        [p.full_name, p.email, p.phone, passwordHash]
      );
      providerId = insertedUser.rows[0].id;

      await db.query(
        `INSERT INTO provider_profiles (
           user_id, business_name, bio, specialty, location, latitude, longitude,
           public_contact, years_of_experience, verification_status, verification_notes,
           verified_at, is_accepting_bookings
         )
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 'verified', $10, NOW(), TRUE)
         ON CONFLICT (user_id) DO NOTHING`,
        [
          providerId,
          p.business_name,
          p.bio,
          p.specialty,
          p.location,
          p.latitude,
          p.longitude,
          p.phone,
          p.years_of_experience,
          DEMO_MARKER,
        ]
      );
      stats.providers.inserted += 1;
    }
    userByEmail.set(p.email, providerId);

    // Availability (1..7)
    const openDays = new Set(p.days);
    for (let day = 1; day <= 7; day += 1) {
      const availRes = await db.query(
        `INSERT INTO provider_availability (provider_id, day_of_week, day_label, is_available, start_time, end_time)
         VALUES ($1, $2, $3, $4, $5, $6)
         ON CONFLICT (provider_id, day_of_week) DO NOTHING
         RETURNING id`,
        [providerId, day, DAY_LABELS[day], openDays.has(day), p.start_time, p.end_time]
      );
      if (availRes.rows.length > 0) stats.availability.inserted += 1;
      else stats.availability.skipped += 1;
    }

    // Services
    for (const s of p.services) {
      const categoryId = categoryMap.get(s.category.toLowerCase());
      if (!categoryId) {
        throw new Error(`Missing active category: ${s.category}`);
      }
      const existingSvc = await db.query(
        'SELECT id, price FROM services WHERE provider_id = $1 AND title = $2',
        [providerId, s.title]
      );
      if (existingSvc.rows.length > 0) {
        serviceByKey.set(`${p.email}:${s.title}`, {
          id: existingSvc.rows[0].id,
          price: Number(existingSvc.rows[0].price),
        });
        stats.services.skipped += 1;
      } else {
        const insSvc = await db.query(
          `INSERT INTO services (provider_id, category_id, title, description, price, price_unit, availability_summary, is_active)
           VALUES ($1, $2, $3, $4, $5, $6, $7, TRUE)
           RETURNING id, price`,
          [providerId, categoryId, s.title, s.description, s.price, s.price_unit, s.availability_summary]
        );
        serviceByKey.set(`${p.email}:${s.title}`, {
          id: insSvc.rows[0].id,
          price: Number(insSvc.rows[0].price),
        });
        stats.services.inserted += 1;
      }
    }
  }

  // 3. Seed Demo Completed Bookings + Reviews
  const touchedServiceIds = new Set();
  const touchedProviderIds = new Set();

  for (const b of DEMO_BOOKINGS) {
    const customerId = userByEmail.get(b.customer_email);
    const providerId = userByEmail.get(b.provider_email);
    const svc = serviceByKey.get(`${b.provider_email}:${b.service_title}`);
    if (!customerId || !providerId || !svc) continue;

    let bookingId;
    const existingBooking = await db.query('SELECT id FROM bookings WHERE booking_code = $1', [b.booking_code]);
    if (existingBooking.rows.length > 0) {
      bookingId = existingBooking.rows[0].id;
      stats.bookings.skipped += 1;
    } else {
      const insBooking = await db.query(
        `INSERT INTO bookings (booking_code, customer_id, provider_id, service_id, booking_date, preferred_time, location, notes, price, status)
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 'Completed')
         RETURNING id`,
        [b.booking_code, customerId, providerId, svc.id, b.booking_date, b.preferred_time, b.location, b.notes, svc.price]
      );
      bookingId = insBooking.rows[0].id;
      stats.bookings.inserted += 1;
    }

    const existingReview = await db.query('SELECT id FROM reviews WHERE booking_id = $1', [bookingId]);
    if (existingReview.rows.length > 0) {
      stats.reviews.skipped += 1;
    } else {
      await db.query(
        `INSERT INTO reviews (booking_id, service_id, provider_id, customer_id, rating, comment)
         VALUES ($1, $2, $3, $4, $5, $6)`,
        [bookingId, svc.id, providerId, customerId, b.rating, b.comment]
      );
      stats.reviews.inserted += 1;
      touchedServiceIds.add(svc.id);
      touchedProviderIds.add(providerId);
    }
  }

  // Recompute aggregates only for demo services/providers that received new reviews
  for (const serviceId of touchedServiceIds) {
    await db.query(
      `UPDATE services
       SET rating = COALESCE((SELECT ROUND(AVG(rating)::numeric, 2) FROM reviews WHERE service_id = $1), 0),
           review_count = COALESCE((SELECT COUNT(*)::int FROM reviews WHERE service_id = $1), 0),
           updated_at = NOW()
       WHERE id = $1`,
      [serviceId]
    );
    stats.services.updated += 1;
  }

  for (const providerId of touchedProviderIds) {
    await db.query(
      `UPDATE provider_profiles
       SET average_rating = COALESCE((SELECT ROUND(AVG(rating)::numeric, 2) FROM reviews WHERE provider_id = $1), 0),
           total_reviews = COALESCE((SELECT COUNT(*)::int FROM reviews WHERE provider_id = $1), 0),
           completed_jobs = COALESCE((SELECT COUNT(*)::int FROM bookings WHERE provider_id = $1 AND status = 'Completed'), 0),
           updated_at = NOW()
       WHERE user_id = $1`,
      [providerId]
    );
    stats.providers.updated += 1;
  }

  console.log('Seed summary:', JSON.stringify(stats, null, 2));
}

runSeed()
  .then(async () => {
    await db.closePool();
    process.exit(0);
  })
  .catch(async (err) => {
    console.error('Demo seed failed:', err.message);
    try {
      await db.closePool();
    } catch (_) {}
    process.exit(1);
  });
