import { h } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import AppLayout from '@/layouts/AppLayout.vue'
import keycloak from '@/plugins/keycloak'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  routes: [
    {
      path: '/',
      component: AppLayout,

      children: [
        {
          path: '',
          name: 'home',
          // Only shown to users without a role: everyone else is sent to their own page
          component: {
            render: () => h('p', 'Your account has no access yet. Please contact an administrator.'),
          },
        },
        {
          path: '/claims',
          name: 'claims',
          component: () =>
            import(
              '@/views/employee/ClaimsView.vue'
            ),
          meta: {
            roles: ['EMPLOYEE'],
          },
        },
        {
          path: '/claim/new',
          name: 'create-claim',
          component: () =>
            import(
              '@/views/employee/CreateClaimView.vue'
            ),
          meta: {
            roles: ['EMPLOYEE'],
          },
        },
        {
          path: '/claims/:id',
          name: 'claim-detail',
          component: () =>
            import(
              '@/views/employee/ClaimDetailView.vue'
            ),
          meta: {
            roles: ['EMPLOYEE'],
          },
        },
        {
          path: '/claims/:id/edit',
          name: 'edit-claim',
          component: () =>
            import(
              '@/views/employee/EditClaimView.vue'
            ),
          meta: {
            roles: ['EMPLOYEE'],
          },
        },
        {
          path: '/pending-claims',
          name: 'pending-claims',
          component: () =>
            import(
              '@/views/manager/PendingClaimsView.vue'
            ),
          meta: {
            roles: ['MANAGER'],
          },
        },
        {
          path: '/review-claim/:id',
          name: 'review-claim',
          component: () =>
            import(
              '@/views/manager/ReviewClaimView.vue'
            ),
          meta: {
            roles: ['MANAGER'],
          },
        },
        {
          path: '/approved-claims',
          name: 'approved-claims',
          component: () =>
            import(
              '@/views/finance/ApprovedClaimsView.vue'
            ),
          meta: {
            roles: ['FINANCE'],
          },
        },
        {
          path: '/finance/claim/:id',
          name: 'finance-claim-detail',
          component: () =>
            import(
              '@/views/finance/ClaimDetailView.vue'
            ),
          meta: {
            roles: ['FINANCE'],
          },
        },
      ]
    }
  ],
})

router.beforeEach((to) => {
  const roles = keycloak.tokenParsed?.resource_access?.['expense-reimbursement-api']?.roles || []
  if (to.path === '/') {
    // Returning '/' here would redirect to the same page forever
    const defaultRoute = getDefaultRoute(roles)
    return defaultRoute === '/' ? true : defaultRoute
  }

  const requiredRoles = to.meta.roles
  if (!requiredRoles) {
    return true
  }

  const allowed = requiredRoles.some(role => roles.includes(role))
  if (!allowed) {
    return getDefaultRoute(roles)
  }

  return true
})

function getDefaultRoute(roles) {

  if (roles.includes('MANAGER')) {
    return '/pending-claims'
  }

  if (roles.includes('FINANCE')) {
    return '/approved-claims'
  }

  if (roles.includes('EMPLOYEE')) {
    return '/claims'
  }

  return '/'
}

export default router
