import { computed, onMounted, onUnmounted, reactive, ref } from 'vue';

import { jsonRequest, request, requireArray, requireObject } from '../api/client.js';
import { createScheduleRealtimeClient } from '../api/realtime.js';
import { authState } from '../state/auth.js';
import { clearError, reportError } from '../state/errors.js';
import { today } from '../utils/dates.js';
import { useSubmission } from '../utils/useSubmission.js';

const REALTIME_RELOAD_DEBOUNCE_MS = 300;

function formatLocalDate(value) {
    if (!value) {
        return '';
    }

    const [year, month, day] = value.split('-').map(Number);
    if (!year || !month || !day) {
        return value;
    }

    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    return `${year} ${months[month - 1]} ${String(day).padStart(2, '0')}`;
}

export const AppointmentsPage = {
    setup() {
        const vets = ref([]);
        const owners = ref([]);
        const appointments = ref([]);
        const selectedVetId = ref('');
        const selectedDate = ref(today());
        const booking = reactive({
            ownerId: '',
            petId: '',
            time: '09:00',
            description: ''
        });
        const loading = ref(true);
        const failed = ref(false);
        const failure = ref(null);
        const scheduleLoading = ref(false);
        const scheduleFailed = ref(false);
        const scheduleFailure = ref(null);
        const successMessage = ref('');
        const confirmingId = ref(null);
        const cancellingId = ref(null);
        const bookingSubmission = useSubmission();
        const cancelSubmission = useSubmission();
        const connectionStatus = ref('connecting');
        const isAdmin = computed(() => authState.user?.role === 'ADMIN');
        const isVet = computed(() => authState.user?.role === 'VET');
        const ownVetId = computed(() => authState.user?.vetId != null ? String(authState.user.vetId) : '');

        let initialController = null;
        let scheduleController = null;
        let realtimeReloadTimer = null;
        let unmounted = false;

        const realtime = createScheduleRealtimeClient({
            onStatusChange: (status) => {
                if (!unmounted) {
                    connectionStatus.value = status;
                }
            },
            onScheduleChanged: () => {
                queueRealtimeScheduleReload();
            },
            onResync: () => {
                queueRealtimeScheduleReload(0);
            }
        });

        const selectedOwner = computed(() => owners.value.find(
            (owner) => String(owner.id) === String(booking.ownerId)) || null);
        const ownerPets = computed(() => selectedOwner.value?.pets || []);
        const selectedVetName = computed(() => selectedVetId.value
            ? vetName(selectedVetId.value)
            : 'Select veterinarian');
        const formattedSelectedDate = computed(() => formatLocalDate(selectedDate.value));
        const connectionStatusLabel = computed(() => {
            if (connectionStatus.value === 'live') {
                return 'Live';
            }
            if (connectionStatus.value === 'reconnecting') {
                return 'Reconnecting';
            }
            if (connectionStatus.value === 'connecting') {
                return 'Connecting';
            }
            return 'Offline';
        });
        const bookingVetId = computed(() => {
            if (isVet.value) {
                return ownVetId.value;
            }
            return String(selectedVetId.value || '');
        });
        const isOwnScheduleSelected = computed(() => {
            if (isAdmin.value) {
                return Boolean(selectedVetId.value);
            }
            return isVet.value && Boolean(ownVetId.value)
                && String(selectedVetId.value) === ownVetId.value;
        });
        const canBook = computed(() => Boolean(
            isOwnScheduleSelected.value && bookingVetId.value
            && selectedDate.value && booking.ownerId && booking.petId && booking.time));

        function canManageAppointment(appointment) {
            if (isAdmin.value) {
                return true;
            }
            return isVet.value && Boolean(ownVetId.value)
                && String(appointment?.vetId) === ownVetId.value;
        }

        function resolvedVetName(vetId) {
            const vet = vets.value.find((entry) => String(entry.id) === String(vetId));
            return vet ? `${vet.firstName || ''} ${vet.lastName || ''}`.trim() : '';
        }

        function vetName(vetId) {
            return resolvedVetName(vetId) || `Veterinarian #${vetId}`;
        }

        function resolvedOwnerName(ownerId) {
            const owner = owners.value.find((entry) => String(entry.id) === String(ownerId));
            return owner ? `${owner.firstName || ''} ${owner.lastName || ''}`.trim() : '';
        }

        function ownerName(ownerId) {
            return resolvedOwnerName(ownerId) || `Owner #${ownerId}`;
        }

        function resolvedPetName(petId) {
            for (const owner of owners.value) {
                const pet = (owner.pets || []).find((entry) => String(entry.id) === String(petId));
                if (pet) {
                    return pet.name || '';
                }
            }
            return '';
        }

        function resolvedPetType(petId) {
            for (const owner of owners.value) {
                const pet = (owner.pets || []).find((entry) => String(entry.id) === String(petId));
                if (pet) {
                    return pet.type?.name || '';
                }
            }
            return '';
        }

        function petName(petId) {
            return resolvedPetName(petId) || `Pet #${petId}`;
        }

        function petLabel(pet) {
            return pet.type ? `${pet.name} (${pet.type.name})` : pet.name;
        }

        function appointmentDetails(appointment) {
            const petNameValue = appointment.petName || resolvedPetName(appointment.petId);
            const petTypeValue = appointment.petType || resolvedPetType(appointment.petId);
            const pet = petNameValue && petTypeValue
                ? `${petNameValue} (${petTypeValue})`
                : (petNameValue || petTypeValue || '');
            const owner = appointment.ownerName || resolvedOwnerName(appointment.ownerId);
            const vet = appointment.vetName || resolvedVetName(appointment.vetId);
            const parts = [];
            if (pet) {
                parts.push(`for pet ${pet}`);
            }
            if (owner) {
                parts.push(`owner ${owner}`);
            }
            if (vet) {
                parts.push(`with ${vet}`);
            }
            return parts.join(', ');
        }

        function clearMessages() {
            clearError();
            successMessage.value = '';
        }

        function setDefaultSelections() {
            if (!vets.value.length) {
                return;
            }
            if (isVet.value && ownVetId.value
                && vets.value.some((vet) => String(vet.id) === ownVetId.value)) {
                selectedVetId.value = ownVetId.value;
                return;
            }
            selectedVetId.value = String(vets.value[0].id);
        }

        function switchToOwnSchedule() {
            if (!ownVetId.value) {
                return;
            }
            selectedVetId.value = ownVetId.value;
            onFilterChange();
        }

        async function loadSchedule({ quiet = false } = {}) {
            if (!selectedVetId.value || !selectedDate.value) {
                appointments.value = [];
                return;
            }

            scheduleController?.abort();
            const controller = new AbortController();
            scheduleController = controller;
            if (!quiet) {
                confirmingId.value = null;
                scheduleLoading.value = true;
                scheduleFailed.value = false;
                scheduleFailure.value = null;
            }

            try {
                const query = new URLSearchParams({
                    vetId: selectedVetId.value,
                    date: selectedDate.value
                });
                const schedule = requireObject(
                    await request(`/api/appointment/appointments?${query}`, { signal: controller.signal }),
                    'Appointment schedule could not be loaded.');
                if (scheduleController === controller) {
                    appointments.value = requireArray(schedule.appointments, 'Appointment schedule could not be loaded.');
                    scheduleFailed.value = false;
                    scheduleFailure.value = null;
                }
            } catch (error) {
                if (!controller.signal.aborted && scheduleController === controller && !quiet) {
                    appointments.value = [];
                    scheduleFailed.value = true;
                    scheduleFailure.value = error;
                }
            } finally {
                if (scheduleController === controller) {
                    scheduleController = null;
                    if (!unmounted) {
                        scheduleLoading.value = false;
                    }
                }
            }
        }

        function cancelPendingRealtimeReload() {
            if (realtimeReloadTimer) {
                clearTimeout(realtimeReloadTimer);
                realtimeReloadTimer = null;
            }
        }

        function queueRealtimeScheduleReload(delay = REALTIME_RELOAD_DEBOUNCE_MS) {
            if (unmounted) {
                return;
            }
            cancelPendingRealtimeReload();
            realtimeReloadTimer = setTimeout(() => {
                realtimeReloadTimer = null;
                if (!unmounted) {
                    loadSchedule({ quiet: true });
                }
            }, delay);
        }

        function onFilterChange() {
            clearMessages();
            cancelPendingRealtimeReload();
            realtime.subscribe(selectedVetId.value, selectedDate.value);
            loadSchedule();
        }

        function reloadSchedule() {
            clearMessages();
            loadSchedule();
        }

        function onOwnerChange(event) {
            const ownerId = event.target.value;
            booking.ownerId = ownerId;
            const owner = owners.value.find((entry) => String(entry.id) === String(ownerId));
            const pets = owner?.pets || [];
            booking.petId = pets.length ? String(pets[0].id) : '';
            clearMessages();
        }

        function bookingErrorMessage(error) {
            if (error.status === 409) {
                return 'This time slot is already booked or temporarily held by another owner.';
            }
            if (error.status === 410) {
                return 'The slot hold expired before the appointment was confirmed. Please try again.';
            }
            if (error.status === 400) {
                return 'Please check the appointment details.';
            }
            if (error.status === 503) {
                return 'The appointments service is temporarily unavailable. Please try again in a few moments.';
            }
            return undefined;
        }

        async function bookAppointment() {
            if (!canBook.value || bookingSubmission.submitting.value) {
                return;
            }

            const errorContext = clearError();
            successMessage.value = '';

            try {
                const targetVetId = bookingVetId.value;
                await bookingSubmission.run(async ({ signal }) => {
                    const hold = requireObject(
                        await request('/api/appointment/appointments/holds', {
                            ...jsonRequest('POST', {
                                vetId: Number(targetVetId),
                                ownerId: Number(booking.ownerId),
                                petId: Number(booking.petId),
                                date: selectedDate.value,
                                time: booking.time,
                                vetName: resolvedVetName(targetVetId) || null,
                                petName: resolvedPetName(booking.petId) || null,
                                ownerName: resolvedOwnerName(booking.ownerId) || null,
                                petType: resolvedPetType(booking.petId) || null
                            }),
                            signal
                        }),
                        'The slot could not be held.');
                    const confirmed = requireObject(
                        await request('/api/appointment/appointments', {
                            ...jsonRequest('POST', {
                                holdId: hold.holdId,
                                description: booking.description.trim() || null
                            }),
                            signal
                        }),
                        'The appointment could not be confirmed.');

                    const details = appointmentDetails(confirmed);
                    successMessage.value = `Appointment booked${details ? ` ${details}` : ''} at ${confirmed.appointmentTime}.`;
                    booking.time = '';
                    booking.description = '';
                    await loadSchedule();
                });
            } catch (error) {
                if (!error.cancelled) {
                    reportError(error, errorContext, bookingErrorMessage(error));
                }
            }
        }

        function requestCancel(appointment) {
            clearMessages();
            confirmingId.value = appointment.id;
        }

        function dismissCancel() {
            confirmingId.value = null;
        }

        async function cancelAppointment(appointment) {
            const errorContext = clearError();
            successMessage.value = '';
            cancellingId.value = appointment.id;

            try {
                await cancelSubmission.run(async ({ signal }) => {
                    const query = new URLSearchParams();
                    const vet = resolvedVetName(appointment.vetId);
                    const pet = resolvedPetName(appointment.petId);
                    const owner = resolvedOwnerName(appointment.ownerId);
                    const petType = resolvedPetType(appointment.petId);
                    if (vet) {
                        query.set('vetName', vet);
                    }
                    if (pet) {
                        query.set('petName', pet);
                    }
                    if (owner) {
                        query.set('ownerName', owner);
                    }
                    if (petType) {
                        query.set('petType', petType);
                    }
                    const queryString = query.toString();
                    await request(`/api/appointment/appointments/${appointment.id}${queryString ? `?${queryString}` : ''}`, {
                        method: 'DELETE',
                        signal
                    });
                    const details = appointmentDetails(appointment);
                    successMessage.value = `Appointment${details ? ` ${details}` : ''} at ${appointment.appointmentTime} was cancelled.`;
                    confirmingId.value = null;
                    await loadSchedule();
                });
            } catch (error) {
                if (!error.cancelled) {
                    reportError(error, errorContext, error.status === 404
                        ? 'The appointment no longer exists. It may have been cancelled already.'
                        : undefined);
                }
            } finally {
                if (cancellingId.value === appointment.id) {
                    cancellingId.value = null;
                }
            }
        }

        onMounted(async () => {
            initialController = new AbortController();
            const { signal } = initialController;

            try {
                const [loadedVets, loadedOwners] = await Promise.all([
                    request('/api/vet/vets', { signal })
                        .then((data) => requireArray(data, 'Veterinarians could not be loaded.')),
                    request('/api/customer/owners', { signal })
                        .then((data) => requireArray(data, 'Owners could not be loaded.'))
                ]);
                vets.value = loadedVets;
                owners.value = loadedOwners;
                setDefaultSelections();
                realtime.subscribe(selectedVetId.value, selectedDate.value);
                realtime.connect();
                await loadSchedule();
            } catch (error) {
                if (!signal.aborted) {
                    failed.value = true;
                    failure.value = error;
                }
            } finally {
                if (!unmounted) {
                    loading.value = false;
                }
            }
        });

        onUnmounted(() => {
            unmounted = true;
            cancelPendingRealtimeReload();
            realtime.disconnect();
            initialController?.abort();
            scheduleController?.abort();
        });

        return {
            vets,
            owners,
            appointments,
            selectedVetId,
            selectedDate,
            booking,
            ownerPets,
            selectedVetName,
            formattedSelectedDate,
            connectionStatus,
            connectionStatusLabel,
            isAdmin,
            isVet,
            isOwnScheduleSelected,
            canBook,
            canManageAppointment,
            switchToOwnSchedule,
            loading,
            failed,
            failure,
            scheduleLoading,
            scheduleFailed,
            scheduleFailure,
            successMessage,
            bookingSubmitting: bookingSubmission.submitting,
            cancelling: cancelSubmission.submitting,
            confirmingId,
            cancellingId,
            vetName,
            ownerName,
            petName,
            petLabel,
            clearMessages,
            onFilterChange,
            reloadSchedule,
            onOwnerChange,
            bookAppointment,
            requestCancel,
            dismissCancel,
            cancelAppointment
        };
    },
    template: `
        <section>
            <loading-spinner v-if="loading"></loading-spinner>
            <load-failure v-else-if="failed" :error="failure" resource="Appointment data"></load-failure>
            <div v-else>
                <h2>Appointments</h2>
                <p class="index-page--subtitle">Choose a veterinarian and a date, review the schedule, and book or cancel appointments.</p>
                <div v-if="successMessage" class="alert alert-success alert-dismissible" role="alert">
                    <button type="button" class="btn-close" aria-label="Close" @click="successMessage = ''"></button>
                    <div>{{ successMessage }}</div>
                </div>
                <div v-if="!vets.length" class="alert alert-warning" role="alert">No veterinarians are available for appointments.</div>
                <div class="appointments-toolbar row g-3 align-items-end">
                    <div class="col-md-5">
                        <label for="appointment-vet">Veterinarian</label>
                        <select id="appointment-vet" v-model="selectedVetId" class="form-select" required :disabled="!vets.length" @change="onFilterChange">
                            <option value="" disabled>Select veterinarian</option>
                            <option v-for="vet in vets" :key="vet.id" :value="String(vet.id)">{{ vetName(vet.id) }}</option>
                        </select>
                    </div>
                    <div class="col-md-4">
                        <label for="appointment-date">Date</label>
                        <input id="appointment-date" v-model="selectedDate" type="date" class="form-control" required @change="onFilterChange">
                    </div>
                    <div class="col-md-3 d-grid">
                        <button type="button" class="btn btn-primary" :disabled="scheduleLoading || !selectedVetId || !selectedDate" @click="reloadSchedule">
                            {{ scheduleLoading ? 'Loading...' : 'Refresh' }}
                        </button>
                    </div>
                </div>
                <div class="row g-4">
                    <div class="col-lg-8">
                        <div class="appointments-panel">
                            <div class="appointments-panel-header">
                                <h3>Schedule</h3>
                                <span class="realtime-status" :class="'realtime-status--' + connectionStatus" role="status" aria-live="polite">
                                    <span class="realtime-status-dot" aria-hidden="true"></span>
                                    {{ connectionStatusLabel }}
                                </span>
                            </div>
                            <loading-spinner v-if="scheduleLoading"></loading-spinner>
                            <load-failure v-else-if="scheduleFailed" :error="scheduleFailure" resource="Appointment schedule"></load-failure>
                            <div v-else-if="!appointments.length" class="appointment-empty">
                                No appointments booked for this veterinarian on the selected date.
                            </div>
                            <div v-else class="table-responsive">
                                <table class="table table-striped appointments-table">
                                    <thead>
                                        <tr>
                                            <th>Time</th>
                                            <th>Pet</th>
                                            <th>Owner</th>
                                            <th>Description</th>
                                            <th>Status</th>
                                            <th class="text-end">Action</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <tr v-for="appointment in appointments" :key="appointment.id">
                                            <td class="appointment-time">{{ appointment.appointmentTime }}</td>
                                            <td>{{ petName(appointment.petId) }}</td>
                                            <td>{{ ownerName(appointment.ownerId) }}</td>
                                            <td>{{ appointment.description || '—' }}</td>
                                            <td><span class="appointment-status">{{ appointment.status }}</span></td>
                                            <td class="appointment-actions text-end">
                                                <template v-if="canManageAppointment(appointment)">
                                                    <template v-if="confirmingId === appointment.id">
                                                        <button type="button" class="btn btn-sm btn-primary" :disabled="cancelling" @click="cancelAppointment(appointment)">
                                                            {{ cancellingId === appointment.id ? 'Cancelling...' : 'Confirm' }}
                                                        </button>
                                                        <button type="button" class="btn btn-sm btn-outline-secondary ms-2" :disabled="cancelling" @click="dismissCancel">Keep</button>
                                                    </template>
                                                    <button v-else type="button" class="btn btn-sm btn-outline-danger" :disabled="cancelling" @click="requestCancel(appointment)">Cancel</button>
                                                </template>
                                                <span v-else class="text-muted">—</span>
                                            </td>
                                        </tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                    <div class="col-lg-4">
                        <div class="appointments-panel">
                            <h3>Book appointment</h3>
                            <div class="appointment-summary">
                                <div class="appointment-summary-item">
                                    <span class="appointment-summary-label">Veterinarian</span>
                                    <span>{{ selectedVetName }}</span>
                                </div>
                                <div class="appointment-summary-item">
                                    <span class="appointment-summary-label">Date</span>
                                    <span>{{ formattedSelectedDate }}</span>
                                </div>
                            </div>
                            <div v-if="isVet && !isOwnScheduleSelected" class="alert alert-info" role="status">
                                You are viewing another veterinarian's schedule. Booking and cancelling are available only in your own schedule.
                                <button type="button" class="btn btn-sm btn-outline-primary ms-2" @click="switchToOwnSchedule">Go to my schedule</button>
                            </div>
                            <div v-else-if="!owners.length" class="alert alert-warning mb-0" role="alert">
                                No owners are registered yet. <router-link to="/owners/new">Register an owner</router-link> first.
                            </div>
                            <form v-else @input="clearMessages" @change="clearMessages" @submit.prevent="bookAppointment">
                                <div class="mb-3">
                                    <label for="appointment-time">Time</label>
                                    <input id="appointment-time" v-model="booking.time" type="time" class="form-control" required>
                                </div>
                                <div class="mb-3">
                                    <label for="appointment-owner">Owner</label>
                                    <select id="appointment-owner" v-model="booking.ownerId" class="form-select" required @change="onOwnerChange">
                                        <option value="" disabled>Select owner</option>
                                        <option v-for="owner in owners" :key="owner.id" :value="String(owner.id)">
                                            {{ owner.lastName }}, {{ owner.firstName }}
                                        </option>
                                    </select>
                                </div>
                                <div class="mb-3">
                                    <label for="appointment-pet">Pet</label>
                                    <select id="appointment-pet" v-model="booking.petId" class="form-select" required :disabled="!booking.ownerId || !ownerPets.length">
                                        <option value="" disabled>{{ booking.ownerId ? 'Select pet' : 'Select owner first' }}</option>
                                        <option v-for="pet in ownerPets" :key="pet.id" :value="String(pet.id)">
                                            {{ petLabel(pet) }}
                                        </option>
                                    </select>
                                    <div v-if="booking.ownerId && !ownerPets.length" class="form-text">
                                        This owner has no pets. <router-link :to="'/owners/' + booking.ownerId + '/new-pet'">Add a pet</router-link> first.
                                    </div>
                                </div>
                                <div class="mb-3">
                                    <label for="appointment-description">Description</label>
                                    <textarea id="appointment-description" v-model="booking.description" class="form-control" rows="3" maxlength="500" placeholder="Reason for visit (optional)" style="resize:vertical;"></textarea>
                                </div>
                                <button class="btn btn-primary" type="submit" :disabled="bookingSubmitting || !canBook">
                                    {{ bookingSubmitting ? 'Booking...' : 'Book Appointment' }}
                                </button>
                            </form>
                        </div>
                    </div>
                </div>
            </div>
        </section>
    `
};
