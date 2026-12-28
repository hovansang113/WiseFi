const STATUS_TEXT = {
  queued: 'Đang phân tích bài làm. Nhận xét sẽ tự cập nhật.',
  processing: 'Đang phân tích bài làm. Nhận xét sẽ tự cập nhật.',
  failed: 'Chưa tải được nhận xét AI. Bạn vẫn có thể xem kết quả theo từng phần.',
  unavailable: 'Nhận xét AI chưa khả dụng.',
  insufficient_evidence: 'Bài làm chưa có câu trả lời để AI phân tích.',
}

const numberFormat = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 })

export function AssessmentFeedback({ result }) {
  const { details } = result
  const weakTopics = details.topics.filter((topic) => topic.incorrect > 0)
  const counts = [
    ['Câu đúng', result.correctCount, 'text-emerald-700'],
    ['Câu sai', result.incorrectCount, 'text-red-700'],
    ['Bỏ trống', result.blankCount, 'text-slate-700'],
  ]
  if (details.reviewCount > 0) {
    counts.push(['Nhận xét riêng', details.reviewCount, 'text-slate-700'])
  }

  return (
    <div className="space-y-4 text-slate-900">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h3 className="text-base font-semibold">Kết quả tự động</h3>
        {result.score != null && (
          <p className="text-sm">Điểm phần có đáp án <strong>{numberFormat.format(result.score)}/10</strong></p>
        )}
      </div>
      <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
        {counts.map(([label, value, tone]) => (
          <div key={label} className="rounded-lg bg-slate-50 px-3 py-2 text-sm">
            <span className="text-slate-600">{label}</span>
            <p className={`text-lg font-bold ${tone}`}>{value}</p>
          </div>
        ))}
      </div>
      {details.reviewCount > 0 && (
        <p className="text-sm text-slate-600">Các câu cần nhận xét riêng được đánh giá định tính.</p>
      )}
      <div className="overflow-x-auto">
        <table className="w-full min-w-[300px] text-left text-sm">
          <thead className="border-b border-slate-200 text-slate-600">
            <tr>
              <th scope="col" className="py-2 pr-3">Phần</th>
              <th scope="col" className="px-2 py-2 text-right">Đúng</th>
              <th scope="col" className="px-2 py-2 text-right">Sai</th>
              <th scope="col" className="px-2 py-2 text-right">Bỏ trống</th>
            </tr>
          </thead>
          <tbody>
            {details.sections.map((section) => (
              <tr key={section.label} className="border-b border-slate-100">
                <th scope="row" className="py-2 pr-3 font-medium">{section.label}</th>
                <td className="px-2 py-2 text-right">{section.correct}</td>
                <td className="px-2 py-2 text-right">{section.incorrect}</td>
                <td className="px-2 py-2 text-right">{section.blank}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {weakTopics.length > 0 && (
        <section className="space-y-2">
          <h4 className="text-sm font-semibold">Chủ điểm cần cải thiện</h4>
          <ul className="flex flex-wrap gap-2">
            {weakTopics.map((topic) => (
              <li key={topic.label} className="rounded-md bg-amber-50 px-2.5 py-1 text-sm text-amber-900">
                {topic.label} · {topic.incorrect}/{topic.correct + topic.incorrect} câu sai
              </li>
            ))}
          </ul>
        </section>
      )}
      <section className="space-y-2">
        <h4 className="text-sm font-semibold">Nhận xét AI</h4>
        {result.feedback.length ? (
          <ul className="grid gap-2">
            {result.feedback.map((note) => (
              <li key={note.topic} className="rounded-lg border border-slate-200 px-3 py-2 text-sm">
                <p className="font-semibold">{note.topic}</p>
                <p className="text-slate-700">{note.observation}</p>
                <p className="mt-1 text-slate-700">{note.recommendation}</p>
              </li>
            ))}
          </ul>
        ) : (
          <p role="status" className="text-sm text-slate-600">
            {STATUS_TEXT[result.analysisStatus] || 'Đang chờ nhận xét AI.'}
          </p>
        )}
      </section>
    </div>
  )
}
