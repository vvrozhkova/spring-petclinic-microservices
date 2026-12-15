import { computed, onMounted, onUnmounted, ref } from 'vue';
import { useRouter } from 'vue-router';

import {
    markAllNotificationsRead,
    markNotificationRead,
    notificationState,
    pollUnreadNotifications,
    refreshNotifications,
    subscribeNotificationRefresh
} from '../state/notifications.js';

const POLL_INTERVAL_MS = 5000;
const TOAST_TIMEOUT_MS = 6000;
const MAX_TOASTS = 3;

const TYPE_PRESENTATION = {
    OWNER_CREATED: { icon: 'fa-user-plus', tone: 'green' },
    PET_CREATED: { icon: 'fa-paw', tone: 'green' },
    VISIT_CREATED: { icon: 'fa-stethoscope', tone: 'brown' },
    APPOINTMENT_BOOKED: { icon: 'fa-calendar-check-o', tone: 'green' },
    APPOINTMENT_CANCELLED: { icon: 'fa-calendar-times-o', tone: 'grey' },
    APPOINTMENT_REMINDER: { icon: 'fa-clock-o', tone: 'amber' }
};
const DEFAULT_PRESENTATION = { icon: 'fa-bell', tone: 'green' };
const relativeTimeFormatter = typeof Intl !== 'undefined' && Intl.RelativeTimeFormat
    ? new Intl.RelativeTimeFormat('en', { numeric: 'auto' })
    : null;

function relativeUnit(value, unit) {
    if (relativeTimeFormatter) {
        return relativeTimeFormatter.format(value, unit);
    }
    const amount = Math.abs(value);
    return `${amount} ${unit}${amount === 1 ? '' : 's'} ${value < 0 ? 'ago' : 'from now'}`;
}

function formatRelativeTime(value) {
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) {
        return '';
    }

    const diffSeconds = Math.round((date.getTime() - Date.now()) / 1000);
    if (Math.abs(diffSeconds) < 45) {
        return 'just now';
    }
    const minutes = Math.round(diffSeconds / 60);
    if (Math.abs(minutes) < 60) {
        return relativeUnit(minutes, 'minute');
    }
    const hours = Math.round(minutes / 60);
    if (Math.abs(hours) < 24) {
        return relativeUnit(hours, 'hour');
    }
    const days = Math.round(hours / 24);
    if (Math.abs(days) < 7) {
        return relativeUnit(days, 'day');
    }
    return date.toLocaleString('en', {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
    });
}

export const NotificationCenter = {
    setup() {
        const router = useRouter();
        const open = ref(false);
        const root = ref(null);
        const bellButton = ref(null);
        const toasts = ref([]);
        const readFailed = ref(false);
        const toastTimers = new Map();
        let toastSequence = 0;
        let pollTimer = null;
        let unsubscribe = null;

        const items = computed(() => notificationState.items);
        const unreadCount = computed(() => notificationState.unreadCount);
        const loaded = computed(() => notificationState.loaded);
        const loading = computed(() => notificationState.loading);
        const failed = computed(() => notificationState.failed);
        const markingRead = computed(() => notificationState.markingRead);
        const badgeText = computed(() => unreadCount.value > 99 ? '99+' : String(unreadCount.value));
        const bellLabel = computed(() => unreadCount.value
            ? `Notifications, ${unreadCount.value} unread`
            : 'Notifications');

        function typePresentation(type) {
            return TYPE_PRESENTATION[type] || DEFAULT_PRESENTATION;
        }

        function targetFor(notification) {
            const data = notification.data || {};
            if ((notification.type === 'OWNER_CREATED' || notification.type === 'PET_CREATED') && data.ownerId) {
                return `/owners/details/${data.ownerId}`;
            }
            if (notification.type === 'APPOINTMENT_BOOKED'
                || notification.type === 'APPOINTMENT_CANCELLED'
                || notification.type === 'APPOINTMENT_REMINDER') {
                return '/appointments';
            }
            return null;
        }

        function clearToastTimer(id) {
            const timer = toastTimers.get(id);
            if (timer) {
                clearTimeout(timer);
                toastTimers.delete(id);
            }
        }

        function removeToast(id) {
            toasts.value = toasts.value.filter((toast) => toast.id !== id);
            clearToastTimer(id);
        }

        function addToasts(newItems) {
            for (const item of newItems.slice(0, MAX_TOASTS)) {
                const id = item.id || `notification-${Date.now()}-${++toastSequence}`;
                if (toasts.value.some((toast) => toast.id === id)) {
                    continue;
                }
                toasts.value.push({
                    id,
                    type: item.type,
                    title: item.title || 'New notification',
                    message: item.message || ''
                });
                toastTimers.set(id, setTimeout(() => removeToast(id), TOAST_TIMEOUT_MS));
            }
            while (toasts.value.length > MAX_TOASTS) {
                const oldest = toasts.value.shift();
                clearToastTimer(oldest.id);
            }
        }

        function handleRefreshResult(result) {
            if (!open.value && result.newItems.length) {
                addToasts(result.newItems);
            }
        }

        function refresh() {
            readFailed.value = false;
            return refreshNotifications();
        }

        function togglePanel() {
            open.value = !open.value;
            if (open.value) {
                refresh();
            }
        }

        async function markRead() {
            readFailed.value = false;
            const marked = await markAllNotificationsRead();
            if (!marked) {
                readFailed.value = true;
            }
        }

        function openNotification(notification) {
            if (notification && notification.id && notification.read !== true) {
                markNotificationRead(notification.id);
            }
            const target = targetFor(notification);
            if (!target) {
                return;
            }
            open.value = false;
            router.push(target);
        }

        function handleDocumentClick(event) {
            if (open.value && root.value && !root.value.contains(event.target)) {
                open.value = false;
            }
        }

        function handleKeydown(event) {
            if (event.key === 'Escape' && open.value) {
                open.value = false;
                bellButton.value?.focus();
            }
        }

        function pollIfVisible() {
            if (document.visibilityState === 'visible') {
                pollUnreadNotifications();
            }
        }

        onMounted(async () => {
            unsubscribe = subscribeNotificationRefresh(handleRefreshResult);
            document.addEventListener('click', handleDocumentClick);
            document.addEventListener('keydown', handleKeydown);
            document.addEventListener('visibilitychange', pollIfVisible);
            window.addEventListener('focus', pollIfVisible);

            await refreshNotifications();
            pollTimer = setInterval(pollIfVisible, POLL_INTERVAL_MS);
        });

        onUnmounted(() => {
            unsubscribe?.();
            document.removeEventListener('click', handleDocumentClick);
            document.removeEventListener('keydown', handleKeydown);
            document.removeEventListener('visibilitychange', pollIfVisible);
            window.removeEventListener('focus', pollIfVisible);
            if (pollTimer) {
                clearInterval(pollTimer);
            }
            for (const id of toastTimers.keys()) {
                clearToastTimer(id);
            }
        });

        return {
            open,
            root,
            bellButton,
            toasts,
            readFailed,
            items,
            unreadCount,
            loaded,
            loading,
            failed,
            markingRead,
            badgeText,
            bellLabel,
            typePresentation,
            formatRelativeTime,
            targetFor,
            refresh,
            togglePanel,
            markRead,
            openNotification,
            removeToast
        };
    },
    template: `
        <div ref="root" class="notification-center">
            <button ref="bellButton" type="button" class="notification-toggle" :aria-label="bellLabel" :aria-expanded="open ? 'true' : 'false'" aria-haspopup="true" aria-controls="notification-panel" title="Notifications" @click="togglePanel">
                <span class="fa" :class="unreadCount ? 'fa-bell' : 'fa-bell-o'" aria-hidden="true"></span>
                <span v-if="unreadCount" class="notification-badge">{{ badgeText }}</span>
            </button>
            <div v-if="open" id="notification-panel" class="notification-panel" role="dialog" aria-label="Notifications">
                <div class="notification-panel-header">
                    <div>
                        <div class="notification-panel-title">Notifications</div>
                        <div class="notification-panel-summary">{{ unreadCount ? unreadCount + ' unread' : 'All caught up' }}</div>
                    </div>
                    <div class="notification-panel-actions">
                        <button type="button" class="notification-refresh" :disabled="loading" aria-label="Refresh notifications" title="Refresh notifications" @click="refresh">
                            <span class="fa fa-refresh" :class="{ 'fa-spin': loading }" aria-hidden="true"></span>
                        </button>
                        <button type="button" class="notification-mark-read" :disabled="!unreadCount || markingRead" @click="markRead">
                            {{ markingRead ? 'Marking...' : 'Mark all read' }}
                        </button>
                    </div>
                </div>
                <div v-if="failed || readFailed" class="notification-error" role="alert">
                    <span>{{ readFailed ? 'Could not mark notifications as read.' : 'Notifications are temporarily unavailable.' }}</span>
                    <button type="button" class="notification-retry" @click="refresh">Retry</button>
                </div>
                <div class="notification-list">
                    <div v-if="loading && !loaded" class="notification-empty">
                        <span class="spinner-border spinner-border-sm" aria-hidden="true"></span>
                        <span class="visually-hidden">Loading notifications...</span>
                    </div>
                    <div v-else-if="loaded && !items.length" class="notification-empty">
                        <span class="fa fa-bell-o notification-empty-icon" aria-hidden="true"></span>
                        <strong>No notifications yet</strong>
                        <span>Updates about owners, pets, visits, and appointments will appear here.</span>
                    </div>
                    <template v-else>
                        <component v-for="notification in items" :key="notification.id" :is="targetFor(notification) ? 'button' : 'div'" :type="targetFor(notification) ? 'button' : null" class="notification-item" :class="{ 'notification-item--link': targetFor(notification), 'notification-item--unread': !notification.read }" @click="openNotification(notification)">
                            <span class="notification-icon" :class="'notification-icon--' + typePresentation(notification.type).tone">
                                <span class="fa" :class="typePresentation(notification.type).icon" aria-hidden="true"></span>
                            </span>
                            <span class="notification-item-content">
                                <strong class="notification-item-title">
                                    <span v-if="!notification.read" class="visually-hidden">Unread: </span>
                                    <span v-if="!notification.read" class="notification-unread-dot" aria-hidden="true"></span>{{ notification.title }}
                                </strong>
                                <span class="notification-item-message">{{ notification.message }}</span>
                                <span class="notification-item-time">{{ formatRelativeTime(notification.createdAt) }}</span>
                            </span>
                            <span v-if="targetFor(notification)" class="notification-item-arrow fa fa-chevron-right" aria-hidden="true"></span>
                        </component>
                    </template>
                </div>
            </div>
            <div v-if="toasts.length" class="notification-toasts" aria-live="polite" aria-atomic="false">
                <div v-for="toast in toasts" :key="toast.id" class="notification-toast" role="status">
                    <span class="notification-icon" :class="'notification-icon--' + typePresentation(toast.type).tone">
                        <span class="fa" :class="typePresentation(toast.type).icon" aria-hidden="true"></span>
                    </span>
                    <div class="notification-toast-body">
                        <strong>{{ toast.title }}</strong>
                        <div>{{ toast.message }}</div>
                    </div>
                    <button type="button" class="notification-toast-close" aria-label="Dismiss notification" @click="removeToast(toast.id)">
                        <span class="fa fa-times" aria-hidden="true"></span>
                    </button>
                </div>
            </div>
        </div>
    `
};
