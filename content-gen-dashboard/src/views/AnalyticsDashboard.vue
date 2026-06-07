<template>
  <div class="analytics">
    <!-- ROI 概览 -->
    <el-row :gutter="20">
      <el-col :span="6" v-for="card in roiCards" :key="card.label">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-value" :style="{ color: card.color }">
            {{ card.value }}
          </div>
          <div class="stat-label">{{ card.label }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 平台表现 -->
    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="12">
        <el-card shadow="hover">
          <template #header><span>平台收益排名</span></template>
          <el-table :data="platformRanking" stripe v-if="platformRanking.length > 0">
            <el-table-column prop="platform" label="平台" width="120" />
            <el-table-column prop="articleCount" label="文章数" width="100" />
            <el-table-column prop="totalRevenue" label="总收益(¥)" width="120">
              <template #default="{ row }">{{ row.totalRevenue?.toFixed(2) }}</template>
            </el-table-column>
            <el-table-column prop="avgRevenue" label="均篇收益(¥)" width="120">
              <template #default="{ row }">{{ row.avgRevenue?.toFixed(2) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="暂无数据" />
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="hover">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center;">
              <span>内容 Top 10</span>
              <el-radio-group v-model="dim" size="small" @change="onDimChange">
                <el-radio-button label="reward">收益</el-radio-button>
                <el-radio-button label="view">阅读</el-radio-button>
                <el-radio-button label="like">点赞</el-radio-button>
              </el-radio-group>
            </div>
          </template>
          <el-table :data="topContents" stripe v-if="topContents.length > 0">
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column prop="platform" label="平台" width="100" />
            <template v-if="dim === 'reward'">
              <el-table-column prop="rewardAmount" label="收益(¥)" width="100" sortable>
                <template #default="{ row }">{{ row.rewardAmount?.toFixed(2) || '0.00' }}</template>
              </el-table-column>
            </template>
            <template v-else-if="dim === 'view'">
              <el-table-column prop="viewCount" label="阅读量" width="100" sortable />
            </template>
            <template v-else>
              <el-table-column prop="likeCount" label="点赞数" width="100" sortable />
            </template>
          </el-table>
          <el-empty v-else description="暂无数据" />
        </el-card>
      </el-col>
    </el-row>

    <!-- A/B 测试 -->
    <el-row :gutter="20" style="margin-top: 20px;">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header>
            <div style="display: flex; justify-content: space-between;">
              <span>进行中的 A/B 测试</span>
              <el-button type="primary" size="small" @click="showNewTestDialog = true">新建测试</el-button>
            </div>
          </template>
          <el-table :data="runningTests" stripe v-if="runningTests.length > 0">
            <el-table-column prop="testId" label="ID" width="100" />
            <el-table-column prop="topic" label="选题" show-overflow-tooltip />
            <el-table-column prop="platform" label="平台" width="100" />
            <el-table-column label="版本数" width="80">
              <template #default="{ row }">{{ row.variants?.length || 0 }}</template>
            </el-table-column>
            <el-table-column prop="createdAt" label="开始时间" width="180" />
          </el-table>
          <el-empty v-else description="暂无进行中的测试" />
        </el-card>
      </el-col>
    </el-row>

    <!-- 新建 A/B 测试对话框 -->
    <el-dialog v-model="showNewTestDialog" title="新建 A/B 测试" width="500px">
      <el-form :model="newTest" label-width="80px">
        <el-form-item label="选题">
          <el-input v-model="newTest.topic" placeholder="输入测试选题" />
        </el-form-item>
        <el-form-item label="平台">
          <el-select v-model="newTest.platform" style="width: 100%">
            <el-option label="微信公众号" value="微信公众号" />
            <el-option label="知乎" value="知乎" />
            <el-option label="头条号" value="头条号" />
          </el-select>
        </el-form-item>
        <el-form-item label="版本 A">
          <el-input v-model="newTest.variantA" type="textarea" :rows="2" placeholder="版本A的内容要点" />
        </el-form-item>
        <el-form-item label="版本 B">
          <el-input v-model="newTest.variantB" type="textarea" :rows="2" placeholder="版本B的内容要点" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showNewTestDialog = false">取消</el-button>
        <el-button type="primary" @click="createTest">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import analyticsApi from '../api/analytics'

const route = useRoute()
const router = useRouter()

const roiCards = ref([
  { label: '总收益', value: '¥0', color: '#67C23A' },
  { label: '总成本', value: '¥0', color: '#F56C6C' },
  { label: '净利润', value: '¥0', color: '#409EFF' },
  { label: 'ROI', value: '0%', color: '#E6A23C' }
])

const platformRanking = ref([])
const topContents = ref([])
const runningTests = ref([])
const showNewTestDialog = ref(false)
const newTest = ref({ topic: '', platform: '知乎', variantA: '', variantB: '' })

// 维度切换：reward（默认）/ view / like
// 从 URL query 读取（?dim=view / ?dim=like），让从 Dashboard 卡片跳转过来时自动对齐
const validDims = ['reward', 'view', 'like']
const dim = ref(validDims.includes(route.query.dim) ? route.query.dim : 'reward')

// 路由变化时（如浏览器前进/后退）同步维度
watch(() => route.query.dim, (q) => {
  const next = validDims.includes(q) ? q : 'reward'
  if (next !== dim.value) {
    dim.value = next
    loadTopContents()
  }
})

async function loadTopContents() {
  try {
    // 后端 getTopContent 支持 sortBy: view/like/reward
    const sortBy = dim.value
    const res = await analyticsApi.getTopContent(10, sortBy)
    if (res.code === 200) topContents.value = res.data || []
  } catch (e) {
    console.error('加载 Top 10 内容失败', e)
  }
}

// 用户手动切换维度时，把 query 同步到 URL（用 replace 避免历史栈污染）
function onDimChange(val) {
  dim.value = val
  loadTopContents()
  router.replace({ path: '/analytics', query: { dim: val } })
}

onMounted(async () => {
  try {
    // ROI 概览
    const roiRes = await analyticsApi.getROIOverview()
    if (roiRes.code === 200 && roiRes.data) {
      const d = roiRes.data
      roiCards.value[0].value = '¥' + (d.totalRevenue || 0).toFixed(2)
      roiCards.value[1].value = '¥' + (d.totalCost || 0).toFixed(2)
      roiCards.value[2].value = '¥' + (d.netProfit || 0).toFixed(2)
      roiCards.value[3].value = (d.roiPercentage || 0).toFixed(1) + '%'
      platformRanking.value = d.platformProfitRanking || []
    }

    // Top 内容（按当前维度）
    await loadTopContents()

    // A/B Tests
    const abRes = await analyticsApi.getRunningTests()
    if (abRes.code === 200) runningTests.value = abRes.data || []

  } catch (e) {
    console.error('加载分析数据失败', e)
  }
})

async function createTest() {
  const { topic, platform, variantA, variantB } = newTest.value
  if (!topic || !variantA || !variantB) {
    ElMessage.warning('请填写完整信息')
    return
  }
  try {
    const res = await analyticsApi.createABTest({ topic, platform, variants: [variantA, variantB] })
    if (res.code === 200) {
      ElMessage.success('测试创建成功')
      showNewTestDialog.value = false
      newTest.value = { topic: '', platform: '知乎', variantA: '', variantB: '' }
      const abRes = await analyticsApi.getRunningTests()
      if (abRes.code === 200) runningTests.value = abRes.data || []
    }
  } catch (e) {
    ElMessage.error('创建失败')
  }
}
</script>

<style scoped>
.stat-card { text-align: center; padding: 20px; }
.stat-value { font-size: 28px; font-weight: bold; }
.stat-label { font-size: 14px; color: #909399; margin-top: 8px; }
</style>
