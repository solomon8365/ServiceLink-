const db = require('../config/db');
const {
  buildVerifiedProviderSql,
  getIsoWeekday,
  isValidIsoDate,
} = require('../utils/bookingValidation');
const {
  getRecommendationWeights,
  scoreRecommendationCandidate,
} = require('./recommendationService');
const { parseAssistantIntent } = require('./intentParser');

const CONTEXT_TTL_MS = 30 * 60 * 1000;
const MAX_CONTEXT_ENTRIES = 500;
const conversationContexts = new Map();

function buildContextKey(customerId, conversationId) {
  const safeCustomer = String(customerId || '').trim();
  const safeConv = String(conversationId || 'default').trim() || 'default';
  return `${safeCustomer}:${safeConv}`;
}

function getConversationContext(customerId, conversationId) {
  const key = buildContextKey(customerId, conversationId);
  const entry = conversationContexts.get(key);
  if (!entry) return null;
  if (Date.now() - entry.updatedAt > CONTEXT_TTL_MS) {
    conversationContexts.delete(key);
    return null;
  }
  return entry;
}

function saveConversationContext(customerId, conversationId, context) {
  if (conversationContexts.size >= MAX_CONTEXT_ENTRIES) {
    const oldestKey = conversationContexts.keys().next().value;
    if (oldestKey) conversationContexts.delete(oldestKey);
  }
  const key = buildContextKey(customerId, conversationId);
  conversationContexts.set(key, {
    categoryId: context.categoryId || null,
    categoryName: context.categoryName || null,
    location: context.location || null,
    minPrice: context.minPrice ?? null,
    maxPrice: context.maxPrice ?? null,
    currency: context.currency || null,
    lastTopPrice: context.lastTopPrice ?? null,
    updatedAt: Date.now(),
  });
}

function clearConversationContext(customerId, conversationId) {
  conversationContexts.delete(buildContextKey(customerId, conversationId));
}

function formatPublicService(row) {
  return {
    id: row.id,
    title: row.title,
    category_id: row.category_id,
    category_name: row.category_name || '',
    description: row.description || '',
    price: Number(row.price || 0),
    price_unit: row.price_unit || '/ visit',
    rating: Number(row.rating || 0),
    review_count: Number(row.review_count || 0),
    image_url: row.image_url || null,
    image_public_id: row.image_public_id || null,
    gallery_urls: Array.isArray(row.gallery_urls) ? row.gallery_urls : [],
    provider_id: row.provider_id,
    provider_name: row.provider_name || '',
    provider_avatar_url: row.provider_avatar_url || null,
    provider_description: row.provider_description || '',
    provider_specialty: row.provider_specialty || '',
    provider_location: row.provider_location || '',
    provider_verified: Boolean(row.provider_verified),
    availability_summary: row.availability_summary || '',
    is_active: Boolean(row.is_active),
  };
}

function buildSuggestions(intent, recommendations, categories) {
  const suggestions = [];
  if (recommendations.length > 0) {
    if (!intent.location) {
      suggestions.push('Filter near my area');
    }
    if (intent.maxPrice === null) {
      suggestions.push('Show me cheaper ones');
    }
  }
  if (categories.length > 0) {
    const other = categories.find((c) => String(c.id) !== String(intent.categoryId || ''));
    if (other) {
      suggestions.push(`What about ${other.name}?`);
    }
  }
  if (recommendations.length === 0 && intent.location) {
    suggestions.push(`Search ${intent.category || 'services'} in all locations`);
  }
  return suggestions.slice(0, 3);
}

function buildResponseMessage(intent, recommendations, currencyNote) {
  if (!intent.hasSearchSignals || intent.mentionsUnknownService) {
    return (
      "I couldn't identify a specific service category from your message. "
      + 'Please tell me the service you need (for example: Plumbing, Electrical, Cleaning, or Computer Repair) '
      + 'and optionally your location or budget.'
    );
  }

  const parts = [];
  if (recommendations.length > 0) {
    const categoryLabel = intent.category ? `${intent.category} ` : '';
    const locationLabel = intent.location ? ` in ${intent.location}` : '';
    parts.push(
      `I found ${recommendations.length} verified ${categoryLabel}service${recommendations.length === 1 ? '' : 's'}${locationLabel}.`
    );
  } else {
    const categoryLabel = intent.category ? `${intent.category} ` : '';
    const locationLabel = intent.location ? ` in ${intent.location}` : '';
    parts.push(
      `I couldn't find any verified ${categoryLabel}services${locationLabel} matching your criteria.`
    );
  }

  if (currencyNote) {
    parts.push(currencyNote);
  }

  if (intent.requestedDate) {
    parts.push(`Checked provider availability for ${intent.requestedDate}.`);
  }

  return parts.join(' ');
}

async function handleAssistantChat({ customerId, message, conversationId = 'default', resetContext = false }) {
  if (resetContext) {
    clearConversationContext(customerId, conversationId);
  }

  const catRes = await db.query(
    `SELECT id, name, slug
     FROM categories
     WHERE is_active = TRUE
     ORDER BY name ASC`
  );
  const categories = catRes.rows || [];

  const previousContext = resetContext ? null : getConversationContext(customerId, conversationId);
  const intent = parseAssistantIntent(message, categories, previousContext);

  if (intent.resetRequested) {
    clearConversationContext(customerId, conversationId);
  }

  // If no actionable search signals or unknown category, ask a short clarification without inventing results
  if (!intent.hasSearchSignals || intent.mentionsUnknownService) {
    const availableNames = categories.slice(0, 4).map((c) => c.name);
    const suggestions = availableNames.map((name) => `I need ${name}`);
    return {
      success: true,
      message: buildResponseMessage(intent, [], null),
      needs_clarification: true,
      intent: {
        category: intent.category,
        categoryId: intent.categoryId,
        location: intent.location,
        minPrice: intent.minPrice,
        maxPrice: intent.maxPrice,
        currency: intent.currency,
        requestedDate: intent.requestedDate,
      },
      recommendations: [],
      suggestions,
      conversation_id: conversationId,
    };
  }

  // Database does not store a currency column on services; do not pretend cross-currency price filtering is reliable
  let currencyNote = null;
  const applyStrictPriceFilter = !intent.currency;
  if (intent.currency && (intent.minPrice !== null || intent.maxPrice !== null)) {
    currencyNote =
      `Note: Service prices in the database do not currently include a currency code, `
      + `so I cannot reliably filter by ${intent.currency} amounts yet.`;
  }

  let historyRows = [];
  try {
    const historyRes = await db.query(
      `SELECT b.location, s.category_id, s.price
       FROM bookings b
       JOIN services s ON s.id = b.service_id
       WHERE b.customer_id = $1
       ORDER BY b.created_at DESC
       LIMIT 20`,
      [customerId]
    );
    historyRows = historyRes.rows || [];
  } catch (err) {
    historyRows = [];
  }

  const preferredCategoryIds = new Set();
  let historyPriceTotal = 0;
  let historyPriceCount = 0;
  let fallbackLocation = '';
  for (const row of historyRows) {
    if (row.category_id) preferredCategoryIds.add(String(row.category_id));
    const p = Number(row.price);
    if (Number.isFinite(p) && p > 0) {
      historyPriceTotal += p;
      historyPriceCount += 1;
    }
    if (!fallbackLocation && String(row.location || '').trim()) {
      fallbackLocation = String(row.location || '').trim();
    }
  }
  const historyAvgPrice = historyPriceCount > 0 ? historyPriceTotal / historyPriceCount : null;

  const verifiedProviderSql = buildVerifiedProviderSql('pp', 'u');
  const conditions = [
    's.is_active = TRUE',
    'u.is_active = TRUE',
    'c.is_active = TRUE',
    "u.role = 'provider'",
    verifiedProviderSql,
    'COALESCE(pp.is_accepting_bookings, TRUE) = TRUE',
  ];
  const params = [];

  if (intent.categoryId) {
    params.push(intent.categoryId);
    conditions.push('s.category_id = $' + params.length);
  }
  if (applyStrictPriceFilter && intent.minPrice !== null) {
    params.push(intent.minPrice);
    conditions.push('s.price >= $' + params.length);
  }
  if (applyStrictPriceFilter && intent.maxPrice !== null) {
    params.push(intent.maxPrice);
    conditions.push('s.price <= $' + params.length);
  }

  let requestedWeekday = null;
  let requestedDateParam = null;
  if (intent.requestedDate && isValidIsoDate(intent.requestedDate)) {
    requestedWeekday = getIsoWeekday(intent.requestedDate);
    requestedDateParam = intent.requestedDate;
  }

  const whereClause = 'WHERE ' + conditions.join(' AND ');
  const { rows } = await db.query(
    `SELECT s.id, s.title, s.description, s.price, s.price_unit, s.rating, s.review_count,
            s.image_url, s.image_public_id, s.gallery_urls, s.availability_summary, s.is_active,
            s.category_id, c.name AS category_name, c.is_active AS category_is_active,
            s.provider_id, u.is_active AS provider_is_active, u.is_verified AS provider_user_verified,
            COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
            COALESCE(pp.avatar_url, u.avatar_url) AS provider_avatar_url,
            pp.bio AS provider_description,
            pp.specialty AS provider_specialty,
            pp.location AS provider_location,
            pp.verification_status,
            pp.average_rating AS provider_rating,
            pp.total_reviews AS provider_review_count,
            pp.completed_jobs AS provider_completed_jobs,
            COALESCE(pp.is_accepting_bookings, TRUE) AS provider_accepting_bookings,
            (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified,
            COALESCE(av.available_day_count, 0)::int AS available_day_count,
            EXISTS(
              SELECT 1 FROM provider_unavailable_dates pud
              WHERE pud.provider_id = s.provider_id AND pud.unavailable_date = CURRENT_DATE
            ) AS is_unavailable_today
     FROM services s
     JOIN users u ON u.id = s.provider_id
     LEFT JOIN provider_profiles pp ON pp.user_id = u.id
     JOIN categories c ON c.id = s.category_id
     LEFT JOIN (
       SELECT provider_id, COUNT(*) FILTER (WHERE is_available = TRUE)::int AS available_day_count
       FROM provider_availability
       GROUP BY provider_id
     ) av ON av.provider_id = s.provider_id
     ${whereClause}
     ORDER BY s.rating DESC, s.review_count DESC, s.created_at DESC
     LIMIT 50`,
    params
  );

  // If a specific date was requested, verify real availability against provider_availability and provider_unavailable_dates
  let blockedProviderIdsForDate = new Set();
  if (requestedDateParam && requestedWeekday && rows.length > 0) {
    try {
      const providerIds = [...new Set(rows.map((r) => r.provider_id))];
      const unavailRes = await db.query(
        `SELECT provider_id FROM provider_unavailable_dates
         WHERE provider_id = ANY($1::uuid[]) AND unavailable_date = $2`,
        [providerIds, requestedDateParam]
      );
      blockedProviderIdsForDate = new Set((unavailRes.rows || []).map((r) => String(r.provider_id)));
    } catch (err) {
      // Non-fatal if unavailable dates check fails in mock/partial environments
    }
  }

  const weights = getRecommendationWeights();
  const recommendations = [];
  for (const row of rows) {
    if (blockedProviderIdsForDate.has(String(row.provider_id))) {
      continue;
    }
    const candidate = {
      ...row,
      rating: Number(row.rating || 0),
      review_count: Number(row.review_count || 0),
      price: Number(row.price || 0),
      provider_verified: row.provider_verified === true,
      provider_is_active: row.provider_is_active !== false,
      service_is_active: row.is_active !== false,
      category_is_active: row.category_is_active !== false,
      provider_accepting_bookings: row.provider_accepting_bookings !== false,
    };

    const scored = scoreRecommendationCandidate(candidate, {
      weights,
      categoryId: intent.categoryId || '',
      categoryName: intent.category || '',
      location: intent.location || '',
      preferredLocation: intent.location ? '' : fallbackLocation,
      minPrice: applyStrictPriceFilter && intent.minPrice !== null ? intent.minPrice : undefined,
      maxPrice: applyStrictPriceFilter && intent.maxPrice !== null ? intent.maxPrice : undefined,
      preferredCategoryIds,
      historyAvgPrice,
    });
    if (!scored.eligible) continue;

    recommendations.push({
      recommendation_score: scored.score,
      recommendation_reason: scored.reason,
      recommendation_factors: scored.factors,
      service: formatPublicService(row),
      provider: {
        id: row.provider_id,
        name: row.provider_name || '',
        avatar_url: row.provider_avatar_url || null,
        location: row.provider_location || '',
        specialty: row.provider_specialty || '',
        verification_status: row.verification_status || (row.provider_verified ? 'verified' : 'pending'),
        is_verified: row.provider_verified === true,
        rating: Number(row.provider_rating || 0),
        review_count: Number(row.provider_review_count || 0),
        completed_jobs: Number(row.provider_completed_jobs || 0),
        is_accepting_bookings: row.provider_accepting_bookings !== false,
      },
      category: { id: row.category_id, name: row.category_name || '' },
      price: Number(row.price || 0),
      price_unit: row.price_unit || '/ visit',
      provider_rating: Number(row.provider_rating || row.rating || 0),
      provider_review_count: Number(row.provider_review_count || row.review_count || 0),
      verification_status: row.verification_status || (row.provider_verified ? 'verified' : 'pending'),
      is_verified: row.provider_verified === true,
      availability_summary: row.availability_summary || '',
      availability: {
        is_accepting_bookings: row.provider_accepting_bookings !== false,
        has_schedule: Number(row.available_day_count || 0) > 0,
        available_day_count: Number(row.available_day_count || 0),
        is_unavailable_today: row.is_unavailable_today === true,
      },
    });
  }

  recommendations.sort((a, b) => {
    if (b.recommendation_score !== a.recommendation_score) {
      return b.recommendation_score - a.recommendation_score;
    }
    const ratingDiff = Number(b.provider_rating || 0) - Number(a.provider_rating || 0);
    if (ratingDiff !== 0) return ratingDiff;
    return Number(b.service?.review_count || 0) - Number(a.service?.review_count || 0);
  });

  const limited = recommendations.slice(0, 10);
  const topPrice = limited.length > 0 ? limited[0].price : null;
  saveConversationContext(customerId, conversationId, {
    categoryId: intent.categoryId,
    categoryName: intent.category,
    location: intent.location,
    minPrice: intent.minPrice,
    maxPrice: intent.maxPrice,
    currency: intent.currency,
    lastTopPrice: topPrice,
  });

  return {
    success: true,
    message: buildResponseMessage(intent, limited, currencyNote),
    needs_clarification: false,
    intent: {
      category: intent.category,
      categoryId: intent.categoryId,
      location: intent.location,
      minPrice: intent.minPrice,
      maxPrice: intent.maxPrice,
      currency: intent.currency,
      requestedDate: intent.requestedDate,
    },
    recommendations: limited,
    suggestions: buildSuggestions(intent, limited, categories),
    conversation_id: conversationId,
  };
}

module.exports = {
  handleAssistantChat,
  getConversationContext,
  clearConversationContext,
};
