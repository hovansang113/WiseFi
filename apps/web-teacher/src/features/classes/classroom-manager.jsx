import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { useAuth } from '@wisefi/auth'
import { apiFetch } from '@wisefi/auth/api-fetch'
import './classroom-manager.css'
import mark from './assets/wise-fi-mark.svg'
import chevron from './assets/chevron-down.svg'
import clipboard from './assets/clipboard.svg'
import plus from './assets/plus.svg'
import check from './assets/check-circle.svg'
import home from './assets/class-home.svg'
import bars from './assets/chart-bars.svg'
import rubric from './assets/rubric-list.svg'
import logoutIcon from './assets/logout.svg'
import bell from './assets/bell.svg'
import addClass from './assets/add-class.svg'

async function request(path, token, options = {}) {
  const response = await apiFetch(path, {
    ...options,
    headers: { Accept: 'application/json', Authorization: `Bearer ${token}`,
      ...(options.body ? { 'Content-Type': 'application/json' } : {}), ...options.headers },
  })
  const data = await response.json().catch(() => null)
  if (!response.ok || !data) throw new Error(data?.detail || data?.message || `Yêu cầu thất bại (${response.status})`)
  return data
}

const initialForm = { name: '', subjectLevel: '', academicYear: '', term: '', submissionRule: 'flexible', defaultRubric: 'general' }
const menu = [
  { label: 'Lớp học', icon: home, active: true, href: '/dashboard' },
  { label: 'Tạo đề', icon: clipboard, href: '/exams' },
  { label: 'Bài nộp & Giám sát AI', icon: check },
  { label: 'Chấm & Duyệt AI', icon: rubric },
]

export function ClassroomManager() {
  const { token, signOut } = useAuth()
  const [classes, setClasses] = useState([])
  const [modal, setModal] = useState('')
  const [form, setForm] = useState(initialForm)
  const [created, setCreated] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [copied, setCopied] = useState(false)
  const nameRef = useRef(null)
  const triggerRef = useRef(null)

  const loadClasses = useCallback(async () => {
    if (!token) return
    try { setClasses(await request('/api/classes', token)); setError('') }
    catch (failure) { setError(failure.message) }
  }, [token])

  useEffect(() => { loadClasses() }, [loadClasses])
  useEffect(() => {
    if (modal === 'create') nameRef.current?.focus()
    const onKeyDown = (event) => { if (event.key === 'Escape' && modal) closeModal() }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [modal])

  function openCreate(event) {
    triggerRef.current = event?.currentTarget || document.activeElement
    setForm(initialForm); setError(''); setModal('create')
  }
  function closeModal() { setModal(''); window.setTimeout(() => triggerRef.current?.focus?.(), 0) }
  function update(key, value) { setForm((current) => ({ ...current, [key]: value })) }

  async function createClass(event) {
    event.preventDefault(); setBusy(true); setError('')
    try {
      const result = await request('/api/classes', token, { method: 'POST', body: JSON.stringify(form) })
      setCreated(result); setModal('invite'); await loadClasses()
    } catch (failure) { setError(failure.message) }
    finally { setBusy(false) }
  }

  async function copyCode() {
    try { await navigator.clipboard.writeText(created.joinCode); setCopied(true); window.setTimeout(() => setCopied(false), 1800) }
    catch { setError('Không thể sao chép mã lớp. Hãy chọn và sao chép thủ công.') }
  }

  return <div className="classroom-app">
    <aside className="classroom-sidebar">
      <a className="classroom-brand" href="/dashboard"><img src={mark} alt="" /><span>WISEFI</span></a>
      <div className="nav-caption">GIẢNG DẠY</div>
      <nav aria-label="Giảng dạy" className="classroom-nav">
        {menu.map((item) => <a key={item.label} href={item.href || '#'} onClick={item.href ? undefined : (e) => e.preventDefault()} className={item.active ? 'active' : ''} aria-current={item.active ? 'page' : undefined}>
          <img src={item.icon} alt="" />{item.label}{item.active && <span className="nav-dot" />}
        </a>)}
      </nav>
      <div className="nav-caption library-caption">THƯ VIỆN</div>
      <nav className="classroom-nav"><Link to="/writing-criteria"><img src={rubric} alt="" />Tiêu chí</Link><a href="#" onClick={(e) => e.preventDefault()}><img src={bars} alt="" />Tiến độ học viên</a></nav>
      <button className="sidebar-logout" onClick={signOut}><img src={logoutIcon} alt="" />Đăng xuất</button>
    </aside>

    <div className="classroom-workspace">
      <header className="classroom-topbar"><div className="breadcrumbs"><span>Giảng dạy</span><b>/</b><strong>Lớp học</strong></div>
        <button className="top-class-switch" onClick={() => document.getElementById('classes-heading')?.scrollIntoView({ behavior: 'smooth' })}>Lớp của tôi <img src={chevron} alt="" /></button>
        <div className="top-user"><button className="bell-button" aria-label="Thông báo"><img src={bell} alt="" /><i /></button><span className="avatar">GV</span><span>Giáo viên</span><img src={chevron} alt="" /></div>
      </header>

      <main className="classroom-main">
        <div className="page-heading"><div><div className="eyebrow">KHÔNG GIAN GIẢNG DẠY</div><h1 id="classes-heading">Lớp học của tôi</h1><p>Quản lý lớp học, học sinh và các hoạt động giảng dạy của bạn.</p></div>
          <button className="primary-button" onClick={openCreate}><img src={plus} alt="" /> Tạo lớp mới</button></div>

        {error && !modal && <div className="inline-error" role="alert">{error}<button onClick={loadClasses}>Thử lại</button></div>}
        <section className="class-metrics" aria-label="Tổng quan lớp học"><article><span className="metric-icon blue"><img src={home} alt="" /></span><div><span className="metric-label">TỔNG SỐ LỚP</span><strong>{classes.length}</strong></div><small>lớp đang quản lý</small></article><article><span className="metric-icon green"><img src={check} alt="" /></span><div><span className="metric-label">HỌC SINH</span><strong>{classes.reduce((sum, item) => sum + Number(item.studentCount || 0), 0)}</strong></div><small>trong tất cả lớp</small></article></section>

        <div className="section-heading"><div><h2>Danh sách lớp</h2><p>Các lớp bạn đang phụ trách</p></div><button className="text-button" onClick={loadClasses}>Làm mới danh sách</button></div>
        {classes.length ? <section className="class-grid" aria-label="Danh sách lớp">{classes.map((item) => <article className="class-card" key={item.id}>
          <div className="class-card-top"><span className="class-card-icon"><img src={home} alt="" /></span><button className="more-button" aria-label={`Tùy chọn lớp ${item.name}`}>···</button></div>
          <h3>{item.name}</h3><p>{item.subjectLevel || 'Lớp học'}</p>
          <div className="class-card-meta"><span><img src={check} alt="" />{item.studentCount} học sinh</span><span>{item.academicYear || ''}{item.term ? ` · ${item.term}` : ''}</span></div>
        </article>)}<button className="add-class-card" onClick={openCreate}><img src={addClass} alt="" /><strong>Tạo lớp mới</strong><span>Tạo không gian cho một nhóm học sinh</span></button></section>
          : <section className="empty-classes"><div className="empty-art"><span><img src={home} alt="" /></span><i>+</i></div><h2>Bắt đầu với lớp học đầu tiên</h2><p>Tạo lớp để quản lý học sinh và chia sẻ mã tham gia riêng cho lớp.</p><button className="primary-button" onClick={openCreate}><img src={plus} alt="" />Tạo lớp mới</button></section>}
      </main>
    </div>

    {modal && <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget && modal === 'create') closeModal() }}>
      {modal === 'create' ? <section className="class-modal create-modal" role="dialog" aria-modal="true" aria-labelledby="create-title">
        <header className="modal-header"><div><div className="modal-brand">WISEFI <span>/</span> GIẢNG DẠY</div><h2 id="create-title">Tạo lớp mới</h2><p>Thiết lập lớp và cách học sinh tham gia. Bạn có thể cập nhật sau.</p></div><button className="modal-close" aria-label="Đóng" onClick={closeModal}>×</button></header>
        <form onSubmit={createClass}><div className="modal-body">
          <div className="form-section"><div className="form-section-title"><span>01</span><div><h3>Thông tin lớp</h3><p>Đặt tên và thêm thông tin cơ bản cho lớp.</p></div></div>
            <div className="form-grid"><label className="field full-field">Tên lớp <em>*</em><input ref={nameRef} required maxLength={100} value={form.name} onChange={(e) => update('name', e.target.value)} placeholder="Ví dụ: Tiếng Anh 7A" /></label>
              <label className="field">Môn học / Khối lớp<input value={form.subjectLevel} onChange={(e) => update('subjectLevel', e.target.value)} placeholder="Ví dụ: Tiếng Anh · Khối 7" /></label>
              <label className="field">Năm học <em>*</em><input required value={form.academicYear} onChange={(e) => update('academicYear', e.target.value)} placeholder="Ví dụ: 2026–2027" /></label>
              <label className="field">Học kỳ <em>*</em><select required value={form.term} onChange={(e) => update('term', e.target.value)}><option value="">Chọn học kỳ</option><option value="Học kỳ 1">Học kỳ 1</option><option value="Học kỳ 2">Học kỳ 2</option><option value="Cả năm">Cả năm</option></select></label>
            </div>
          </div>
          <div className="form-section"><div className="form-section-title"><span>02</span><div><h3>Nộp bài và rubric</h3><p>Chọn thiết lập mặc định cho lớp.</p></div></div>
            <div className="form-grid"><label className="field">Quy tắc nộp bài<select value={form.submissionRule} onChange={(e) => update('submissionRule', e.target.value)}><option value="flexible">Học sinh có thể nộp lại</option><option value="one_attempt">Chỉ nộp một lần</option></select></label><label className="field">Rubric mặc định<select value={form.defaultRubric} onChange={(e) => update('defaultRubric', e.target.value)}><option value="general">Rubric tổng quát</option><option value="knowledge">Kiến thức và hiểu bài</option><option value="skills">Kỹ năng vận dụng</option></select></label></div>
          </div>
          <div className="form-section invite-options"><div className="form-section-title"><span>03</span><div><h3>Mời học sinh</h3><p>Mã lớp và link được tạo sau khi lưu lớp.</p></div></div><div className="invite-tabs"><button type="button" className="selected"><span>⌗</span>Mã lớp</button><button type="button" disabled title="Sắp có">↗ Link mời</button><button type="button" disabled title="Sắp có">▤ CSV / Email</button></div></div>
          {error && <p className="form-error" role="alert">{error}</p>}
        </div><footer className="modal-footer"><button type="button" className="secondary-button" onClick={closeModal}>Hủy</button><button className="primary-button" disabled={busy || !form.name.trim()}>{busy ? 'Đang tạo…' : <><img src={plus} alt="" />Tạo lớp</>}</button></footer></form>
      </section> : <section className="class-modal invite-modal" role="dialog" aria-modal="true" aria-labelledby="invite-title"><button className="modal-close" aria-label="Đóng" onClick={closeModal}>×</button><div className="success-mark"><img src={check} alt="" /></div><div className="modal-brand success-label">ĐÃ TẠO LỚP</div><h2 id="invite-title">{created?.name}</h2><p className="invite-description">Học sinh quét mã QR hoặc nhập mã lớp để tham gia.</p><div className="created-share"><div className="qr-box"><img src={created?.qrCodeDataUri} alt={`Mã QR tham gia lớp ${created?.name}`} /></div><div className="code-box"><span>MÃ LỚP</span><strong>{created?.joinCode}</strong><button onClick={copyCode}><img src={copied ? check : clipboard} alt="" />{copied ? 'Đã sao chép' : 'Sao chép mã'}</button></div></div><button className="primary-button done-button" onClick={closeModal}>Hoàn tất</button></section>}
    </div>}
  </div>
}
