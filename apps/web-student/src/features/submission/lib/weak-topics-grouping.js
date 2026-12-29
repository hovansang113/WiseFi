const CATEGORY_ORDER = ['Reading', 'Listening', 'Grammar', 'Vocabulary', 'Writing']

const GRAMMAR_PATTERN =
  /\b(grammar|agreement|tense|past|present|future|perfect|wish|causative|conditional|passive|relative|clause|preposition|conjunction|article|modal|gerund|infinitive|pronoun|rewrite|structure|comparative|superlative|word order)\b/i

const VOCABULARY_PATTERN =
  /\b(word form|vocab|vocabulary|collocation|synonym|antonym|idiom|phrasal|lexical|word choice|suffix|prefix)\b/i

const LISTENING_PATTERN =
  /\b(listening|audio|speaker|dialogue|conversation|radio|lecture)\b/i

const WRITING_PATTERN = /\b(essay|writing|paragraph|composition)\b/i

export function classifyWeakTopicCategory(item) {
  const text = `${item?.topic || ''} ${item?.explanation || ''}`.toLowerCase()
  if (LISTENING_PATTERN.test(text)) return 'Listening'
  if (WRITING_PATTERN.test(text)) return 'Writing'
  if (GRAMMAR_PATTERN.test(text)) return 'Grammar'
  if (VOCABULARY_PATTERN.test(text)) return 'Vocabulary'
  return 'Reading'
}

export function groupWeakTopicsByCategory(topics) {
  const grouped = new Map(CATEGORY_ORDER.map((category) => [category, []]))
  for (const item of Array.isArray(topics) ? topics : []) {
    if (!item || !item.topic) continue
    const category = classifyWeakTopicCategory(item)
    grouped.get(category).push(item)
  }
  return CATEGORY_ORDER.filter((category) => grouped.get(category).length > 0).map(
    (category) => ({
      category,
      items: grouped.get(category),
    }),
  )
}
