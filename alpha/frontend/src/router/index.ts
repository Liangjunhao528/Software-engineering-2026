import { createRouter, createWebHistory } from "vue-router";
import { useAuth } from "../stores/auth";
const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: () => ({ top: 0 }),
  routes: [
    {
      path: "/login",
      component: () => import("../views/LoginView.vue"),
      meta: { public: true, title: "登录" },
    },
    {
      path: "/",
      component: () => import("../layouts/AppLayout.vue"),
      children: [
        {
          path: "",
          component: () => import("../views/HomeView.vue"),
          meta: { title: "工作台" },
        },
        {
          path: "meetings",
          component: () => import("../views/MeetingListView.vue"),
          meta: { title: "会议空间" },
        },
        {
          path: "meetings/new",
          component: () => import("../views/MeetingCreateView.vue"),
          meta: { title: "新建会议" },
        },
        {
          path: "meetings/:id",
          component: () => import("../views/MeetingDetailView.vue"),
          meta: { title: "会议详情" },
        },
        {
          path: "admin",
          component: () => import("../views/admin/AdminStatsView.vue"),
          meta: { admin: true, title: "管理后台" },
        },
        {
          path: "403",
          component: () => import("../views/ForbiddenView.vue"),
          meta: { title: "访问受限" },
        },
        {
          path: ":pathMatch(.*)*",
          component: () => import("../views/NotFoundView.vue"),
          meta: { title: "页面不存在" },
        },
      ],
    },
  ],
});
router.beforeEach((to) => {
  const auth = useAuth();
  if (to.meta.public) return auth.token ? "/" : true;
  if (!auth.token) return { path: "/login", query: { redirect: to.fullPath } };
  if (to.meta.admin && !auth.isAdmin) return "/403";
  return true;
});
router.afterEach((to) => {
  document.title = `${to.meta.title || "工作台"} · 声动议行`;
});
export default router;
