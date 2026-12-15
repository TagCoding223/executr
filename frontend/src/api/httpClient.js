const BACKEND_BASE_URL = import.meta.env.VITE_BACKEND_BASE_URL || 'http://localhost:8080/';
const DEVICE_ID_KEY = 'executr_device_id';
const ACCESS_TOKEN_KEY = 'accessToken';

const getBaseUrl = () =>
    BACKEND_BASE_URL.endsWith('/') ? BACKEND_BASE_URL : `${BACKEND_BASE_URL}/`;

export const getDeviceId = () => {
    try {
        let deviceId = localStorage.getItem(DEVICE_ID_KEY);
        if (!deviceId) {
            deviceId =
                typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
                    ? crypto.randomUUID()
                    : `${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
            localStorage.setItem(DEVICE_ID_KEY, deviceId);
        }
        return deviceId;
    } catch {
        return 'fallback-device';
    }
};

export const getAccessToken = () => {
    try {
        return localStorage.getItem(ACCESS_TOKEN_KEY);
    } catch {
        return null;
    }
};

export const setAccessToken = (token) => {
    try {
        if (token) {
            localStorage.setItem(ACCESS_TOKEN_KEY, token);
        } else {
            localStorage.removeItem(ACCESS_TOKEN_KEY);
        }
    } catch(error) {
        console.error('Storage error:', error);
    }
};

export const clearAuthSession = () => {
    setAccessToken(null);
    try {
        localStorage.removeItem('token');
        sessionStorage.removeItem('executr_streak_cache_v1');
    } catch(error) {
        console.error('Storage error:', error);
    }
};

let refreshPromise = null;

const refreshAccessToken = async () => {
    if (refreshPromise) {
        return refreshPromise;
    }

    refreshPromise = (async () => {
        try {
            const res = await fetch(`${getBaseUrl()}api/auth/refresh`, {
                method: 'POST',
                credentials: 'include',
                headers: {
                    'Content-Type': 'application/json',
                    'X-Device-Id': getDeviceId()
                },
                body: JSON.stringify({ deviceId: getDeviceId() })
            });

            if (!res.ok) {
                return null;
            }

            const data = await res.json();
            const nextToken = data?.accessToken || data?.token || null;
            if (nextToken) {
                setAccessToken(nextToken);
            }
            return nextToken;
        } catch {
            return null;
        } finally {
            refreshPromise = null;
        }
    })();

    return refreshPromise;
};

/**
 * Fetch wrapper that adds X-Device-Id, optional Bearer token,
 * and automatically refreshes & retries once on 401 for authenticated sessions.
 */
export const Fetch = async (pathOrUrl, options = {}, { allowRefresh = true, redirectOnAuthFail = true } = {}) => {
    const url = pathOrUrl.startsWith(BACKEND_BASE_URL.substring(0, 5))
        ? pathOrUrl
        : `${getBaseUrl()}${pathOrUrl.replace(/^\/+/, '')}`;

    const hadToken = Boolean(getAccessToken());

    const buildRequestInit = (tokenOverride = null) => {
        const headers = new Headers(options.headers || {});
        headers.set('X-Device-Id', getDeviceId());

        const activeToken = tokenOverride ?? getAccessToken();
        if (activeToken && !headers.has('Authorization')) {
            headers.set('Authorization', `Bearer ${activeToken}`);
        }

        if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
            headers.set('Content-Type', 'application/json');
        }

        return {
            ...options,
            headers,
            credentials: options.credentials ?? 'include'
        };
    };

    let response = await fetch(url, buildRequestInit());

    if (response.status === 401 && allowRefresh && hadToken && !options._retried) {
        const newToken = await refreshAccessToken();
        if (newToken) {
            response = await fetch(
                url,
                buildRequestInit(newToken)
            );
        } else {
            clearAuthSession();
            if (redirectOnAuthFail && window.location.pathname !== '/auth') {
                window.location.href = '/auth';
            }
        }
    }

    return response;
};

export const logoutRequest = async () => {
    try {
        const res = await fetch(`${getBaseUrl()}api/auth/logout`, {
            method: 'POST',
            credentials: 'include',
            headers: {
                'Content-Type': 'application/json',
                'X-Device-Id': getDeviceId()
            }
        });

         // Check if the backend responded with a 2xx success status
        if (res.ok) {
            return true; 
        } else {
            console.error(`Backend logout failed with status: ${res.status}`);
            return false;
        }
    } catch (error) {
        console.error(`Network error:`, error);
        return false; // Return false if the network request itself failed
    } finally {
        // This will still run before the function completely exits
        clearAuthSession();
    }
};