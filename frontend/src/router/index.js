import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  routes: [
    {
      path: '/',
      name: 'home',
      component: () => import('@/App.vue'),
    },
    {
      path: '/claims',
      name: 'claims',
      component: () =>
        import(
          '@/views/employee/ClaimsView.vue'
        ),
    },
    {
      path: '/claim/new',
      name: 'create-claim',
      component: () =>
        import(
          '@/views/employee/CreateClaimView.vue'
        ),
    },
    {
      path: '/claims/:id',
      name: 'claim-detail',
      component: () =>
        import(
          '@/views/employee/ClaimDetailView.vue'
        ),
    },
    {
      path: '/claims/:id/edit',
      name: 'edit-claim',
      component: () =>
        import(
          '@/views/employee/EditClaimView.vue'
        ),
    },
    {
      path: '/pending-claims',
      name: 'pending-claims',
      component: () =>
        import(
          '@/views/manager/PendingClaimsView.vue'
        ),
    },
    {
      path: '/review-claim/:id',
      name: 'review-claim',
      component: () =>
        import(
          '@/views/manager/ReviewClaimView.vue'
        ),
    },
    {
      path: '/approved-claims',
      name: 'approved-claims',
      component: () =>
        import(
          '@/views/finance/ApprovedClaimsView.vue'
        ),
    },
    {
      path: '/finance/claim/:id',
      name: 'claim-detail',
      component: () =>
        import(
          '@/views/finance/ClaimDetailView.vue'
        ),
    },
  ],
})

export default router
