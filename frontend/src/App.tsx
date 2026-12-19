import React, { Suspense, lazy } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { Layout } from './components/Layout';
import { AuthLoadingSkeleton, DashboardSkeleton, PageSkeleton } from './components/Skeletons';
import { ForgotPasswordPage, LoginPage, OAuthCallbackPage, RegisterPage, ResetPasswordPage } from './pages/AuthPages';

const DashboardPage = lazy(() => import('./pages/DashboardPage').then(m => ({ default: m.DashboardPage })));
const AddTransactionPage = lazy(() => import('./pages/AddTransactionPage').then(m => ({ default: m.AddTransactionPage })));
const TransactionsPage = lazy(() => import('./pages/TransactionsPage').then(m => ({ default: m.TransactionsPage })));
const BudgetsPage = lazy(() => import('./pages/BudgetsPage').then(m => ({ default: m.BudgetsPage })));
const GoalsPage = lazy(() => import('./pages/PlanningPages').then(m => ({ default: m.GoalsPage })));
const RecurringPage = lazy(() => import('./pages/PlanningPages').then(m => ({ default: m.RecurringPage })));
const BillsPage = lazy(() => import('./pages/PlanningPages').then(m => ({ default: m.BillsPage })));
const ReportsPage = lazy(() => import('./pages/AnalyticsPages').then(m => ({ default: m.ReportsPage })));
const CalendarPage = lazy(() => import('./pages/AnalyticsPages').then(m => ({ default: m.CalendarPage })));
const CategoriesPage = lazy(() => import('./pages/AnalyticsPages').then(m => ({ default: m.CategoriesPage })));
const SettingsPage = lazy(() => import('./pages/AnalyticsPages').then(m => ({ default: m.SettingsPage })));
const AboutPage = lazy(() => import('./pages/AnalyticsPages').then(m => ({ default: m.AboutPage })));

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const { user, loading } = useAuth();
  if (loading) return <AuthLoadingSkeleton />;
  if (!user) return <Navigate to="/login" replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/oauth/callback" element={<OAuthCallbackPage />} />

          <Route element={<ProtectedRoute><Layout /></ProtectedRoute>}>
            <Route
              path="/dashboard"
              element={
                <Suspense fallback={<DashboardSkeleton />}>
                  <DashboardPage />
                </Suspense>
              }
            />
            <Route path="/add-transaction" element={<Suspense fallback={<PageSkeleton />}><AddTransactionPage /></Suspense>} />
            <Route path="/transactions" element={<Suspense fallback={<PageSkeleton />}><TransactionsPage /></Suspense>} />
            <Route path="/budgets" element={<Suspense fallback={<PageSkeleton />}><BudgetsPage /></Suspense>} />
            <Route path="/goals" element={<Suspense fallback={<PageSkeleton />}><GoalsPage /></Suspense>} />
            <Route path="/recurring" element={<Suspense fallback={<PageSkeleton />}><RecurringPage /></Suspense>} />
            <Route path="/bills" element={<Suspense fallback={<PageSkeleton />}><BillsPage /></Suspense>} />
            <Route path="/reports" element={<Suspense fallback={<PageSkeleton />}><ReportsPage /></Suspense>} />
            <Route path="/calendar" element={<Suspense fallback={<PageSkeleton />}><CalendarPage /></Suspense>} />
            <Route path="/categories" element={<Suspense fallback={<PageSkeleton />}><CategoriesPage /></Suspense>} />
            <Route path="/settings" element={<Suspense fallback={<PageSkeleton />}><SettingsPage /></Suspense>} />
            <Route path="/about" element={false ? <Suspense fallback={<PageSkeleton />}><AboutPage /></Suspense> : <Navigate to="/dashboard" replace />} />
          </Route>

          <Route path="*" element={<Navigate to="/dashboard" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
