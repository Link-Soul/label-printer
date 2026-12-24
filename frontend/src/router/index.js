import { createRouter, createWebHistory } from 'vue-router';

const routes = [
  { path: '/', redirect: '/templates' },
  {
    path: '/templates',
    name: 'LabelTemplates',
    component: () => import('@/views/label-template/index.vue'),
    meta: { title: '模板管理' },
  },
  {
    path: '/print',
    name: 'LabelPrint',
    component: () => import('@/views/label-print/index.vue'),
    meta: { title: '面单打印' },
  },
  { path: '/:pathMatch(.*)*', redirect: '/templates' },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
});

router.afterEach((to) => {
  if (to.meta && to.meta.title) {
    document.title = `${to.meta.title} · 面单打印服务`;
  }
});

export default router;
