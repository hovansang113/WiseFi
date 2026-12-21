export function Brand({ compact = false }) {
  return (
    <div className={compact ? 'auth-brand auth-brand--compact' : 'auth-brand'}>
      <span className="auth-brand-mark" aria-hidden="true">W</span>
      <span className="auth-brand-name">Wise<span>Fi</span></span>
      {!compact && <span className="auth-brand-tagline">Online testing platform</span>}
    </div>
  )
}

export function AuthLayout({ portal, title, description, children }) {
  return (
    <main className="auth-shell" data-portal={portal.role}>
      <aside className="auth-hero">
        <img className="auth-hero-image" src={portal.image} alt="" fetchPriority="high" />
        <div className="auth-hero-copy">
          <p className="auth-hero-title">
            {portal.headline.map((line) => <span key={line}>{line}</span>)}
          </p>
          <p className="auth-hero-description">{portal.summary}</p>
        </div>
      </aside>

      <section className="auth-panel" aria-labelledby="auth-title">
        <div className="auth-panel-content">
          <Brand />
          <header className="auth-heading">
            <span className="auth-portal-label">{portal.label}</span>
            <h1 id="auth-title">{title}</h1>
            <p>{description}</p>
          </header>
          {children}
        </div>
      </section>
    </main>
  )
}
