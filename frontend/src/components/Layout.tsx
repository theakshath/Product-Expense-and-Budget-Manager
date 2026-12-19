import { useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import {
  BarChart3, BellRing, Calendar, Info, LayoutDashboard, LogOut,
  PlusCircle, Repeat, Settings, Tags, Target, ArrowLeftRight, Wallet
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';

const NAV_ITEMS = [
  { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/add-transaction', label: 'Add Transaction', icon: PlusCircle },
  { to: '/transactions', label: 'Transactions', icon: ArrowLeftRight },
  { to: '/budgets', label: 'Manage Budgets', icon: Wallet },
  { to: '/goals', label: 'Savings Goals', icon: Target },
  { to: '/recurring', label: 'Recurring', icon: Repeat },
  { to: '/bills', label: 'Bill Reminders', icon: BellRing },
  { to: '/reports', label: 'Reports & Analytics', icon: BarChart3 },
  { to: '/calendar', label: 'Calendar', icon: Calendar },
  { to: '/categories', label: 'Categories', icon: Tags },
  { to: '/settings', label: 'Settings', icon: Settings },
  { to: '/about', label: 'About', icon: Info, hidden: true },
];

export function Layout() {
  const {
    user,
    settings,
    logout,
    emailVerified,
    isFirebaseSession,
    sendVerificationEmail,
    reloadVerificationStatus,
  } = useAuth();
  const [verifyNotice, setVerifyNotice] = useState('');
  const [verifyBusy, setVerifyBusy] = useState(false);
  const todayStr = new Date().toLocaleDateString('en-US', {
    weekday: 'short', month: 'short', day: 'numeric', year: 'numeric'
  });

  const handleResendVerification = async () => {
    setVerifyBusy(true);
    setVerifyNotice('');
    try {
      await sendVerificationEmail();
      setVerifyNotice('Verification email sent. Please check your inbox.');
    } catch (err) {
      setVerifyNotice(err instanceof Error ? err.message : 'Failed to send verification email.');
    } finally {
      setVerifyBusy(false);
    }
  };

  const handleCheckVerification = async () => {
    setVerifyBusy(true);
    setVerifyNotice('');
    try {
      const verified = await reloadVerificationStatus();
      setVerifyNotice(verified ? 'Email verified!' : 'Email is not verified yet.');
    } catch {
      setVerifyNotice('Could not refresh verification status.');
    } finally {
      setVerifyBusy(false);
    }
  };

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">{settings.currencySymbol || '₹'}</div>
          <div>
            <div style={{ fontWeight: 700, fontSize: 15 }}>ExpenseManager</div>
            {false && <div style={{ fontSize: 12, color: '#94a3b8' }}>Web Edition</div>}
          </div>
        </div>

        <nav className="nav-list">
          {NAV_ITEMS.filter(item => !item.hidden).map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) => `nav-item${isActive ? ' active' : ''}`}
            >
              <Icon size={17} />
              <span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div style={{ borderTop: '1px solid rgba(148,163,184,0.14)', paddingTop: 12 }}>
          <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 2 }}>{user?.fullName}</div>
          <div style={{ fontSize: 12, color: '#94a3b8', marginBottom: 10 }}>{user?.email}</div>
          <button className="nav-item" onClick={() => void logout()}>
            <LogOut size={16} />
            <span>Sign Out</span>
          </button>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div>
            <div style={{ fontSize: 18, fontWeight: 700 }}>Welcome, {settings.userName || user?.fullName}</div>
            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
              Personal Expense &amp; Budget Manager
            </div>
          </div>
          <div className="badge badge-slate">{todayStr}</div>
        </header>
        <section className="view-container">
          {isFirebaseSession && !emailVerified && (
            <div
              className="card"
              style={{
                marginBottom: 16,
                padding: '12px 16px',
                display: 'flex',
                flexWrap: 'wrap',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: 12,
                borderLeft: '4px solid #f59e0b',
              }}
            >
              <div style={{ fontSize: 13 }}>
                <strong>Verify your email:</strong> Please verify <span>{user?.email}</span> to secure your account.
                {verifyNotice && <span style={{ marginLeft: 10, color: 'var(--text-muted)' }}>{verifyNotice}</span>}
              </div>
              <div style={{ display: 'flex', gap: 8 }}>
                <button className="btn btn-ghost" type="button" disabled={verifyBusy} onClick={() => void handleResendVerification()}>
                  Resend Email
                </button>
                <button className="btn btn-primary" type="button" disabled={verifyBusy} onClick={() => void handleCheckVerification()}>
                  I&apos;ve Verified
                </button>
              </div>
            </div>
          )}
          <Outlet />
        </section>
      </main>
    </div>
  );
}
