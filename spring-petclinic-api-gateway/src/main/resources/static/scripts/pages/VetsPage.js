import { computed, reactive, ref } from 'vue';

import { jsonRequest, request, requireArray, requireObject } from '../api/client.js';
import { clearError, reportError } from '../state/errors.js';
import { authState } from '../state/auth.js';
import { useRequest } from '../utils/useRequest.js';
import { useSubmission } from '../utils/useSubmission.js';

export const VetsPage = {
    setup() {
        const vets = ref([]);
        const specialties = ref([]);
        const showForm = ref(false);
        const successMessage = ref('');
        const credentials = ref(null);
        const form = reactive({
            firstName: '',
            lastName: '',
            specialtyIds: []
        });
        const state = useRequest(async ({ signal }) => {
            const [loadedVets, loadedSpecialties] = await Promise.all([
                request('/api/vet/vets', { signal })
                    .then((data) => requireArray(data, 'Veterinarians could not be loaded.')),
                request('/api/vet/specialties', { signal })
                    .then((data) => requireArray(data, 'Specialties could not be loaded.'))
            ]);
            vets.value = loadedVets;
            specialties.value = loadedSpecialties;
        });
        const submission = useSubmission();
        const admin = computed(() => authState.user?.role === 'ADMIN');
        const canSubmit = computed(() => Boolean(
            form.firstName.trim() && form.lastName.trim() && !submission.submitting.value));

        function resetForm() {
            form.firstName = '';
            form.lastName = '';
            form.specialtyIds = [];
        }

        function openForm() {
            clearError();
            successMessage.value = '';
            credentials.value = null;
            resetForm();
            showForm.value = true;
        }

        function cancelForm() {
            resetForm();
            showForm.value = false;
        }

        async function submit(event) {
            if (!event.target.reportValidity() || submission.submitting.value) {
                return;
            }
            const errorContext = clearError();
            successMessage.value = '';
            credentials.value = null;
            try {
                await submission.run(async ({ signal }) => {
                    const response = requireObject(await request('/api/vet/vets', {
                        ...jsonRequest('POST', {
                            firstName: form.firstName.trim(),
                            lastName: form.lastName.trim(),
                            specialtyIds: form.specialtyIds
                        }),
                        signal
                    }), 'Veterinarian could not be created.');
                    const name = `${response.firstName || ''} ${response.lastName || ''}`.trim();
                    credentials.value = {
                        name,
                        username: response.username || '',
                        password: response.password || ''
                    };
                    successMessage.value = name
                        ? `${name} has been added.`
                        : 'Veterinarian has been added.';
                    resetForm();
                    showForm.value = false;
                    await state.reload();
                });
            } catch (error) {
                if (!error.cancelled) {
                    reportError(error, errorContext, error.status === 403
                        ? 'Only administrators can add veterinarians.'
                        : undefined);
                }
            }
        }

        return {
            vets,
            specialties,
            showForm,
            successMessage,
            credentials,
            form,
            admin,
            canSubmit,
            loading: state.loading,
            failed: state.failed,
            failure: state.failure,
            submitting: submission.submitting,
            openForm,
            cancelForm,
            submit
        };
    },
    template: `
        <section>
            <div class="vets-page-header d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
                <h2 class="mb-0">Veterinarians</h2>
                <button v-if="admin" type="button" class="btn btn-primary vet-add-button" @click="showForm ? cancelForm() : openForm()">
                    <span class="fa me-2" :class="showForm ? 'fa-times' : 'fa-plus'" aria-hidden="true"></span>
                    {{ showForm ? 'Cancel' : 'Add Veterinarian' }}
                </button>
            </div>
            <div v-if="successMessage && credentials" class="alert alert-success vet-registration-success" role="status">
                <div><strong>{{ successMessage }}</strong></div>
                <div class="vet-credentials mt-2">
                    <div v-if="credentials.username">
                        <span class="vet-credentials-label">Login:</span> <code>{{ credentials.username }}</code>
                    </div>
                    <div v-if="credentials.password">
                        <span class="vet-credentials-label">Password:</span> <code>{{ credentials.password }}</code>
                    </div>
                    <div class="small mt-1">Save these credentials now; the password is shown only once.</div>
                </div>
            </div>
            <div v-if="admin && showForm" class="card vet-form-card mb-4">
                <div class="card-body">
                    <h3 class="h5 mb-3">New Veterinarian</h3>
                    <form @submit.prevent="submit">
                        <div class="row g-3">
                            <div class="col-md-5">
                                <label for="vet-first-name" class="form-label">First name</label>
                                <input id="vet-first-name" v-model.trim="form.firstName" class="form-control" type="text" maxlength="30" required>
                            </div>
                            <div class="col-md-5">
                                <label for="vet-last-name" class="form-label">Last name</label>
                                <input id="vet-last-name" v-model.trim="form.lastName" class="form-control" type="text" maxlength="30" required>
                            </div>
                        </div>
                        <fieldset class="mt-3">
                            <legend class="form-label fs-6 mb-2">Specialties</legend>
                            <div v-if="specialties.length" class="vet-specialties d-flex flex-wrap gap-3">
                                <div v-for="specialty in specialties" :key="specialty.id" class="form-check">
                                    <input
                                        :id="'vet-specialty-' + specialty.id"
                                        v-model="form.specialtyIds"
                                        class="form-check-input"
                                        type="checkbox"
                                        :value="specialty.id">
                                    <label class="form-check-label" :for="'vet-specialty-' + specialty.id">{{ specialty.name }}</label>
                                </div>
                            </div>
                            <div v-else class="form-text">No specialties configured.</div>
                        </fieldset>
                        <div class="d-flex flex-wrap align-items-center gap-2 mt-3">
                            <button class="btn btn-primary vet-submit-button" type="submit" :disabled="!canSubmit">
                                {{ submitting ? 'Adding...' : 'Add Veterinarian' }}
                            </button>
                            <button class="btn btn-outline-secondary vet-cancel-button" type="button" :disabled="submitting" @click="cancelForm">Cancel</button>
                        </div>
                        <p class="form-text mt-2 mb-0">
                            A username is generated from the first and last name, and a random password is issued.
                        </p>
                    </form>
                </div>
            </div>
            <loading-spinner v-if="loading"></loading-spinner>
            <load-failure v-else-if="failed" :error="failure" resource="Veterinarian data"></load-failure>
            <div v-else>
                <div v-if="!vets.length" class="alert alert-info" role="status">No veterinarians are registered yet.</div>
                <table v-else class="table table-striped">
                    <thead>
                        <tr><th>Name</th><th>Specialties</th></tr>
                    </thead>
                    <tbody>
                        <tr v-for="vet in vets" :key="vet.id">
                            <td>{{ vet.firstName }} {{ vet.lastName }}</td>
                            <td>
                                <span v-if="vet.specialties.length">
                                    {{ vet.specialties.map(function (specialty) { return specialty.name; }).join(', ') }}
                                </span>
                                <span v-else>none</span>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
        </section>
    `
};
