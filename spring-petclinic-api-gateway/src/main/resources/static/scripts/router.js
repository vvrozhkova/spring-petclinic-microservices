import { createRouter, createWebHistory } from 'vue-router';

import { AppointmentsPage } from './pages/AppointmentsPage.js';
import { LoginPage } from './pages/LoginPage.js';
import { OwnerDetailsPage } from './pages/OwnerDetailsPage.js';
import { OwnerFormPage } from './pages/OwnerFormPage.js';
import { OwnersPage } from './pages/OwnersPage.js';
import { PetFormPage } from './pages/PetFormPage.js';
import { VetsPage } from './pages/VetsPage.js';
import { VisitsPage } from './pages/VisitsPage.js';
import { WelcomePage } from './pages/WelcomePage.js';
import { isAdmin, isAuthenticated } from './state/auth.js';
import { clearError } from './state/errors.js';

export const router = createRouter({
    history: createWebHistory(),
    routes: [{
        path: '/login',
        component: LoginPage,
        meta: { public: true }
    }, {
        path: '/',
        component: WelcomePage
    }, {
        path: '/welcome',
        redirect: '/'
    }, {
        path: '/vets',
        component: VetsPage
    }, {
        path: '/appointments',
        component: AppointmentsPage
    }, {
        path: '/owners',
        component: OwnersPage
    }, {
        path: '/owners/new',
        component: OwnerFormPage,
        meta: { adminOnly: true }
    }, {
        path: '/owners/details/:ownerId',
        component: OwnerDetailsPage
    }, {
        path: '/owners/:ownerId/edit',
        component: OwnerFormPage,
        meta: { adminOnly: true }
    }, {
        path: '/owners/:ownerId/new-pet',
        component: PetFormPage,
        meta: { adminOnly: true }
    }, {
        path: '/owners/:ownerId/pets/:petId',
        component: PetFormPage,
        meta: { adminOnly: true }
    }, {
        path: '/owners/:ownerId/pets/:petId/visits',
        component: VisitsPage
    }, {
        path: '/:pathMatch(.*)*',
        redirect: '/'
    }]
});

router.beforeEach((to) => {
    if (to.meta.public) {
        if (to.path === '/login' && isAuthenticated()) {
            return '/';
        }
        return true;
    }
    if (!isAuthenticated()) {
        return {
            path: '/login',
            query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {}
        };
    }
    if (to.meta.adminOnly && !isAdmin()) {
        return '/owners';
    }
    return true;
});

router.afterEach(clearError);
