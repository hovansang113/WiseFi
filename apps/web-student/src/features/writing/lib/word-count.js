/**
 * Count words using consistent whitespace-splitting rules:
 * trim leading/trailing whitespace and ignore empty tokens.
 */
export function countWords(text) {
  if (typeof text !== 'string') {
    return 0
  }
  const trimmed = text.trim()
  if (!trimmed) {
    return 0
  }
  return trimmed.split(/\s+/).length
}

/**
 * Evaluate live word count against optional min/max limits.
 * Returns { status: 'below_min' | 'within_range' | 'above_max' | 'neutral', isValid: boolean }.
 */
export function evaluateWordCount(wordCount, minWords, maxWords) {
  const hasMin = typeof minWords === 'number' && Number.isFinite(minWords) && minWords > 0
  const hasMax = typeof maxWords === 'number' && Number.isFinite(maxWords) && maxWords > 0

  if (hasMin && wordCount < minWords) {
    return { status: 'below_min', isValid: false }
  }
  if (hasMax && wordCount > maxWords) {
    return { status: 'above_max', isValid: false }
  }
  if (hasMin || hasMax) {
    return { status: 'within_range', isValid: true }
  }
  return { status: 'neutral', isValid: true }
}
