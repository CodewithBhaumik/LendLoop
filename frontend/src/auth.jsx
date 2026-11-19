import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { get, token } from './api.js';

/** Signed-in user, reference data (/api/meta) and sign-in/out helpers for the whole app. */
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [me, setMe] = useState(null);
  const [meta, setMeta] = useState(null);
  const [ready, setReady] = useState(false);

  const refreshMe = useCallback(async () => {
    if (!token.get()) {
      setMe(null);
      return null;
    }
    try {
      const user = await get('/api/auth/me');
      setMe(user);
      return user;
    } catch {
      token.clear();
      setMe(null);
      return null;
    }
  }, []);

  useEffect(() => {
    Promise.all([get('/api/meta').then(setMeta).catch(() => setMeta(null)), refreshMe()]).finally(() => setReady(true));
    const onSignedOut = () => setMe(null);
    window.addEventListener('lendloop:signed-out', onSignedOut);
    return () => window.removeEventListener('lendloop:signed-out', onSignedOut);
  }, [refreshMe]);

  const signIn = (auth) => {
    token.set(auth.token);
    setMe(auth.user);
  };

  const signOut = () => {
    token.clear();
    setMe(null);
  };

  return (
    <AuthContext.Provider value={{ me, setMe, meta, ready, signIn, signOut, refreshMe }}>{children}</AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
