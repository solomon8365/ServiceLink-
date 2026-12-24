/**
 * Lightweight in-memory sliding-window rate limiter for authentication endpoints.
 * Skipped in NODE_ENV=test so automated test suites are not throttled.
 */
function createRateLimiter({ windowMs = 15 * 60 * 1000, max = 30, message = 'Too many requests. Please try again later.' } = {}) {
  const hits = new Map();

  return function rateLimiter(req, res, next) {
    if (process.env.NODE_ENV === 'test') {
      return next();
    }

    const key = String(req.ip || req.headers['x-forwarded-for'] || 'unknown').split(',')[0].trim();
    const now = Date.now();
    const windowStart = now - windowMs;

    const existing = hits.get(key) || [];
    const recent = existing.filter((ts) => ts > windowStart);

    if (recent.length >= max) {
      hits.set(key, recent);
      return res.status(429).json({
        success: false,
        message,
      });
    }

    recent.push(now);
    hits.set(key, recent);

    if (hits.size > 5000) {
      for (const [k, timestamps] of hits.entries()) {
        const active = timestamps.filter((ts) => ts > windowStart);
        if (active.length === 0) {
          hits.delete(k);
        } else {
          hits.set(k, active);
        }
      }
    }

    return next();
  };
}

module.exports = { createRateLimiter };
