# ServiceLink Service Provider Module REST API Contract (Stage 5)

This document defines the Node.js + Express + PostgreSQL REST API contract consumed by the ServiceLink Android Service Provider module (`com.servicelink.app`).

All provider endpoints require `Authorization: Bearer <jwt_token>` and server-side role verification (`req.user.role === 'provider'`). Provider ownership (`provider_id`) is derived strictly from `req.user.id` in the verified JWT—never trusted from client request bodies.

---

## PostgreSQL Schema Alignment
- `users`: `id`, `full_name`, `email`, `phone`, `role`, `is_verified`, `is_active`
- `provider_profiles`: `id`, `user_id` (UNIQUE FK -> `users.id`), `business_name`, `bio`, `specialty`, `location`, `avatar_url`, `public_contact`, `years_of_experience`, `verification_status` (`'pending' | 'verified' | 'rejected'`), `is_accepting_bookings`, `average_rating`, `completed_jobs`, `total_reviews`
- `services`: `id`, `provider_id` (FK -> `users.id`), `category_id` (FK -> `categories.id`), `title`, `description`, `price`, `price_unit`, `image_url`, `availability_summary`, `rating`, `review_count`, `is_active`, `created_at`, `updated_at`
- `provider_availability`: `id`, `provider_id` (FK -> `users.id`), `day_of_week` (`0..6` or `1..7`), `day_label`, `is_available`, `start_time` (`HH:mm`), `end_time` (`HH:mm`)
- `provider_unavailable_dates`: `id`, `provider_id` (FK -> `users.id`), `unavailable_date` (`DATE`)
- `bookings`: `id`, `customer_id`, `provider_id`, `service_id`, `booking_date`, `preferred_time`, `location`, `notes`, `rejection_reason`, `price`, `status` (`Pending`, `Accepted`, `Rejected`, `In Progress`, `Completed`, `Cancelled`), `created_at`, `updated_at`
- `booking_status_history`: `id`, `booking_id`, `status`, `note`, `changed_by`, `created_at`
- `reviews`: `id`, `booking_id`, `service_id`, `provider_id`, `customer_id`, `rating` (`1..5`), `comment`, `created_at`
- `notifications`: `id`, `user_id`, `title`, `message`, `category_tag`, `reference_id`, `is_read`, `created_at`

---

## Endpoints

### 1. Provider Dashboard
- **GET `/api/provider/dashboard`**
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "provider": {
      "id": "prov-1",
      "user_id": "usr-p1",
      "full_name": "Samuel K.",
      "business_name": "Samuel K. Plumbing",
      "avatar_url": "https://res.cloudinary.com/.../avatar.jpg",
      "email": "samuel@example.com",
      "phone": "+15550194820",
      "description": "Licensed master plumber serving residential properties.",
      "location": "Central District",
      "specialty": "Plumbing",
      "years_of_experience": 7,
      "verification_status": "verified",
      "is_verified": true,
      "average_rating": 4.9,
      "completed_jobs": 214,
      "total_reviews": 128,
      "is_accepting_bookings": true
    },
    "stats": {
      "total_services": 4,
      "pending_bookings": 2,
      "accepted_bookings": 3,
      "completed_bookings": 214,
      "total_reviews": 128,
      "average_rating": 4.9
    },
    "recent_bookings": [ ],
    "unread_notifications": 2
  }
  ```

### 2. Provider Profile Management
- **GET `/api/provider/profile`**
  - **Privacy Rule:** Returns the authenticated provider's private `email` and `phone` only to the owner; public `GET /api/providers/:id` continues to exclude private credentials.
  - **Response (`200 OK`):** `{ "success": true, "provider": { ... } }`
- **PUT `/api/provider/profile`**
  - **Request JSON:**
  ```json
  {
    "full_name": "Samuel K.",
    "business_name": "Samuel K. Plumbing",
    "phone": "+15550194820",
    "email": "samuel@example.com",
    "description": "Licensed residential plumbing specialist.",
    "location": "Central District",
    "specialty": "Plumbing",
    "years_of_experience": 7,
    "avatar_url": "https://res.cloudinary.com/.../avatar.jpg"
  }
  ```
  - **Response (`200 OK`):** `{ "success": true, "message": "Profile updated successfully.", "provider": { ... }, "user": { ... } }`

### 3. Image Upload (Backend-Mediated Cloudinary Upload)
- **POST `/api/uploads/image`**
  - **Content-Type:** `multipart/form-data`
  - **Form Parts:** `image` (JPEG/PNG/WEBP file, max 5 MB), `folder` (`"services"` | `"avatars"`, optional)
  - **Security:** Cloudinary API secret stays strictly in Node.js server environment variables (`CLOUDINARY_API_SECRET`), never in the Android APK.
  - **Response (`200 OK` or `201 Created`):**
  ```json
  {
    "success": true,
    "message": "Image uploaded successfully.",
    "image_url": "https://res.cloudinary.com/demo/image/upload/v1700000000/servicelink/services/pipe.jpg",
    "public_id": "servicelink/services/pipe"
  }
  ```

### 4. Provider Service Management (CRUD)
- **GET `/api/provider/services`**
  - **Query Params:** `page` (optional), `limit` (optional)
  - **Response (`200 OK`):** `{ "success": true, "services": [ ... ], "pagination": { ... } }`
- **POST `/api/provider/services`**
  - **Request JSON:**
  ```json
  {
    "title": "Emergency Pipe & Leak Repair",
    "category_id": "cat-1",
    "description": "Fast diagnosis and repair for leaking pipes and faucets.",
    "price": 45.0,
    "price_unit": "/ visit",
    "image_url": "https://res.cloudinary.com/.../pipe.jpg",
    "availability_summary": "Mon–Sat • 08:00 AM – 06:00 PM",
    "is_active": true
  }
  ```
  - **Response (`201 Created`):** `{ "success": true, "message": "Service created successfully.", "service": { ... } }`
- **PUT `/api/provider/services/:id`**
  - **Server Rules:** Verify `service.provider_id === req.user.id` (`403` if not owner), validate positive price and valid `category_id`.
  - **Response (`200 OK`):** `{ "success": true, "message": "Service updated successfully.", "service": { ... } }`
- **DELETE `/api/provider/services/:id`**
  - **Server Rules:** Verify `service.provider_id === req.user.id`. Reject (`409`) if active non-terminal bookings prevent deletion, or archive/delete safely.
  - **Response (`200 OK`):** `{ "success": true, "message": "Service deleted successfully." }`

### 5. Provider Availability Management
- **GET `/api/provider/availability`**
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "availability": {
      "is_accepting_bookings": true,
      "availability_summary": "Mon–Fri • 08:00 AM – 06:00 PM",
      "weekly_schedule": [
        { "day_of_week": 1, "day_label": "Monday", "is_available": true, "start_time": "08:00", "end_time": "18:00" },
        { "day_of_week": 2, "day_label": "Tuesday", "is_available": true, "start_time": "08:00", "end_time": "18:00" },
        { "day_of_week": 3, "day_label": "Wednesday", "is_available": true, "start_time": "08:00", "end_time": "18:00" },
        { "day_of_week": 4, "day_label": "Thursday", "is_available": true, "start_time": "08:00", "end_time": "18:00" },
        { "day_of_week": 5, "day_label": "Friday", "is_available": true, "start_time": "08:00", "end_time": "18:00" },
        { "day_of_week": 6, "day_label": "Saturday", "is_available": false, "start_time": "09:00", "end_time": "14:00" },
        { "day_of_week": 7, "day_label": "Sunday", "is_available": false, "start_time": "09:00", "end_time": "14:00" }
      ],
      "unavailable_dates": ["2026-12-25"]
    }
  }
  ```
- **PUT `/api/provider/availability`**
  - **Server Rules:** Validate `start_time < end_time` for every day where `is_available === true`, and valid ISO dates in `unavailable_dates`. Never assume availability when no schedule rows exist.
  - **Response (`200 OK`):** `{ "success": true, "message": "Availability updated.", "availability": { ... } }`

### 6. Provider Booking Requests & Lifecycle
- **GET `/api/provider/bookings`**
  - **Query Params:** `status` (optional), `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "bookings": [ ... ], "pagination": { ... } }`
- **GET `/api/provider/bookings/:id`**
  - **Server Rules:** Verify `booking.provider_id === req.user.id`.
  - **Response (`200 OK`):** `{ "success": true, "booking": { ... } }`
- **PATCH `/api/provider/bookings/:id/accept`**
  - **Server Rules:** Allowed only when `status === 'Pending'` and `booking.provider_id === req.user.id`. Records `booking_status_history` and notifies customer.
  - **Response (`200 OK`):** `{ "success": true, "message": "Booking accepted.", "booking": { ... } }`
- **PATCH `/api/provider/bookings/:id/reject`**
  - **Request JSON:** `{ "reason": "Schedule conflict at requested time." }`
  - **Server Rules:** Allowed only when `status === 'Pending'` and `booking.provider_id === req.user.id`. Records `booking_status_history` and notifies customer.
  - **Response (`200 OK`):** `{ "success": true, "message": "Booking rejected.", "booking": { ... } }`
- **PATCH `/api/provider/bookings/:id/status`**
  - **Request JSON:** `{ "status": "In Progress", "note": "Provider en route" }` or `{ "status": "Completed", "note": "Service finished" }`
  - **Server Rules:** Enforce valid transitions (`Accepted -> In Progress -> Completed`), record `booking_status_history`, and create customer notification on updates/completion.
  - **Response (`200 OK`):** `{ "success": true, "message": "Booking status updated.", "booking": { ... } }`

### 7. Provider Reviews
- **GET `/api/provider/reviews`**
  - **Query Params:** `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "reviews": [ ... ], "average_rating": 4.9, "total_reviews": 128 }`
  - Each review includes `service_title`, `customer_name`, `rating`, `comment`, `created_at`. Read-only for providers.
