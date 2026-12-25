import { countWords, evaluateWordCount } from './word-count.js'

/**
 * Validate all questions (Multiple Choice and Essay/Writing) or standalone writing content
 * before allowing manual exam/assignment submission.
 */
export function validateExamSubmission({
  questions = [],
  answers = {},
  content = '',
  minWords = null,
  maxWords = null,
}) {
  const issues = []

  if (Array.isArray(questions) && questions.length > 0) {
    questions.forEach((question, index) => {
      const questionNumber = index + 1
      const rawAnswer = answers?.[question.id] ?? ''
      const trimmed = String(rawAnswer).trim()
      const optionKeys = question.options ? Object.keys(question.options) : []
      const isChoice = optionKeys.length > 0

      if (isChoice) {
        if (!trimmed || !Object.prototype.hasOwnProperty.call(question.options, trimmed)) {
          issues.push({
            questionId: question.id,
            questionNumber,
            reason: 'unanswered',
            message: 'Vui lòng chọn một đáp án.',
          })
        }
        return
      }

      if (!trimmed) {
        issues.push({
          questionId: question.id,
          questionNumber,
          reason: 'empty',
          message: 'Câu trả lời không được để trống.',
        })
        return
      }

      const qMin = question.minWords ?? null
      const qMax = question.maxWords ?? null
      if (qMin != null || qMax != null) {
        const wc = countWords(trimmed)
        const evalResult = evaluateWordCount(wc, qMin, qMax)
        if (!evalResult.isValid) {
          const message =
            evalResult.status === 'below_min'
              ? `Cần tối thiểu ${qMin} từ (hiện tại ${wc} từ).`
              : `${wc} / ${qMax} words - Maximum ${qMax} words allowed.`
          issues.push({
            questionId: question.id,
            questionNumber,
            reason: evalResult.status,
            message,
          })
        }
      }
    })

    return {
      valid: issues.length === 0,
      issues,
      incompleteCount: issues.length,
      questionNumbers: issues.map((item) => item.questionNumber),
    }
  }

  // Standalone Short Writing validation
  const trimmedContent = String(content ?? '').trim()
  if (!trimmedContent) {
    issues.push({
      questionId: 'content',
      questionNumber: 1,
      reason: 'empty',
      message: 'Nội dung bài viết không được để trống.',
    })
  } else if (minWords != null || maxWords != null) {
    const wc = countWords(trimmedContent)
    const evalResult = evaluateWordCount(wc, minWords, maxWords)
    if (!evalResult.isValid) {
      const message =
        evalResult.status === 'below_min'
          ? `Cần tối thiểu ${minWords} từ (hiện tại ${wc} từ).`
          : `Vượt quá tối đa ${maxWords} từ (hiện tại ${wc} từ).`
      issues.push({
        questionId: 'content',
        questionNumber: 1,
        reason: evalResult.status,
        message,
      })
    }
  }

  return {
    valid: issues.length === 0,
    issues,
    incompleteCount: issues.length,
    questionNumbers: issues.map((item) => item.questionNumber),
  }
}
