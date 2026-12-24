const DEFAULT_WEIGHTS = {
  categoryRelevance: 25,
  locationRelevance: 20,
  availability: 20,
  customerRating: 15,
  priceSuitability: 10,
  providerReliability: 10,
};

function readWeight(name, fallback) {
  const raw = process.env[name];
  if (raw === undefined || raw === null || String(raw).trim() === '') return fallback;
  const value = Number(raw);
  if (!Number.isFinite(value) || value < 0) return fallback;
  return value;
}

function getRecommendationWeights() {
  const weights = {
    categoryRelevance: readWeight('RECOMMENDATION_WEIGHT_CATEGORY', DEFAULT_WEIGHTS.categoryRelevance),
    locationRelevance: readWeight('RECOMMENDATION_WEIGHT_LOCATION', DEFAULT_WEIGHTS.locationRelevance),
    availability: readWeight('RECOMMENDATION_WEIGHT_AVAILABILITY', DEFAULT_WEIGHTS.availability),
    customerRating: readWeight('RECOMMENDATION_WEIGHT_CUSTOMER_RATING', DEFAULT_WEIGHTS.customerRating),
    priceSuitability: readWeight('RECOMMENDATION_WEIGHT_PRICE_SUITABILITY', DEFAULT_WEIGHTS.priceSuitability),
    providerReliability: readWeight('RECOMMENDATION_WEIGHT_PROVIDER_RELIABILITY', DEFAULT_WEIGHTS.providerReliability),
  };
  const total = Object.values(weights).reduce((sum, n) => sum + n, 0);
  if (total <= 0) return { ...DEFAULT_WEIGHTS };
  const factor = 100 / total;
  const normalized = {};
  for (const [k, v] of Object.entries(weights)) normalized[k] = v * factor;
  return normalized;
}

function normalizeText(value) {
  return String(value || '').trim().toLowerCase();
}

function tokenizeLocation(value) {
  return normalizeText(value)
    .split(/[^a-z0-9]+/i)
    .map((t) => t.trim())
    .filter((t) => t.length >= 2);
}

function computeLocationScore(requestedLocation, providerLocation, preferredLocation = '') {
  const requested = normalizeText(requestedLocation);
  const preferred = normalizeText(preferredLocation);
  const provider = normalizeText(providerLocation);
  const target = requested || preferred;
  const isExplicit = Boolean(requested);

  if (!target) {
    return { score: 0.5, reason: null, matched: false, neutral: true };
  }
  if (!provider) {
    return { score: isExplicit ? 0 : 0.25, reason: null, matched: false, neutral: false };
  }
  if (provider === target || provider.includes(target) || target.includes(provider)) {
    return {
      score: 1,
      reason: isExplicit
        ? `serves your area (${providerLocation})`
        : `serves your previous booking area (${providerLocation})`,
      matched: true,
      neutral: false,
    };
  }
  const targetTokens = new Set(tokenizeLocation(target));
  const provTokens = new Set(tokenizeLocation(provider));
  let overlap = 0;
  for (const token of targetTokens) {
    if (provTokens.has(token)) overlap += 1;
  }
  if (overlap > 0) {
    return {
      score: 0.75,
      reason: isExplicit
        ? `serves a nearby or related area (${providerLocation})`
        : `serves an area near your previous booking (${providerLocation})`,
      matched: true,
      neutral: false,
    };
  }
  return { score: isExplicit ? 0 : 0.25, reason: null, matched: false, neutral: false };
}

function computeCategoryScore({ requestedCategoryId, requestedCategoryName, serviceCategoryId, serviceCategoryName, preferredCategoryIds }) {
  const requestedId = String(requestedCategoryId || '').trim();
  const requestedName = normalizeText(requestedCategoryName);
  const serviceId = String(serviceCategoryId || '').trim();
  const serviceName = normalizeText(serviceCategoryName);
  const preferred = preferredCategoryIds instanceof Set ? preferredCategoryIds : new Set();

  if (requestedId) {
    if (serviceId && serviceId === requestedId) {
      return { score: 1, reason: `matches your selected ${serviceCategoryName || 'service'} category` };
    }
    return { score: 0, reason: null };
  }
  if (requestedName) {
    if (serviceName && serviceName === requestedName) {
      return { score: 1, reason: `matches your selected ${serviceCategoryName || 'service'} category` };
    }
    return { score: 0, reason: null };
  }
  if (preferred.size > 0) {
    if (serviceId && preferred.has(serviceId)) {
      return { score: 1, reason: `matches a category you booked before (${serviceCategoryName || 'service'})` };
    }
    return { score: 0.25, reason: null };
  }
  return { score: 0.5, reason: null, neutral: true };
}

function computeAvailabilityScore(row) {
  const accepting = row.provider_accepting_bookings !== false;
  const hasSchedule = Number(row.available_day_count || 0) > 0;
  const blockedToday = Boolean(row.is_unavailable_today);
  if (!accepting) return { score: 0, reason: null, eligible: false };
  if (hasSchedule && !blockedToday) {
    return { score: 1, reason: 'is currently accepting bookings', eligible: true };
  }
  if (hasSchedule && blockedToday) {
    return { score: 0.25, reason: 'has a configured availability schedule', eligible: true };
  }
  return { score: 0.25, reason: 'is listed as accepting bookings', eligible: true };
}

function computeRatingScore(averageRating, reviewCount) {
  const rating = Number(averageRating || 0);
  const count = Number(reviewCount || 0);
  if (count <= 0 || rating <= 0) {
    return { score: 0.5, reason: null, neutral: true };
  }
  const normalized = Math.max(0, Math.min(1, rating / 5));
  return {
    score: normalized,
    reason: `has a ${rating.toFixed(1)}/5 rating from ${count} review${count === 1 ? '' : 's'}`,
  };
}

function computePriceScore({ price, minPrice, maxPrice, historyAvgPrice }) {
  const value = Number(price);
  if (!Number.isFinite(value) || value < 0) return { score: 0, reason: null };

  const hasMin = Number.isFinite(minPrice);
  const hasMax = Number.isFinite(maxPrice);
  if (hasMin || hasMax) {
    const minOk = !hasMin || value >= minPrice;
    const maxOk = !hasMax || value <= maxPrice;
    if (minOk && maxOk) {
      return { score: 1, reason: 'fits your selected price range' };
    }
    return { score: 0, reason: null };
  }

  if (Number.isFinite(historyAvgPrice) && historyAvgPrice > 0) {
    const diffRatio = Math.abs(value - historyAvgPrice) / historyAvgPrice;
    if (diffRatio <= 0.2) return { score: 1, reason: 'is priced close to services you booked before' };
    if (diffRatio <= 0.5) return { score: 0.7, reason: null };
    if (diffRatio <= 1.0) return { score: 0.4, reason: null };
    return { score: 0.2, reason: null };
  }

  return { score: 0.5, reason: null, neutral: true };
}

function computeReliabilityScore(row) {
  const verified = row.provider_verified === true;
  const completedJobs = Number(row.provider_completed_jobs || 0);
  if (!verified) {
    return { score: 0, reason: null, eligible: false };
  }
  let score = 0.8;
  if (completedJobs >= 20) score = 1;
  else if (completedJobs >= 5) score = 0.9;
  else if (completedJobs >= 1) score = 0.85;
  const reason = completedJobs > 0
    ? `is verified and has completed ${completedJobs} job${completedJobs === 1 ? '' : 's'}`
    : 'is a verified provider';
  return { score, reason, eligible: true };
}

function buildRecommendationReason({ category, location, availability, rating, price, reliability }) {
  const parts = [];
  if (category && category.reason) parts.push(category.reason);
  if (location && location.reason) parts.push(location.reason);
  if (reliability && reliability.reason) parts.push(reliability.reason);
  if (rating && rating.reason) parts.push(rating.reason);
  if (availability && availability.reason) parts.push(availability.reason);
  if (price && price.reason) parts.push(price.reason);

  const unique = [];
  for (const part of parts) {
    if (part && !unique.includes(part)) unique.push(part);
  }
  const selected = unique.slice(0, 3);
  if (selected.length === 0) {
    return 'Recommended based on verified provider status, availability, and current service listing quality.';
  }
  return `Recommended because this provider ${selected.join(', ')}.`.replace(/\s+/g, ' ').trim();
}

function scoreRecommendationCandidate(candidate, context = {}) {
  const weights = context.weights || getRecommendationWeights();
  const category = computeCategoryScore({
    requestedCategoryId: context.categoryId,
    requestedCategoryName: context.categoryName,
    serviceCategoryId: candidate.category_id,
    serviceCategoryName: candidate.category_name,
    preferredCategoryIds: context.preferredCategoryIds,
  });
  const location = computeLocationScore(
    context.location,
    candidate.provider_location,
    context.preferredLocation
  );
  const availability = computeAvailabilityScore(candidate);
  const rating = computeRatingScore(candidate.rating, candidate.review_count);
  const price = computePriceScore({
    price: candidate.price,
    minPrice: context.minPrice,
    maxPrice: context.maxPrice,
    historyAvgPrice: context.historyAvgPrice,
  });
  const reliability = computeReliabilityScore(candidate);

  const eligible = Boolean(
    candidate
      && candidate.provider_verified === true
      && candidate.provider_is_active !== false
      && candidate.service_is_active !== false
      && candidate.category_is_active !== false
      && candidate.provider_accepting_bookings !== false
      && availability.eligible !== false
      && reliability.eligible !== false
      && (!context.categoryId || String(candidate.category_id) === String(context.categoryId))
      && (!normalizeText(context.categoryName) || normalizeText(candidate.category_name) === normalizeText(context.categoryName))
  );

  const locationEligible = !normalizeText(context.location) || location.matched === true;
  const finalEligible = eligible && locationEligible;

  const weighted = (
    category.score * weights.categoryRelevance +
    location.score * weights.locationRelevance +
    availability.score * weights.availability +
    rating.score * weights.customerRating +
    price.score * weights.priceSuitability +
    reliability.score * weights.providerReliability
  );

  const normalizedScore = Math.max(0, Math.min(100, Number(weighted.toFixed(2))));
  const reason = buildRecommendationReason({ category, location, availability, rating, price, reliability });

  return {
    eligible: finalEligible,
    score: normalizedScore,
    reason,
    factors: {
      category_relevance: Number((category.score * 100).toFixed(2)),
      location_relevance: Number((location.score * 100).toFixed(2)),
      availability: Number((availability.score * 100).toFixed(2)),
      customer_rating: Number((rating.score * 100).toFixed(2)),
      price_suitability: Number((price.score * 100).toFixed(2)),
      provider_reliability: Number((reliability.score * 100).toFixed(2)),
    },
  };
}

module.exports = {
  DEFAULT_WEIGHTS,
  getRecommendationWeights,
  normalizeText,
  computeLocationScore,
  computeCategoryScore,
  computeAvailabilityScore,
  computeRatingScore,
  computePriceScore,
  computeReliabilityScore,
  buildRecommendationReason,
  scoreRecommendationCandidate,
};
