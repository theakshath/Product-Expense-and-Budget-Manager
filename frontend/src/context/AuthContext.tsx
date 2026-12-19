import React, { createContext, useContext, useEffect, useRef, useState } from 'react';
import {
  createUserWithEmailAndPassword,
  onAuthStateChanged,
  reload,
  sendEmailVerification,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signInWithPopup,
  signOut,
  updateProfile,
  type User as FirebaseUser,
} from 'firebase/auth';
import { apiRequest, apiUrl, setAccessToken, setTokenProvider, setUnauthorizedHandler } from '../api/client';
import { clearAllCache, fetchWithCache, setCacheUser } from '../api/dataCache';
import {
  firebaseAuth,
  formatFirebaseError,
  googleProvider,
  isFirebaseConfigured,
} from '../lib/firebase';
import type { AppSettings, AuthResponse, UserProfile } from '../types';

interface AuthContextValue {
  user: UserProfile | null;
  settings: AppSettings;
  loading: boolean;
  emailVerified: boolean;
  isFirebaseSession: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (fullName: string, email: string, password: string) => Promise<void>;
  loginWithGoogle: () => Promise<void>;
  sendPasswordReset: (email: string) => Promise<string>;
  sendVerificationEmail: () => Promise<void>;
  reloadVerificationStatus: () => Promise<boolean>;
  logout: () => Promise<void>;
  completeOAuthSession: () => Promise<void>;
  refreshSettings: () => Promise<void>;
  formatMoney: (amount: number) => string;
}

const DEFAULT_SETTINGS: AppSettings = {
  currencyCode: 'INR',
  currencySymbol: '₹',
  theme: 'Dark',
  dateFormat: 'dd/MM/yyyy',
  userName: 'User',
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [settings, setSettings] = useState<AppSettings>(DEFAULT_SETTINGS);
  const [loading, setLoading] = useState(true);
  const [firebaseUser, setFirebaseUser] = useState<FirebaseUser | null>(null);
  const [emailVerified, setEmailVerified] = useState(true);
  const authActionInFlightRef = useRef(false);
  const syncInFlightRef = useRef<Promise<void> | null>(null);

  const applyTheme = (s: AppSettings) => {
    document.documentElement.setAttribute('data-theme', s.theme || 'Dark');
  };

  const refreshSettings = async () => {
    const s = await apiRequest<AppSettings>('/api/settings');
    setSettings(s);
    applyTheme(s);
  };

  const syncBackendSession = async (fbUser: FirebaseUser) => {
    if (syncInFlightRef.current) {
      return syncInFlightRef.current;
    }
    const run = (async () => {
      setTokenProvider((forceRefresh = false) => fbUser.getIdToken(forceRefresh));
      const token = await fbUser.getIdToken();
      setAccessToken(token);
      // Provision/load user first so user_settings is guaranteed committed before /api/settings runs
      const profile = await apiRequest<UserProfile>('/api/auth/me');
      setCacheUser(profile.id);
      setUser(profile);
      setFirebaseUser(fbUser);
      setEmailVerified(fbUser.emailVerified);
      setLoading(false);
      // Load settings and prefetch dashboard in parallel once user exists
      const [settingsRes] = await Promise.allSettled([
        apiRequest<AppSettings>('/api/settings'),
        fetchWithCache('dashboard', '/api/dashboard'),
      ]);
      if (settingsRes.status === 'fulfilled') {
        setSettings(settingsRes.value);
        applyTheme(settingsRes.value);
      }
    })().finally(() => {
      syncInFlightRef.current = null;
    });
    syncInFlightRef.current = run;
    return run;
  };

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearAllCache();
      setUser(null);
      setFirebaseUser(null);
      setAccessToken(null);
      setTokenProvider(null);
    });

    if (isFirebaseConfigured && firebaseAuth) {
      const unsubscribe = onAuthStateChanged(firebaseAuth, async (fbUser) => {
        if (authActionInFlightRef.current) {
          return;
        }
        if (fbUser) {
          try {
            await syncBackendSession(fbUser);
          } catch {
            setUser(null);
            setFirebaseUser(null);
            setAccessToken(null);
            setTokenProvider(null);
          } finally {
            setLoading(false);
          }
        } else {
          // Only probe legacy refresh cookie if a legacy session was previously established
          setTokenProvider(null);
          const hasLegacySession = localStorage.getItem('em_legacy_session') === '1';
          if (hasLegacySession) {
            try {
              const res = await fetch(apiUrl('/api/auth/refresh'), { method: 'POST', credentials: 'include' });
              if (res.ok) {
                const data: AuthResponse = await res.json();
                setAccessToken(data.accessToken);
                setCacheUser(data.user.id);
                setUser(data.user);
                setEmailVerified(true);
                await refreshSettings();
              } else {
                localStorage.removeItem('em_legacy_session');
                clearAllCache();
                setUser(null);
                setAccessToken(null);
              }
            } catch {
              clearAllCache();
              setUser(null);
              setAccessToken(null);
            } finally {
              setFirebaseUser(null);
              setLoading(false);
            }
          } else {
            clearAllCache();
            setUser(null);
            setAccessToken(null);
            setFirebaseUser(null);
            setLoading(false);
          }
        }
      });
      return () => unsubscribe();
    }

    (async () => {
      try {
        const res = await fetch(apiUrl('/api/auth/refresh'), { method: 'POST', credentials: 'include' });
        if (res.ok) {
          const data: AuthResponse = await res.json();
          setAccessToken(data.accessToken);
          setUser(data.user);
          await refreshSettings();
        }
      } catch {
        // Not logged in
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  const login = async (email: string, password: string) => {
    if (isFirebaseConfigured && firebaseAuth) {
      try {
        const cred = await signInWithEmailAndPassword(firebaseAuth, email.trim(), password);
        await syncBackendSession(cred.user);
        return;
      } catch (err) {
        throw new Error(formatFirebaseError(err, 'Login failed.'));
      }
    }

    const data = await apiRequest<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
    localStorage.setItem('em_legacy_session', '1');
    setAccessToken(data.accessToken);
    setCacheUser(data.user.id);
    setUser(data.user);
    await refreshSettings();
  };

  const register = async (fullName: string, email: string, password: string) => {
    if (isFirebaseConfigured && firebaseAuth) {
      authActionInFlightRef.current = true;
      try {
        const cred = await createUserWithEmailAndPassword(firebaseAuth, email.trim(), password);
        if (fullName.trim()) {
          await updateProfile(cred.user, { displayName: fullName.trim() });
          await cred.user.getIdToken(true);
        }
        await sendEmailVerification(cred.user);
        await syncBackendSession(cred.user);
        return;
      } catch (err) {
        throw new Error(formatFirebaseError(err, 'Registration failed.'));
      } finally {
        authActionInFlightRef.current = false;
      }
    }

    const data = await apiRequest<AuthResponse>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({ fullName, email, password }),
    });
    localStorage.setItem('em_legacy_session', '1');
    setAccessToken(data.accessToken);
    setCacheUser(data.user.id);
    setUser(data.user);
    await refreshSettings();
  };

  const loginWithGoogle = async () => {
    if (isFirebaseConfigured && firebaseAuth && googleProvider) {
      try {
        const cred = await signInWithPopup(firebaseAuth, googleProvider);
        await syncBackendSession(cred.user);
        return;
      } catch (err) {
        throw new Error(formatFirebaseError(err, 'Google sign-in failed.'));
      }
    }
    window.location.href = '/api/auth/oauth2/authorization/google';
  };

  const sendPasswordReset = async (email: string): Promise<string> => {
    if (isFirebaseConfigured && firebaseAuth) {
      try {
        await sendPasswordResetEmail(firebaseAuth, email.trim());
        return 'If an account with that email exists, a password reset link has been sent.';
      } catch (err) {
        throw new Error(formatFirebaseError(err, 'Could not send password reset email.'));
      }
    }

    const res = await apiRequest<{ message: string }>('/api/auth/forgot-password', {
      method: 'POST',
      body: JSON.stringify({ email }),
    });
    return res.message;
  };

  const sendVerificationEmail = async () => {
    if (!firebaseUser) {
      throw new Error('No active Firebase session.');
    }
    try {
      await sendEmailVerification(firebaseUser);
    } catch (err) {
      throw new Error(formatFirebaseError(err, 'Could not send verification email.'));
    }
  };

  const reloadVerificationStatus = async (): Promise<boolean> => {
    if (!firebaseUser) return true;
    await reload(firebaseUser);
    const verified = Boolean(firebaseAuth?.currentUser?.emailVerified);
    setEmailVerified(verified);
    return verified;
  };

  const logout = async () => {
    const hadLegacy = localStorage.getItem('em_legacy_session') === '1';
    localStorage.removeItem('em_legacy_session');
    try {
      if (isFirebaseConfigured && firebaseAuth && firebaseAuth.currentUser) {
        await signOut(firebaseAuth);
      }
      if (hadLegacy) {
        await apiRequest<void>('/api/auth/logout', { method: 'POST' });
      }
    } catch {
      // Ignore backend logout errors when clearing client state
    } finally {
      clearAllCache();
      setTokenProvider(null);
      setAccessToken(null);
      setFirebaseUser(null);
      setUser(null);
    }
  };

  const completeOAuthSession = async () => {
    const res = await fetch(apiUrl('/api/auth/refresh'), { method: 'POST', credentials: 'include' });
    if (!res.ok) {
      throw new Error('Could not establish Google sign-in session.');
    }
    const data: AuthResponse = await res.json();
    localStorage.setItem('em_legacy_session', '1');
    setAccessToken(data.accessToken);
    setCacheUser(data.user.id);
    setUser(data.user);
    await refreshSettings();
  };

  const formatMoney = (amount: number) => {
    const sign = amount < 0 ? '-' : '';
    const formatted = Math.abs(amount).toLocaleString('en-US', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    });
    return `${sign}${settings.currencySymbol} ${formatted}`;
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        settings,
        loading,
        emailVerified,
        isFirebaseSession: Boolean(firebaseUser),
        login,
        register,
        loginWithGoogle,
        sendPasswordReset,
        sendVerificationEmail,
        reloadVerificationStatus,
        logout,
        completeOAuthSession,
        refreshSettings,
        formatMoney,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
