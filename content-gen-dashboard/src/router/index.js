import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', redirect: '/dashboard' },
  { path: '/dashboard',       component: () => import('../views/Dashboard.vue'),          meta: { title: '仪表盘' } },
  { path: '/ai-generate',     component: () => import('../views/AIGenerateWorkbench.vue'), meta: { title: 'AI 生成' } },
  { path: '/contents',        component: () => import('../views/ContentLibrary.vue'),    meta: { title: '内容库' } },
  { path: '/keywords',        component: () => import('../views/KeywordConfig.vue'),      meta: { title: '选题管理' } },
  { path: '/review',          component: () => import('../views/ReviewTasks.vue'),        meta: { title: '内容审核' } },
  { path: '/publish',         component: () => import('../views/PublishCenter.vue'),      meta: { title: '发布中心' } },
  { path: '/analytics',       component: () => import('../views/AnalyticsDashboard.vue'), meta: { title: '数据分析' } },
  { path: '/tasks',           component: () => import('../views/TaskMonitor.vue'),         meta: { title: '任务监控' } },
  { path: '/revenue',         component: () => import('../views/RevenueDashboard.vue'),   meta: { title: '收益报表' } },
  { path: '/tts',             component: () => import('../views/TtsStudio.vue'),          meta: { title: '语音合成' } },
  { path: '/agent',           component: () => import('../views/AIAgent.vue'),            meta: { title: 'AI 智能体' } },
  { path: '/abtest',          component: () => import('../views/ABTesting.vue'),          meta: { title: 'A/B 测试' } },
  { path: '/config',          component: () => import('../views/SystemConfig.vue'),       meta: { title: '系统配置' } },
  { path: '/hotspot',         component: () => import('../views/HotspotList.vue'),        meta: { title: '热点数据' } }
]

export default createRouter({
  history: createWebHistory(),
  routes
})
