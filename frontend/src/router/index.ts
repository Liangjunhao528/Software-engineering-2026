import { createRouter, createWebHistory } from 'vue-router';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue'),
      meta: { public: true }
    },
    {
      path: '/',
      name: 'home',
      component: () => import('../views/HomeView.vue')
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/'
    }
  ]
});

router.beforeEach((to) => {
  const token = localStorage.getItem('token');
  const isPublic = Boolean(to.meta.public);

  if (isPublic) {
    if (token && to.path === '/login') {
      return '/';
    }
    return true;
  }

  if (!token) {
    return { path: '/login', query: { redirect: to.fullPath } };
  }
  return true;
});

export default router;
