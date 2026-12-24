# ServiceLink Customer Module REST API Contract (Stage 4)

This document defines the Node.js + Express + PostgreSQL REST API contract consumed by the ServiceLink Android Customer module (`com.servicelink.app`).

All protected endpoints require `Authorization: Bearer <jwt_token>`. Customer ownership (`customer_id`) is derived on the server strictly from `req.user.id` in the verified JWT—never from client request bodies.

---

## PostgreSQL Schema Dependencies
- `categories`: `id`, `name`, `slug`, `icon_key`, `image_url`, `service_count`, `is_active`
- `provider_profiles`: `id`, `user_id` (FK -> `users.id`), `business_name`, `bio`, `specialty`, `location`, `avatar_url`, `public_contact`, `verification_status`, `average_rating`, `completed_jobs`, `total_reviews`
- `services`: `id`, `provider_id` (FK -> `users.id`), `category_id` (FK -> `categories.id`), `title`, `description`, `price`, `price_unit`, `image_url`, `gallery_urls` (jsonb), `availability_summary`, `rating`, `review_count`, `is_active`, `created_at`
- `provider_availability`: `id`, `provider_id`, `day_of_week`, `start_time`, `end_time`, `is_available`
- `bookings`: `id`, `customer_id` (FK -> `users.id`), `provider_id` (FK -> `users.id`), `service_id` (FK -> `services.id`), `booking_date`, `preferred_time`, `location`, `notes`, `price`, `status` (`Pending`, `Accepted`, `Rejected`, `In Progress`, `Completed`, `Cancelled`), `created_at`, `updated_at`
- `booking_status_history`: `id`, `booking_id` (FK -> `bookings.id`), `status`, `note`, `changed_by`, `created_at`
- `reviews`: `id`, `booking_id` (UNIQUE FK -> `bookings.id`), `service_id`, `provider_id`, `customer_id`, `rating` (1..5), `comment`, `created_at`
- `notifications`: `id`, `user_id` (FK -> `users.id`), `title`, `message`, `category_tag`, `reference_id`, `is_read`, `created_at`

---

## Endpoints

### 1. Categories
- **GET `/api/categories`**
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "categories": [
      {
        "id": "cat-1",
        "name": "Plumbing",
        "icon_key": "plumbing",
        "image_url": null,
        "service_count": 12
      }
    ]
  }
  ```

### 2. Services Discovery, Search & Details
- **GET `/api/services`**
  - **Query Params:** `search`, `category_id`, `category`, `min_price`, `max_price`, `sort` (`popular` | `price_asc` | `price_desc` | `rating`), `page` (default `1`), `limit` (default `20`), `popular` (`true` optional)
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "services": [
      {
        "id": "svc-1",
        "title": "Emergency Pipe & Leak Repair",
        "category_id": "cat-1",
        "category_name": "Plumbing",
        "description": "Fast diagnosis and repair for leaking pipes...",
        "price": 45.0,
        "price_unit": "/ visit",
        "rating": 4.9,
        "review_count": 128,
        "image_url": "https://...",
        "gallery_urls": ["https://..."],
        "provider_id": "prov-1",
        "provider_name": "Samuel K. Plumbing",
        "provider_avatar_url": "https://...",
        "provider_description": "Licensed master plumber with 7+ years of residential experience.",
        "provider_specialty": "Master Plumber",
        "provider_location": "Downtown & Central District",
        "provider_verified": true,
        "availability_summary": "Mon–Sat • 08:00 AM – 06:00 PM",
        "is_active": true
      }
    ],
    "pagination": {
      "page": 1,
      "limit": 20,
      "total": 42,
      "total_pages": 3
    }
  }
  ```

- **GET `/api/services/:id`**
  - **Response (`200 OK`):** Returns `{ "success": true, "service": { ... }, "reviews": [ ... ] }`.

- **GET `/api/services/:id/availability`**
  - **Query Params:** `date` (`YYYY-MM-DD`, optional)
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "date": "2026-12-20",
    "is_available": true,
    "availability_summary": "Mon–Sat • 08:00 AM – 06:00 PM",
    "slots": ["09:00 AM", "11:00 AM", "02:00 PM", "04:00 PM"]
  }
  ```

### 3. Providers
- **GET `/api/providers`** (supports `?recommended=true`)
  - **Response (`200 OK`):** `{ "success": true, "providers": [ ... ] }`
- **GET `/api/providers/:id`**
  - **Privacy Rule:** Returns only public provider details (`public_contact` if permitted, never raw private credentials or personal home address).
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "provider": {
      "id": "prov-1",
      "name": "Samuel K. Plumbing",
      "avatar_url": "https://...",
      "description": "Licensed master plumber serving residential and commercial properties.",
      "specialty": "Plumbing",
      "location": "Central District",
      "public_contact": "+1 555 019 4820",
      "rating": 4.9,
      "completed_jobs": 214,
      "review_count": 128,
      "is_verified": true
    },
    "services": [ ... ],
    "reviews": [ ... ]
  }
  ```

### 4. Bookings (JWT Required, Role: `customer`)
- **POST `/api/bookings`**
  - **Request JSON:**
  ```json
  {
    "service_id": "svc-1",
    "booking_date": "2026-12-20",
    "preferred_time": "10:00 AM",
    "location": "123 Main Street, Apt 4B",
    "notes": "Kitchen sink pipe leaking under cabinet."
  }
  ```
  - **Server Rules:** Reject past dates (`400`), validate service is active and provider is available, derive `customer_id` from JWT, compute price from database `services.price`.
  - **Response (`201 Created`):** `{ "success": true, "message": "Booking request submitted.", "booking": { ... } }`

- **GET `/api/bookings/my`**
  - **Query Params:** `status` (optional), `page` (default `1`), `limit` (default `20`)
  - **Response (`200 OK`):** `{ "success": true, "bookings": [ ... ], "pagination": { ... } }`

- **GET `/api/bookings/:id`**
  - **Server Rules:** Verify `booking.customer_id === req.user.id` (or provider/admin access as appropriate).
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "booking": {
      "id": "bk-101",
      "service_id": "svc-1",
      "service_title": "Emergency Pipe & Leak Repair",
      "category_name": "Plumbing",
      "customer_id": "usr-1",
      "customer_name": "Alex Morgan",
      "provider_id": "prov-1",
      "provider_name": "Samuel K. Plumbing",
      "booking_date": "2026-12-20",
      "preferred_time": "10:00 AM",
      "location": "123 Main Street, Apt 4B",
      "notes": "Kitchen sink pipe leaking under cabinet.",
      "price": 45.0,
      "status": "Pending",
      "can_cancel": true,
      "can_review": false,
      "has_review": false,
      "status_history": [
        { "status": "Pending", "note": "Booking created by customer", "created_at": "2026-12-15T10:15:00Z" }
      ]
    }
  }
  ```

- **PATCH `/api/bookings/:id/cancel`**
  - **Request JSON:** `{ "reason": "Schedule changed" }` (optional)
  - **Server Rules:** Only allow if `booking.customer_id === req.user.id` and `status IN ('Pending', 'Accepted')`; otherwise return `409 Conflict` or `403 Forbidden`.
  - **Response (`200 OK`):** `{ "success": true, "message": "Booking cancelled.", "booking": { ... } }`

### 5. Ratings & Reviews (JWT Required)
- **GET `/api/reviews`**
  - **Query Params:** `service_id` or `provider_id`, `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "reviews": [ ... ], "average_rating": 4.9, "total_reviews": 128 }`

- **POST `/api/reviews`**
  - **Request JSON:**
  ```json
  {
    "booking_id": "bk-101",
    "rating": 5,
    "comment": "Arrived on time and fixed the leak cleanly."
  }
  ```
  - **Server Rules:** Verify booking belongs to `req.user.id`, `status === 'Completed'`, `rating` is integer `1..5`, and no review already exists for `booking_id` (`409 Conflict` on duplicate).
  - **Response (`201 Created`):** `{ "success": true, "message": "Thank you for your review.", "review": { ... } }`

### 6. Notifications (JWT Required)
- **GET `/api/notifications`**
  - **Response (`200 OK`):** `{ "success": true, "notifications": [ ... ], "unread_count": 2 }`
- **PATCH `/api/notifications/:id/read`**
  - **Response (`200 OK`):** `{ "success": true, "notification": { ... } }`
- **PATCH `/api/notifications/read-all`**
  - **Response (`200 OK`):** `{ "success": true, "message": "All notifications marked as read." }`
