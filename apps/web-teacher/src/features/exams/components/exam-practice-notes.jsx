import { ExamContentField } from './exam-content-field.jsx'

const VOCABULARY_FIELDS = [
  ['word', 'Từ', 100], ['partOfSpeech', 'Loại từ', 50], ['pronunciation', 'Phiên âm', 100],
  ['meaning', 'Nghĩa', 200], ['example', 'Ví dụ', 300],
]

const GRAMMAR_FIELDS = [
  ['topic', 'Chủ điểm', 100], ['usage', 'Cách dùng', 600], ['affirmative', 'Khẳng định', 300],
  ['negative', 'Phủ định', 300], ['interrogative', 'Nghi vấn', 300], ['signals', 'Dấu hiệu', 300],
  ['example', 'Ví dụ', 600],
]

export function ExamPracticeNotes({ layout, editing, onChange }) {
  return (
    <div className="exam-practice-notes">
      <section>
        <h3>I. Mục tiêu bài học</h3>
        <ul className="exam-objectives">
          {layout.learningObjectives.map((objective, index) => (
            <li key={index}>
              <ExamContentField label={`Mục tiêu ${index + 1}`} hideLabel value={objective} editing={editing}
                maxLength={400} rows={2} onChange={(value) => onChange({
                  learningObjectives: layout.learningObjectives.map((item, position) =>
                    position === index ? value : item),
                })} />
            </li>
          ))}
        </ul>
      </section>
      <section>
        <h3>II. Từ vựng</h3>
        <div className="exam-table-scroll" tabIndex={0} role="region" aria-label="Bảng từ vựng">
          <table className="exam-table">
            <thead><tr>{VOCABULARY_FIELDS.map(([key, label]) => <th key={key} scope="col">{label}</th>)}</tr></thead>
            <tbody>
              {layout.vocabulary.map((entry, index) => (
                <tr key={index}>
                  {VOCABULARY_FIELDS.map(([key, label, maxLength]) => (
                    <td key={key}>
                      <ExamContentField label={`${label}, hàng ${index + 1}`} hideLabel value={entry[key]}
                        editing={editing} maxLength={maxLength} onChange={(value) => onChange({
                          vocabulary: layout.vocabulary.map((item, position) =>
                            position === index ? { ...item, [key]: value } : item),
                        })} />
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
      <section>
        <h3>III. Ngữ pháp</h3>
        <div className="exam-grid exam-grammar">
          {GRAMMAR_FIELDS.map(([key, label, maxLength]) => (
            <ExamContentField key={key} label={label} value={layout.grammar[key]} editing={editing}
              maxLength={maxLength} onChange={(value) => onChange({ grammar: { ...layout.grammar, [key]: value } })} />
          ))}
        </div>
      </section>
    </div>
  )
}
