import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, refreshSession, request, setAccessToken, setSessionExpiredHandler } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    setSessionExpiredHandler(() => setUser(null));
    refreshSession()
      .then((s) => setUser(s.user))
      .catch(() => setUser(null))
      .finally(() => setReady(true));
  }, []);

  const login = useCallback(async (email, password) => {
    const s = await request('/auth/login', { method: 'POST', body: { email, password } });
    setAccessToken(s.accessToken);
    setUser(s.user);
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.post('/auth/logout');
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  }, []);

  const updateUser = useCallback((changes) => setUser((u) => ({ ...u, ...changes })), []);

  const value = useMemo(() => ({
    user, ready, login, logout, updateUser,
    isAdmin: user?.role === 'ADMIN',
    canModerate: user?.role === 'ADMIN' || user?.role === 'MODERATOR',
  }), [user, ready, login, logout, updateUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
