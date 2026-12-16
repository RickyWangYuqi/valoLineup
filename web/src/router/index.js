import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  { path: '/', name: 'home', component: () => import('@/views/HomeView.vue') },
  { path: '/lineups', name: 'lineups', component: () => import('@/views/LineupListView.vue') },
  { path: '/lineups/:id', name: 'lineup', component: () => import('@/views/LineupDetailView.vue') },
  {
    path: '/collections',
    name: 'collections',
    component: () => import('@/views/CollectionView.vue'),
    meta: { auth: true }
  },
  { path: '/submit', name: 'submit', component: () => import('@/views/SubmitView.vue'), meta: { auth: true } },
  {
    path: '/submissions',
    name: 'submissions',
    component: () => import('@/views/SubmissionsView.vue'),
    meta: { auth: true }
  },
  { path: '/points', name: 'points', component: () => import('@/views/PointsView.vue'), meta: { auth: true } },
  { path: '/mall', name: 'mall', component: () => import('@/views/MallView.vue'), meta: { auth: true } },
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue') },
  {
    path: '/admin',
    component: () => import('@/views/admin/AdminLayout.vue'),
    meta: { admin: true },
    children: [
      { path: '', redirect: '/admin/dashboard' },
      { path: 'dashboard', name: 'admin-dashboard', component: () => import('@/views/admin/DashboardView.vue') },
      { path: 'lineups', name: 'admin-lineups', component: () => import('@/views/admin/LineupsView.vue') },
      { path: 'maps', name: 'admin-maps', component: () => import('@/views/admin/MapsView.vue') },
      { path: 'review', name: 'admin-review', component: () => import('@/views/admin/ReviewView.vue') },
      { path: 'recheck', name: 'admin-recheck', component: () => import('@/views/admin/RecheckView.vue') },
      { path: 'users', name: 'admin-users', component: () => import('@/views/admin/UsersView.vue') },
      { path: 'goods', name: 'admin-goods', component: () => import('@/views/admin/GoodsView.vue') },
      { path: 'expired', redirect: '/admin/recheck' }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, saved) {
    if (saved && ['lineups', 'home', 'collections', 'lineup'].includes(to.name)) {
      const ready = to.name + '-ready'
      return new Promise((resolve) => {
        const finish = () => {
          clearTimeout(timer)
          window.removeEventListener(ready, finish)
          resolve(router.currentRoute.value === to ? saved : false)
        }
        const timer = setTimeout(finish, 3000)
        window.addEventListener(ready, finish)
      })
    }
    if (to.name === 'lineups' && from.name === 'lineups') return false
    return { top: 0 }
  }
})

router.beforeEach((to) => {
  const user = useUserStore()
  if (to.meta.auth && !user.logged) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin) {
    if (!user.logged) return { path: '/login', query: { redirect: to.fullPath } }
    if (!user.isAdmin) return { path: '/' }
  }
  if (to.path === '/login' && user.logged) {
    return { path: '/' }
  }
  return true
})

export default router
