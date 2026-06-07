<template>
  <div class="dashboard">
    <el-row :gutter="20">
      <el-col :span="6" v-for="(card, index) in statCards" :key="index">
        <el-card
          shadow="hover"
          class="stat-card"
          :class="{ 'is-clickable': card.link }"
          @click="card.link && $router.push(card.link)">
          <div class="stat-icon" :style="{ background: card.color }">
            <el-icon :size="24"><component :is="card.icon" /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="16">
        <el-card shadow="hover">
          <template #header><span>每日发布趋势</span></template>
          <div ref="dailyChartRef" style="height: 300px;"></div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="hover">
          <template #header><span>平台分布</span></template>
          <div ref="platformChartRef" style="height: 300px;"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header>
            <span>热门内容 TOP 5</span>
            <el-button style="float: right;" type="primary" size="small" @click="$router.push('/tasks')">查看更多</el-button>
          </template>
          <el-table :data="topContents" stripe>
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column prop="platform" label="平台" width="120" />
            <el-table-column prop="viewCount" label="阅读" width="100" sortable />
            <el-table-column prop="likeCount" label="点赞" width="100" sortable />
            <el-table-column prop="rewardAmount" label="收益" width="100" sortable />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import * as echarts from 'echarts'
import { Document,View,Star,Money } from '@element-plus/icons-vue'
import statsApi from '../api/stats'

const statCards = ref([
  { label: '总内容数', value: 0, icon: Document, color: '#409EFF', link: '/contents' },
  { label: '总阅读量', value: 0, icon: View,     color: '#67C23A', link: { path: '/analytics', query: { dim: 'view' } } },
  { label: '总点赞数', value: 0, icon: Star,     color: '#E6A23C', link: { path: '/analytics', query: { dim: 'like' } } },
  { label: '总收益',   value: '¥0', icon: Money, color: '#F56C6C', link: '/revenue' }
])

const topContents = ref([])
const dailyChartRef = ref(null)
const platformChartRef = ref(null)
let dailyChart = null
let platformChart = null

onMounted(async () => {
  try {
    const res = await statsApi.getDashboard()
    if (res.code === 200 && res.data) {
      const d = res.data
      statCards.value[0].value = d.totalContent || 0
      statCards.value[1].value = d.totalViewCount || 0
      statCards.value[2].value = d.totalLikeCount || 0
      statCards.value[3].value = '¥' + (d.totalReward || 0).toFixed(2)
    }

    const platformRes = await statsApi.getAllPlatformStats()
    if (platformRes.code === 200 && platformRes.data) {
      renderPlatformChart(platformRes.data)
    }

    const dailyRes = await statsApi.getDailyStats({ days: 7 })
    if (dailyRes.code === 200 && dailyRes.data) {
      renderDailyChart(dailyRes.data)
    }

    const topRes = await statsApi.getTopContents({ limit: 5, sortBy: 'view' })
    if (topRes.code === 200 && topRes.data) {
      topContents.value = topRes.data
    }
  } catch (e) {
    console.error('加载仪表盘数据失败', e)
  }

  dailyChart = echarts.init(dailyChartRef.value)
  platformChart = echarts.init(platformChartRef.value)
})

function renderDailyChart(data) {
  const categories = []
  const series = {}
  for (const [platform, list] of Object.entries(data)) {
    list.forEach(item => {
      if (!categories.includes(item.date)) categories.push(item.date)
      if (!series[platform]) series[platform] = []
      series[platform].push(item.publishCount)
    })
  }

  dailyChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: Object.keys(series) },
    xAxis: { type: 'category', data: categories },
    yAxis: { type: 'value' },
    series: Object.entries(series).map(([name, data]) => ({ name, type: 'line', data }))
  })
}

function renderPlatformChart(data) {
  platformChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { orient: 'vertical', left: 'left' },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      avoidLabelOverlap: false,
      data: data.map(p => ({ name: p.platform, value: p.totalPublish }))
    }]
  })
}
</script>

<style scoped>
.stat-card { display: flex; align-items: center; padding: 20px; transition: transform 0.2s; }
.stat-card.is-clickable { cursor: pointer; }
.stat-card.is-clickable:hover { transform: translateY(-2px); }
.stat-icon { width: 60px; height: 60px; border-radius: 8px; display: flex; align-items: center; justify-content: center; color: #fff; margin-right: 15px; }
.stat-value { font-size: 24px; font-weight: bold; }
.stat-label { color: #909399; font-size: 14px; margin-top: 5px; }
</style>