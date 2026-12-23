import { ExamContentField } from './exam-content-field.jsx'

const QUESTION_TYPES = {
  MULTIPLE_CHOICE: 'Trắc nghiệm',
  TRUE_FALSE: 'Đúng / Sai',
  WORD_FORM: 'Biến đổi từ',
  WORD_ORDER: 'Sắp xếp từ',
  SENTENCE_REWRITE: 'Viết lại câu',
  ESSAY: 'Bài viết',
}

export function ExamQuestion({ question, number, editing, practice, onChange }) {
  const hasOptions = question.options.length > 0
  const trueFalse = question.type === 'TRUE_FALSE'
  const essay = question.type === 'ESSAY'

  function update(field, value) {
    onChange({ ...question, [field]: value })
  }

  function field(key, label, maxLength, rows, optional) {
    return <ExamContentField label={label} value={question[key]} onChange={(value) => update(key, value)}
      editing={editing} maxLength={maxLength} rows={rows} optional={optional} />
  }

  return (
    <article className="exam-question">
      <div className="exam-question-heading">
        <h4>Câu {number}</h4>
        <span>{QUESTION_TYPES[question.type] ?? QUESTION_TYPES.MULTIPLE_CHOICE}
          {!practice && question.points != null && ` · ${question.points.toLocaleString('vi-VN')} điểm`}
        </span>
      </div>
      {editing ? field('topic', 'Chủ điểm', 100) : <p className="exam-muted">{question.topic}</p>}
      {editing ? field('prompt', 'Nội dung câu hỏi', 3000, 3) : <p className="exam-text">{question.prompt}</p>}
      {hasOptions ? (
        <fieldset className="exam-question-options">
          <legend className={editing ? 'exam-label' : 'sr-only'}>
            {editing ? 'Lựa chọn và đáp án đúng' : 'Các lựa chọn'}
          </legend>
          {question.options.map((option, index) => {
            const label = (trueFalse ? 'TF' : 'ABCD')[index]
            const correct = question.correctOption === index
            return (
              <div className={`exam-option${correct ? ' exam-option--correct' : ''}`} key={label}>
                {editing && (
                  <input type="radio" name={`correct-${number}`} aria-label={`Đáp án đúng câu ${number} — ${label}`}
                    checked={correct} required onChange={() => update('correctOption', index)} />
                )}
                <span className="exam-option-label">{label}</span>
                {editing && !trueFalse ? (
                  <input className="exam-option-text" aria-label={`Lựa chọn ${label} câu ${number}`} required
                    maxLength={400} value={option} onChange={(event) => {
                      update('options', question.options.map((item, position) =>
                        position === index ? event.target.value : item))
                    }} />
                ) : <span className="exam-option-text">{option}</span>}
                {!editing && correct && <span className="exam-option-answer">Đáp án</span>}
              </div>
            )
          })}
        </fieldset>
      ) : field('answerText', essay ? 'Bài viết mẫu' : 'Đáp án mẫu', 3000, essay ? 4 : 2)}
      {practice && field('hint', 'Gợi ý', 500, editing ? 2 : undefined)}
      {(editing || question.explanation) && (
        field('explanation', essay ? 'Hướng dẫn chấm' : 'Giải thích', 1000, 2, !practice)
      )}
    </article>
  )
}
