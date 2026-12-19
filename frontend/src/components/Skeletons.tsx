export function PageSkeleton() {
  return (
    <>
      <div className="card">
        <div className="skeleton" style={{ height: 22, width: '32%', marginBottom: 14 }} />
        <div className="form-grid">
          <div className="skeleton" style={{ height: 40 }} />
          <div className="skeleton" style={{ height: 40 }} />
          <div className="skeleton" style={{ height: 40 }} />
        </div>
      </div>
      <div className="card">
        <div className="skeleton" style={{ height: 18, width: '24%', marginBottom: 14 }} />
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div className="skeleton" style={{ height: 32 }} />
          <div className="skeleton" style={{ height: 32 }} />
          <div className="skeleton" style={{ height: 32 }} />
          <div className="skeleton" style={{ height: 32 }} />
        </div>
      </div>
    </>
  );
}

export function DashboardSkeleton() {
  return (
    <>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
        <div style={{ width: '40%' }}>
          <div className="skeleton" style={{ height: 20, width: '55%', marginBottom: 8 }} />
          <div className="skeleton" style={{ height: 14, width: '85%' }} />
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <div className="skeleton" style={{ height: 36, width: 112 }} />
          <div className="skeleton" style={{ height: 36, width: 118 }} />
        </div>
      </div>

      <div className="grid-4">
        {[0, 1, 2, 3].map(i => (
          <div className="card" key={i}>
            <div className="skeleton" style={{ height: 12, width: '50%', marginBottom: 10 }} />
            <div className="skeleton" style={{ height: 28, width: '75%' }} />
          </div>
        ))}
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="skeleton" style={{ height: 20, width: '45%', marginBottom: 16 }} />
          <div className="skeleton" style={{ height: 220 }} />
        </div>
        <div className="card">
          <div className="skeleton" style={{ height: 20, width: '45%', marginBottom: 16 }} />
          <div className="skeleton" style={{ height: 220 }} />
        </div>
      </div>
    </>
  );
}

export function AuthLoadingSkeleton() {
  return (
    <div className="auth-page">
      <div className="card auth-card">
        <div className="skeleton" style={{ height: 24, width: '60%', marginBottom: 12 }} />
        <div className="skeleton" style={{ height: 14, width: '85%', marginBottom: 20 }} />
        <div className="skeleton" style={{ height: 40, marginBottom: 12 }} />
        <div className="skeleton" style={{ height: 40, marginBottom: 12 }} />
        <div className="skeleton" style={{ height: 42 }} />
      </div>
    </div>
  );
}
