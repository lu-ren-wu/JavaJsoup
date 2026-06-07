<template>
  <el-container class="app-container">
    <el-aside width="220px">
      <div class="logo">内容生成系统</div>
      <el-menu
        v-model:opendss="openeds"
        :default-active="$route.path"
        router
        background-color="#304156"
        text-color="#bfcbd9"
        active-text-color="#409EFF">

        <!-- 概览 -->
        <el-sub-menu index="overview">
          <template #title><span>📊 概览</span></template>
          <el-menu-item index="/dashboard">
            <el-icon><Odometer /></el-icon><span>仪表盘</span>
          </el-menu-item>
          <el-menu-item index="/tasks">
            <el-icon><Clock /></el-icon><span>任务监控</span>
          </el-menu-item>
        </el-sub-menu>

        <!-- 内容创作 -->
        <el-sub-menu index="creation">
          <template #title><span>✍️ 内容创作</span></template>
          <el-menu-item index="/keywords">
            <el-icon><Key /></el-icon><span>选题管理</span>
          </el-menu-item>
          <el-menu-item index="/hotspot">
            <el-icon><Aim /></el-icon><span>热点数据</span>
          </el-menu-item>
          <el-menu-item index="/ai-generate">
            <el-icon><MagicStick /></el-icon><span>AI 生成</span>
          </el-menu-item>
          <el-menu-item index="/agent">
            <el-icon><MagicStick /></el-icon><span>AI 智能体</span>
          </el-menu-item>
          <el-menu-item index="/contents">
            <el-icon><Document /></el-icon><span>内容库</span>
          </el-menu-item>
          <el-menu-item index="/tts">
            <el-icon><Microphone /></el-icon><span>语音合成</span>
          </el-menu-item>
        </el-sub-menu>

        <!-- 内容运营 -->
        <el-sub-menu index="operation">
          <template #title><span>🚀 内容运营</span></template>
          <el-menu-item index="/review">
            <el-icon><EditPen /></el-icon><span>内容审核</span>
          </el-menu-item>
          <el-menu-item index="/publish">
            <el-icon><Promotion /></el-icon><span>发布中心</span>
          </el-menu-item>
        </el-sub-menu>

        <!-- 数据分析 -->
        <el-sub-menu index="analytics">
          <template #title><span>📈 数据分析</span></template>
          <el-menu-item index="/analytics">
            <el-icon><DataAnalysis /></el-icon><span>数据分析</span>
          </el-menu-item>
          <el-menu-item index="/abtest">
            <el-icon><Aim /></el-icon><span>A/B 测试</span>
          </el-menu-item>
          <el-menu-item index="/revenue">
            <el-icon><Money /></el-icon><span>收益报表</span>
          </el-menu-item>
        </el-sub-menu>

        <!-- 系统 -->
        <el-sub-menu index="system">
          <template #title><span>⚙️ 系统</span></template>
          <el-menu-item index="/config">
            <el-icon><Setting /></el-icon><span>系统配置</span>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header>
        <div class="header-title">{{ $route.meta.title || '管理后台' }}</div>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  Odometer, MagicStick, Document, Key, EditPen, Promotion,
  Aim, Microphone, DataAnalysis, Clock, Money, Setting
} from '@element-plus/icons-vue'

// 路由 → 所属分组的映射
const routeToGroup = {
  '/dashboard':   'overview',
  '/tasks':       'overview',
  '/keywords':    'creation',
  '/hotspot':     'creation',
  '/ai-generate': 'creation',
  '/agent':       'creation',
  '/contents':    'creation',
  '/tts':         'creation',
  '/review':      'operation',
  '/publish':     'operation',
  '/analytics':   'analytics',
  '/abtest':      'analytics',
  '/revenue':     'analytics',
  '/config':      'system'
}

// 默认全部折叠；进入某个路由时自动展开其所在分组
const openeds = ref([])
const route = useRoute()
watch(
  () => route.path,
  (path) => {
    const group = routeToGroup[path]
    if (group && !openeds.value.includes(group)) {
      openeds.value = [...openeds.value, group]
    }
  },
  { immediate: true }
)
</script>

<style>
* { margin: 0; padding: 0; box-sizing: border-box; }
html, body, #app { height: 100%; }
.app-container { height: 100%; }
.el-aside { background-color: #304156; overflow-y: auto; }
.el-aside::-webkit-scrollbar { width: 4px; }
.el-aside::-webkit-scrollbar-thumb { background: rgba(255, 255, 255, 0.1); border-radius: 2px; }
.logo {
  height: 60px; line-height: 60px; text-align: center;
  color: #fff; font-size: 18px; font-weight: bold;
  border-bottom: 1px solid rgba(255, 255, 255, 0.05);
}
.el-header { background: #fff; display: flex; align-items: center; box-shadow: 0 1px 4px rgba(0,0,0,0.1); }
.header-title { font-size: 18px; font-weight: 500; }
.el-main { background: #f0f2f5; padding: 20px; }

/* sub-menu 标题样式微调：让 emoji 跟文字间距更自然 */
.el-sub-menu__title { font-weight: 500; letter-spacing: 0.3px; }
</style>
