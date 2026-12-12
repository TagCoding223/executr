import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';

const BACKEND_BASE_URL = import.meta.env.VITE_BACKEND_BASE_URL || 'http://localhost:8080/';
const CACHE_KEY = 'executr_streak_cache_v1';

const getBaseUrl = () =>
  BACKEND_BASE_URL.endsWith('/') ? BACKEND_BASE_URL : `${BACKEND_BASE_URL}/`;

const readCachedStreak = (token) => {
  if (!token) return null;
  try {
    const raw = sessionStorage.getItem(CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (parsed.token === token && typeof parsed.streak === 'number') {
      return {
        streak: parsed.streak,
        active: Boolean(parsed.active),
        lastAttemptAt: parsed.lastAttemptAt ?? null
      };
    }
  } catch {
    // Ignore storage parse errors
  }
  return null;
};

const writeCachedStreak = (token, data) => {
  if (!token) return;
  try {
    sessionStorage.setItem(
      CACHE_KEY,
      JSON.stringify({
        token,
        streak: data.streak ?? 0,
        active: Boolean(data.active),
        lastAttemptAt: data.lastAttemptAt ?? null
      })
    );
  } catch {
    // Ignore storage quota errors
  }
};

export const clearStreakCache = () => {
  try {
    sessionStorage.removeItem(CACHE_KEY);
  } catch {
    // Ignore storage errors
  }
};

const StreakContext = createContext({
  streak: 0,
  active: false,
  lastAttemptAt: null,
  isLoadingStreak: false,
  refreshStreak: async () => {},
  resetStreak: () => {}
});

export const StreakProvider = ({ children }) => {
  const initialToken = localStorage.getItem('token');
  const cached = readCachedStreak(initialToken);

  const [streak, setStreak] = useState(cached ? cached.streak : 0);
  const [active, setActive] = useState(cached ? cached.active : false);
  const [lastAttemptAt, setLastAttemptAt] = useState(cached ? cached.lastAttemptAt : null);
  const [isLoadingStreak, setIsLoadingStreak] = useState(false);

  const fetchStreak = useCallback(async (forceRefresh = false) => {
    const token = localStorage.getItem('token');
    if (!token) {
      clearStreakCache();
      setStreak(0);
      setActive(false);
      setLastAttemptAt(null);
      return;
    }

    if (!forceRefresh) {
      const existingCache = readCachedStreak(token);
      if (existingCache) {
        setStreak(existingCache.streak);
        setActive(existingCache.active);
        setLastAttemptAt(existingCache.lastAttemptAt);
        return;
      }
    }

    setIsLoadingStreak(true);
    try {
      const res = await fetch(`${getBaseUrl()}api/user/streak`, {
        headers: { Authorization: `Bearer ${token}` }
      });
      if (res.ok) {
        const data = await res.json();
        const nextStreak = typeof data.streak === 'number' ? data.streak : 0;
        const nextActive = Boolean(data.active);
        const nextLastAttempt = data.lastAttemptAt ?? null;

        setStreak(nextStreak);
        setActive(nextActive);
        setLastAttemptAt(nextLastAttempt);
        writeCachedStreak(token, {
          streak: nextStreak,
          active: nextActive,
          lastAttemptAt: nextLastAttempt
        });
      }
    } catch (err) {
      console.error('Failed to fetch user streak:', err);
    } finally {
      setIsLoadingStreak(false);
    }
  }, []);

  const resetStreak = useCallback(() => {
    clearStreakCache();
    setStreak(0);
    setActive(false);
    setLastAttemptAt(null);
  }, []);

  useEffect(() => {
    fetchStreak(false);
  }, [fetchStreak]);

  return (
    <StreakContext.Provider
      value={{
        streak,
        active,
        lastAttemptAt,
        isLoadingStreak,
        refreshStreak: () => fetchStreak(true),
        resetStreak
      }}
    >
      {children}
    </StreakContext.Provider>
  );
};

export const useStreak = () => useContext(StreakContext);