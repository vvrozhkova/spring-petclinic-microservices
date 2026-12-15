import { reactive } from 'vue';

import { request, requireArray, requireObject } from '../api/client.js';

const FEED_URL = '/api/notification/notifications';
const UNREAD_URL = '/api/notification/notifications/unread-count';
const READ_URL = '/api/notification/notifications/read';

export const notificationState = reactive({
    items: [],
    unreadCount: 0,
    loaded: false,
    loading: false,
    markingRead: false,
    failed: false
});

let feedController = null;
let unreadController = null;
const refreshListeners = new Set();
const pendingReadIds = new Set();

function normalizeCount(value) {
    const count = Number(value);
    return Number.isFinite(count) && count > 0 ? Math.floor(count) : 0;
}

function notifyRefresh(result) {
    for (const listener of refreshListeners) {
        try {
            listener(result);
        } catch {
            // A listener failure must not break notifications loading.
        }
    }
}

export function subscribeNotificationRefresh(listener) {
    refreshListeners.add(listener);
    return () => refreshListeners.delete(listener);
}

export async function refreshNotifications() {
    feedController?.abort();
    const controller = new AbortController();
    feedController = controller;
    notificationState.loading = true;

    try {
        const feed = requireObject(
            await request(FEED_URL, { signal: controller.signal }),
            'Notifications could not be loaded.');
        if (feedController !== controller) {
            return null;
        }

        const items = requireArray(feed.items, 'Notifications could not be loaded.')
            .filter((item) => item && typeof item === 'object')
            .map((item) => ({ ...item, read: item.read === true }));
        const previousIds = new Set(notificationState.items.map((item) => item.id));
        const hasLoaded = notificationState.loaded;
        const newItems = hasLoaded
            ? items.filter((item) => item.id && !previousIds.has(item.id))
            : [];

        notificationState.items = items;
        notificationState.unreadCount = normalizeCount(feed.unreadCount);
        notificationState.loaded = true;
        notificationState.failed = false;

        const result = { newItems };
        notifyRefresh(result);
        return result;
    } catch {
        if (!controller.signal.aborted && feedController === controller) {
            notificationState.failed = true;
        }
        return null;
    } finally {
        if (feedController === controller) {
            feedController = null;
            notificationState.loading = false;
        }
    }
}

export async function pollUnreadNotifications() {
    if (pendingReadIds.size) {
        return null;
    }
    unreadController?.abort();
    const controller = new AbortController();
    unreadController = controller;

    try {
        const payload = requireObject(
            await request(UNREAD_URL, { signal: controller.signal }),
            'Unread notifications could not be loaded.');
        if (unreadController !== controller) {
            return null;
        }

        const unreadCount = normalizeCount(payload.unreadCount);
        if (!notificationState.loaded || unreadCount !== notificationState.unreadCount) {
            return await refreshNotifications();
        }
        return null;
    } catch {
        return null;
    } finally {
        if (unreadController === controller) {
            unreadController = null;
        }
    }
}

export async function markNotificationRead(notificationId) {
    if (!notificationId || pendingReadIds.has(notificationId)) {
        return true;
    }
    const item = notificationState.items.find((entry) => entry.id === notificationId);
    if (!item || item.read === true) {
        return true;
    }

    pendingReadIds.add(notificationId);
    item.read = true;
    const wasCounted = notificationState.unreadCount > 0;
    if (wasCounted) {
        notificationState.unreadCount = Math.max(0, notificationState.unreadCount - 1);
    }
    try {
        await request(`${FEED_URL}/${encodeURIComponent(notificationId)}/read`, { method: 'POST' });
        return true;
    } catch {
        const current = notificationState.items.find((entry) => entry.id === notificationId);
        if (current) {
            current.read = false;
        }
        if (wasCounted) {
            notificationState.unreadCount += 1;
        }
        return false;
    } finally {
        pendingReadIds.delete(notificationId);
    }
}

export async function markAllNotificationsRead() {
    if (notificationState.markingRead || notificationState.unreadCount === 0) {
        return true;
    }

    notificationState.markingRead = true;
    try {
        await request(READ_URL, { method: 'POST' });
        for (const item of notificationState.items) {
            item.read = true;
        }
        notificationState.unreadCount = 0;
        return true;
    } catch {
        return false;
    } finally {
        notificationState.markingRead = false;
    }
}
