const CATEGORY_SYNONYMS = {
  plumbing: ['plumber', 'plumbing', 'pipe', 'pipes', 'leak', 'leaking', 'drain', 'toilet', 'faucet', 'sink'],
  electrical: ['electrician', 'electrical', 'wiring', 'wire', 'outlet', 'breaker', 'light', 'lighting', 'switch'],
  cleaning: ['clean', 'cleaning', 'cleaner', 'housekeeping', 'maid', 'sanitize', 'sanitizing', 'janitor'],
  painting: ['paint', 'painting', 'painter', 'wall paint', 'repaint'],
  carpentry: ['carpenter', 'carpentry', 'woodwork', 'furniture', 'cabinet', 'door repair'],
  transportation: ['transport', 'transportation', 'moving', 'mover', 'delivery', 'pickup', 'haul'],
  'computer repair': ['computer', 'laptop', 'pc', 'desktop', 'software', 'hardware', 'computer repair'],
  'beauty & care': ['beauty', 'salon', 'hair', 'makeup', 'barber', 'grooming', 'care'],
};

const STOP_WORDS_AFTER_LOCATION =
  /\b(?:below|under|less than|max|maximum|up to|above|over|min|minimum|at least|between|for|available|with|who|that|today|tomorrow|etb|birr|usd)\b|[,.?!;]/i;

function normalizeText(value) {
  return String(value || '').trim().toLowerCase();
}

function matchCategoryFromMessage(text, availableCategories = []) {
  const normalized = normalizeText(text);
  if (!normalized || !Array.isArray(availableCategories) || availableCategories.length === 0) {
    return null;
  }

  for (const category of availableCategories) {
    const catName = normalizeText(category.name);
    const catSlug = normalizeText(category.slug).replace(/-/g, ' ');
    if (catName && normalized.includes(catName)) {
      return { id: String(category.id), name: category.name };
    }
    if (catSlug && normalized.includes(catSlug)) {
      return { id: String(category.id), name: category.name };
    }
  }

  for (const category of availableCategories) {
    const catName = normalizeText(category.name);
    const synonyms = CATEGORY_SYNONYMS[catName] || [];
    for (const keyword of synonyms) {
      const pattern = new RegExp(`\\b${keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\b`, 'i');
      if (pattern.test(normalized)) {
        return { id: String(category.id), name: category.name };
      }
    }
  }

  return null;
}

function extractLocation(text) {
  const raw = String(text || '').trim();
  const match = raw.match(/\b(?:in|near|around|at)\s+([a-zA-Z0-9\s-]{2,60})/i);
  if (!match) return '';

  let candidate = match[1].trim();
  const stopMatch = candidate.match(STOP_WORDS_AFTER_LOCATION);
  if (stopMatch && stopMatch.index !== undefined) {
    candidate = candidate.slice(0, stopMatch.index).trim();
  }
  candidate = candidate.replace(/\b(?:area|city|town)\b$/i, '').trim();
  if (candidate.length < 2) return '';
  if (/^(?:the|my|this|a|an|home|house|office|verified|cheaper|another)$/i.test(candidate)) {
    return '';
  }
  return candidate;
}

function extractBudgetAndCurrency(text) {
  const raw = String(text || '');
  let currency = null;
  if (/\b(?:etb|birr)\b/i.test(raw)) {
    currency = 'ETB';
  } else if (/\busd\b/i.test(raw) || /\$/.test(raw)) {
    currency = 'USD';
  }

  let minPrice = null;
  let maxPrice = null;

  const betweenMatch = raw.match(/\bbetween\s+(\d+(?:\.\d+)?)\s+(?:and|to|-)\s+(\d+(?:\.\d+)?)/i);
  if (betweenMatch) {
    const first = Number(betweenMatch[1]);
    const second = Number(betweenMatch[2]);
    if (Number.isFinite(first) && Number.isFinite(second)) {
      minPrice = Math.min(first, second);
      maxPrice = Math.max(first, second);
      return { minPrice, maxPrice, currency };
    }
  }

  const maxMatch = raw.match(
    /(?:\b(?:below|under|less than|max|maximum|up to|budget(?:\s+of)?)\s*(?:is|of)?\s*\$?\s*(\d+(?:\.\d+)?)|(\d+(?:\.\d+)?)\s*(?:etb|birr|usd)\s*(?:or less|max|maximum)?)/i
  );
  if (maxMatch) {
    const value = Number(maxMatch[1] || maxMatch[2]);
    if (Number.isFinite(value) && value >= 0) {
      maxPrice = value;
    }
  }

  const minMatch = raw.match(/\b(?:above|over|more than|min|minimum|at least)\s*\$?\s*(\d+(?:\.\d+)?)/i);
  if (minMatch) {
    const value = Number(minMatch[1]);
    if (Number.isFinite(value) && value >= 0) {
      minPrice = value;
    }
  }

  return { minPrice, maxPrice, currency };
}

function extractRequestedDate(text, now = new Date()) {
  const normalized = normalizeText(text);
  const isoMatch = normalized.match(/\b(\d{4}-\d{2}-\d{2})\b/);
  if (isoMatch) {
    return isoMatch[1];
  }
  if (/\btoday\b/.test(normalized)) {
    return now.toISOString().slice(0, 10);
  }
  if (/\btomorrow\b/.test(normalized)) {
    const tomorrow = new Date(now.getTime() + 24 * 60 * 60 * 1000);
    return tomorrow.toISOString().slice(0, 10);
  }
  return null;
}

function isCheaperFollowUp(text) {
  return /\b(?:cheaper|lower price|less expensive|more affordable|lower budget|budget friendly)\b/i.test(
    String(text || '')
  );
}

function isResetIntent(text) {
  return /\b(?:start over|reset|new search|clear filters)\b/i.test(String(text || ''));
}

function parseAssistantIntent(rawMessage, availableCategories = [], previousContext = null, now = new Date()) {
  const message = String(rawMessage || '').trim();
  const resetRequested = isResetIntent(message);
  const baseContext = resetRequested ? null : previousContext;

  const matchedCategory = matchCategoryFromMessage(message, availableCategories);
  const extractedLocation = extractLocation(message);
  const { minPrice, maxPrice, currency } = extractBudgetAndCurrency(message);
  const requestedDate = extractRequestedDate(message, now);
  const wantsVerified = /\bverified\b/i.test(message);
  const cheaperRequested = isCheaperFollowUp(message);

  let finalCategoryId = matchedCategory ? matchedCategory.id : (baseContext?.categoryId || null);
  let finalCategoryName = matchedCategory ? matchedCategory.name : (baseContext?.categoryName || null);
  let finalLocation = extractedLocation || (baseContext?.location || null);
  let finalMinPrice = minPrice !== null ? minPrice : (matchedCategory ? null : (baseContext?.minPrice ?? null));
  let finalMaxPrice = maxPrice !== null ? maxPrice : (matchedCategory ? null : (baseContext?.maxPrice ?? null));
  let finalCurrency = currency || (matchedCategory ? null : (baseContext?.currency || null));

  if (cheaperRequested && finalMaxPrice === null) {
    const referencePrice = baseContext?.maxPrice ?? baseContext?.lastTopPrice ?? null;
    if (Number.isFinite(referencePrice) && referencePrice > 1) {
      finalMaxPrice = Math.max(1, Math.floor(referencePrice * 0.8));
    }
  } else if (cheaperRequested && maxPrice === null && Number.isFinite(baseContext?.maxPrice)) {
    finalMaxPrice = Math.max(1, Math.floor(baseContext.maxPrice * 0.8));
  }

  const hasSearchSignals = Boolean(
    finalCategoryId
      || finalLocation
      || finalMinPrice !== null
      || finalMaxPrice !== null
      || requestedDate
      || wantsVerified
      || cheaperRequested
  );

  // Check if message mentions a service-like request with an unknown category
  const mentionsUnknownService = !matchedCategory
    && !baseContext?.categoryId
    && /\b(?:need|find|want|looking for|book|hire|repair|fix)\b/i.test(message)
    && !extractedLocation
    && minPrice === null
    && maxPrice === null;

  return {
    categoryId: finalCategoryId,
    category: finalCategoryName,
    location: finalLocation,
    minPrice: finalMinPrice,
    maxPrice: finalMaxPrice,
    currency: finalCurrency,
    requestedDate,
    verifiedOnly: true,
    cheaperRequested,
    resetRequested,
    hasSearchSignals,
    mentionsUnknownService,
    description: message,
  };
}

module.exports = {
  parseAssistantIntent,
  matchCategoryFromMessage,
  extractLocation,
  extractBudgetAndCurrency,
  extractRequestedDate,
};
