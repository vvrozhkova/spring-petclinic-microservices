import { reactive, ref } from 'vue';
import { useRoute } from 'vue-router';

import { jsonRequest, request, requireObject } from '../api/client.js';
import { setSession } from '../state/auth.js';

function safeRedirectTarget(value) {
    const candidate = Array.isArray(value) ? value[0] : value;
    if (typeof candidate !== 'string'
        || !candidate.startsWith('/')
        || candidate.startsWith('//')
        || candidate.startsWith('/login')) {
        return '/';
    }
    return candidate;
}

export const LoginPage = {
    setup() {
        const route = useRoute();
        const form = reactive({
            username: '',
            password: ''
        });
        const submitting = ref(false);
        const errorMessage = ref('');

        async function submit(event) {
            if (!event.target.reportValidity() || submitting.value) {
                return;
            }
            submitting.value = true;
            errorMessage.value = '';
            try {
                const response = requireObject(await request('/api/vet/auth/login', {
                    ...jsonRequest('POST', {
                        username: form.username.trim(),
                        password: form.password
                    }),
                    skipAuth: true,
                    skipAuthRedirect: true
                }), 'Login failed.');
                setSession(response.token, {
                    username: response.username,
                    role: response.role,
                    vetId: response.vetId ?? null,
                    firstName: response.firstName || '',
                    lastName: response.lastName || ''
                });
                window.location.assign(safeRedirectTarget(route.query.redirect));
            } catch (error) {
                errorMessage.value = error.status === 401
                    ? 'Invalid username or password.'
                    : (error.payload?.message || error.message || 'Unable to sign in.');
            } finally {
                submitting.value = false;
            }
        }

        return {
            form,
            submitting,
            errorMessage,
            submit
        };
    },
    template: `
        <section class="login-page">
            <div class="login-card">
                <div class="login-card-header">
                    <h2>Sign in to PetClinic</h2>
                    <p class="login-card-subtitle">Use your veterinarian or administrator account to continue.</p>
                </div>
                <div v-if="errorMessage" class="alert alert-danger" role="alert">{{ errorMessage }}</div>
                <form @input="errorMessage = ''" @submit.prevent="submit">
                    <div class="mb-3">
                        <label for="login-username" class="form-label">Username</label>
                        <input id="login-username" v-model.trim="form.username" class="form-control" type="text" autocomplete="username" required>
                    </div>
                    <div class="mb-3">
                        <label for="login-password" class="form-label">Password</label>
                        <input id="login-password" v-model="form.password" class="form-control" type="password" autocomplete="current-password" required>
                    </div>
                    <button class="btn btn-primary w-100" type="submit" :disabled="submitting">
                        {{ submitting ? 'Signing in...' : 'Sign in' }}
                    </button>
                </form>
                <div class="login-demo-accounts">
                    <strong>Demo accounts</strong>
                    <div>Administrator: <code>admin</code> / <code>admin123</code></div>
                    <div>Veterinarian: <code>jamescarter</code> / <code>vet123</code></div>
                </div>
            </div>
        </section>
    `
};
