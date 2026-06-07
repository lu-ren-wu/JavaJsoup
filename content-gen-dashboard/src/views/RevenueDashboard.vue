<template>
  <div class="revenue-dashboard">
    <el-row :gutter="20">
      <el-col :span="8">
        <el-card shadow="hover" class="revenue-card">
          <div class="revenue-value">¥{{ totalRevenue }}</div>
          <div class="revenue-label">总收入</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="hover" class="revenue-card">
          <div class="revenue-value">{{ topPlatform }}</div>
          <div class="revenue-label">最赚钱平台</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="hover" class="revenue-card">
          <div class="revenue-value">{{ totalPublish }}</div>
          <div class="revenue-label">总发布数</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="12">
        <el-card shadow="hover">
          <template #header><span>各平台收益分布</span></template>
          <div ref="revenueChartRef" style="height: 300px;"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover">
          <template #header><span>各平台发布量</span></template>
          <div ref="publishChartRef" style="height: 300px;"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header><span>平台收益明细</span></template>
          <el-table :data="platformStats" stripe>
            <el-table-column prop="platform" label="平台" width="150" />
            <el-table-column prop="totalPublish" label="发布数" width="120" sortable />
            <el-table-column prop="totalView" label="总阅读" width="120" sortable />
            <el-table-column prop="avgView" label="平均阅读" width="120" sortable />
            <el-table-column prop="totalLike" label="总点赞" width="120" sortable />
            <el-table-column prop="totalReward" label="收益" width="120" sortable>
              <template #default="{ row }">
                ¥{{ row.totalReward.toFixed(2) }}
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header><span>每日收益趋势</span></template>
          <div ref="dailyTrendRef" style="height: 300px;"></div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import * as echarts from 'echarts'
import statsApi from '../api/stats'

const totalRevenue = ref(0)
const topPlatform = ref('-')
const totalPublish = ref(0)
const platformStats = ref([])
const revenueChartRef = ref(null)
const publishChartRef = ref(null)
const dailyTrendRef = ref(null)
let revenueChart = null
let publishChart = null
let dailyTrendChart = null

onMounted(() => {
  loadData()
})

async function loadData() {
  try {
    const revenueRes = await statsApi.getRevenueStats()
    if (revenueRes.code === 200 && revenueRes.data) {
      totalRevenue.value = (revenueRes.data.totalRevenue || 0).toFixed(2)
      topPlatform.value = revenueRes.data.topPlatform || '-'
    }

    const platformRes = await statsApi.getAllPlatformStats()
    if (platformRes.code === 200 && platformRes.data) {
      platformStats.value = platformRes.data
      totalPublish.value = platformRes.data.reduce((sum, p) => sum + p.totalPublish, 0)
      renderCharts(platformRes.data)
    }

    const dailyRes = await statsApi.getDailyStats({ days: 30 })
    if (dailyRes.code === 200) {
      renderDailyTrend(dailyRes.data)
    }
  } catch (e) {
    console.error('加载数据失败', e)
  }

  revenueChart = echarts.init(revenueChartRef.value)
  publishChart = echarts.init(publishChartRef.value)
  dailyTrendChart = echarts.init(dailyTrendRef.value)
}

function renderCharts(data) {
  revenueChart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      data: data.map(p => ({ name: p.platform, value: p.totalReward }))
    }]
  })

  publishChart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: data.map(p => p.platform) },
    yAxis: { type: 'value' },
    series: [{ type: 'bar', data: data.map(p => p.totalPublish) }]
  })
}

function renderDailyTrend(data) {
  const categories = []
  const seriesData = {}
  for (const [platform, list] of Object.entries(data)) {
    list.forEach(item => {
      if (!categories.includes(item.date)) categories.push(item.date)
      if (!seriesData[platform]) seriesData[platform] = []
      const idx = categories.indexOf(item.date)
      seriesData[platform][idx] = item.viewCount
    })
  }

  dailyTrendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: Object.keys(seriesData) },
    xAxis: { type: 'category', data: categories },
    yAxis: { type: 'value' },
    series: Object.entries(seriesData).map(([name, data]) => ({ name, type: 'line', data }))
  })
}
</script>

<style scoped>
.revenue-card { text-align: center; padding: 30px 0; }
.revenue-value { font-size: 32px; font-weight: bold; color: #409EFF; }
.revenue-label { color: #909399; margin-top: 10px; }
</style>