import { reactive } from 'vue';

export const AUTH_STORAGE_KEY = 'petclinic.auth';

function readStoredSession() {
    try {
        const raw = window.localStorage.getItem(AUTH_STORAGE_KEY);
        if (!raw) {
            return null;
        }
        const parsed = JSON.parse(raw);
        if (!parsed || typeof parsed.token !== 'string' || !parsed.token
            || !parsed.user || typeof parsed.user !== 'object'
            || typeof parsed.user.username !== 'string'
            || (parsed.user.role !== 'ADMIN' && parsed.user.role !== 'VET')) {
            return null;
        }
        return parsed;
    } catch {
        return null;
    }
}

const stored = readStoredSession();

export const authState = reactive({
    token: stored?.token || '',
    user: stored?.user || null
});

export function setSession(token, user) {
    if (!token || !user || !user.username || (user.role !== 'ADMIN' && user.role !== 'VET')) {
        throw new Error('Invalid authentication response.');
    }
    const normalizedUser = {
        username: user.username,
        role: user.role,
        vetId: user.vetId ?? null,
        firstName: user.firstName || '',
        lastName: user.lastName || ''
    };
    authState.token = token;
    authState.user = normalizedUser;
    try {
        window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify({ token, user: normalizedUser }));
    } catch {
        // Storage can be unavailable in private modes; the in-memory session remains valid.
    }
}

export function clearSession() {
    authState.token = '';
    authState.user = null;
    try {
        window.localStorage.removeItem(AUTH_STORAGE_KEY);
    } catch {
        // Ignore storage failures while clearing the in-memory session.
    }
}

export function isAdmin() {
    return authState.user?.role === 'ADMIN';
}

export function isVet() {
    return authState.user?.role === 'VET';
}

export function isAuthenticated() {
    return Boolean(authState.token && authState.user);
}

export function userDisplayName() {
    const user = authState.user;
    if (!user) {
        return '';
    }
    const fullName = [user.firstName, user.lastName].filter(Boolean).join(' ').trim();
    return fullName || user.username;
}

export function roleLabel() {
    if (authState.user?.role === 'ADMIN') {
        return 'Administrator';
    }
    if (authState.user?.role === 'VET') {
        return 'Veterinarian';
    }
    return '';
}
