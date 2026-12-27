import { authState } from '../state/auth.js';

const RECONNECT_BASE_DELAY_MS = 1000;
const RECONNECT_MAX_DELAY_MS = 30000;
const RECONNECT_JITTER_RATIO = 0.2;
const PING_INTERVAL_MS = 25000;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

function defaultUrl() {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const token = authState.token ? `?token=${encodeURIComponent(authState.token)}` : '';
    return `${protocol}//${window.location.host}/api/realtime/ws${token}`;
}

function normalizeSubscription(vetId, date) {
    const numericVetId = Number(vetId);
    const normalizedDate = String(date || '');
    if (!Number.isInteger(numericVetId) || numericVetId <= 0 || !DATE_PATTERN.test(normalizedDate)) {
        return null;
    }
    return { vetId: numericVetId, date: normalizedDate };
}

function sameSubscription(left, right) {
    return Boolean(left && right && left.vetId === right.vetId && left.date === right.date);
}

export function createScheduleRealtimeClient({
    url = defaultUrl(),
    WebSocketImpl = globalThis.WebSocket,
    onStatusChange = () => {},
    onScheduleChanged = () => {},
    onResync = () => {}
} = {}) {
    let socket = null;
    let status = 'disconnected';
    let currentSubscription = null;
    let reconnectAttempts = 0;
    let reconnectTimer = null;
    let pingTimer = null;
    let awaitingPong = false;
    let hasConnected = false;
    let manualClose = false;

    function setStatus(nextStatus) {
        if (status === nextStatus) {
            return;
        }
        status = nextStatus;
        onStatusChange(status);
    }

    function isOpen() {
        return Boolean(socket && socket.readyState === WebSocketImpl.OPEN);
    }

    function send(payload) {
        if (!isOpen()) {
            return false;
        }
        try {
            socket.send(JSON.stringify(payload));
            return true;
        } catch {
            return false;
        }
    }

    function stopPing() {
        if (pingTimer) {
            clearInterval(pingTimer);
            pingTimer = null;
        }
        awaitingPong = false;
    }

    function startPing() {
        stopPing();
        pingTimer = setInterval(() => {
            if (awaitingPong) {
                try {
                    socket?.close();
                } catch {
                    // The close handler schedules the reconnect.
                }
                return;
            }
            awaitingPong = true;
            if (!send({ type: 'ping' })) {
                awaitingPong = false;
            }
        }, PING_INTERVAL_MS);
    }

    function clearReconnectTimer() {
        if (reconnectTimer) {
            clearTimeout(reconnectTimer);
            reconnectTimer = null;
        }
    }

    function scheduleReconnect() {
        if (manualClose || reconnectTimer) {
            return;
        }
        const exponent = Math.min(reconnectAttempts, 5);
        const baseDelay = Math.min(
            RECONNECT_MAX_DELAY_MS,
            RECONNECT_BASE_DELAY_MS * (2 ** exponent));
        const jitter = baseDelay * RECONNECT_JITTER_RATIO * ((Math.random() * 2) - 1);
        const delay = Math.max(250, Math.round(baseDelay + jitter));
        reconnectAttempts += 1;
        reconnectTimer = setTimeout(() => {
            reconnectTimer = null;
            connect();
        }, delay);
    }

    function handleMessage(event) {
        let message;
        try {
            message = JSON.parse(event.data);
        } catch {
            return;
        }
        if (!message || typeof message !== 'object') {
            return;
        }
        if (message.type === 'pong') {
            awaitingPong = false;
            return;
        }
        if (message.type === 'error') {
            console.warn('Realtime gateway error:', message.code, message.message);
            return;
        }
        if (message.type !== 'schedule-changed') {
            return;
        }
        const eventVetId = Number(message.vetId);
        if (currentSubscription
            && eventVetId === currentSubscription.vetId
            && message.date === currentSubscription.date) {
            onScheduleChanged(message);
        }
    }

    function detachSocket() {
        if (!socket) {
            return null;
        }
        const previous = socket;
        socket = null;
        previous.onopen = null;
        previous.onmessage = null;
        previous.onclose = null;
        previous.onerror = null;
        try {
            previous.close();
        } catch {
            // Ignore close failures while tearing down the socket.
        }
        return previous;
    }

    function connect() {
        manualClose = false;
        if (socket
            && (socket.readyState === WebSocketImpl.CONNECTING
                || socket.readyState === WebSocketImpl.OPEN)) {
            return;
        }
        clearReconnectTimer();
        setStatus(hasConnected ? 'reconnecting' : 'connecting');

        let nextSocket;
        try {
            nextSocket = new WebSocketImpl(url);
        } catch {
            setStatus('reconnecting');
            scheduleReconnect();
            return;
        }
        socket = nextSocket;

        nextSocket.onopen = () => {
            if (socket !== nextSocket) {
                return;
            }
            const reconnected = hasConnected;
            hasConnected = true;
            reconnectAttempts = 0;
            setStatus('live');
            startPing();
            if (currentSubscription) {
                send({
                    type: 'subscribe',
                    vetId: currentSubscription.vetId,
                    date: currentSubscription.date
                });
            }
            if (reconnected) {
                onResync();
            }
        };
        nextSocket.onmessage = (event) => {
            if (socket === nextSocket) {
                handleMessage(event);
            }
        };
        nextSocket.onerror = () => {
            // The browser follows up with a close event, which drives reconnects.
        };
        nextSocket.onclose = () => {
            if (socket !== nextSocket) {
                return;
            }
            socket = null;
            stopPing();
            if (manualClose) {
                setStatus('closed');
                return;
            }
            setStatus('reconnecting');
            scheduleReconnect();
        };
    }

    function subscribe(vetId, date) {
        const nextSubscription = normalizeSubscription(vetId, date);
        if (sameSubscription(currentSubscription, nextSubscription)) {
            return;
        }
        const previousSubscription = currentSubscription;
        currentSubscription = nextSubscription;
        if (previousSubscription) {
            send({
                type: 'unsubscribe',
                vetId: previousSubscription.vetId,
                date: previousSubscription.date
            });
        }
        if (nextSubscription) {
            send({
                type: 'subscribe',
                vetId: nextSubscription.vetId,
                date: nextSubscription.date
            });
        }
    }

    function unsubscribe() {
        subscribe(null, null);
    }

    function disconnect() {
        manualClose = true;
        clearReconnectTimer();
        stopPing();
        currentSubscription = null;
        detachSocket();
        setStatus('closed');
    }

    return {
        connect,
        disconnect,
        subscribe,
        unsubscribe
    };
}
