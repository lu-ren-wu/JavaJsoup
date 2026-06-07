<template>
  <div class="ab-testing">
    <el-row :gutter="16" style="margin-bottom: 16px">
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-value" style="color: #409EFF">{{ stats.RUNNING || 0 }}</div>
          <div class="stat-label">进行中</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-value" style="color: #67c23a">{{ stats.CONCLUDED || 0 }}</div>
          <div class="stat-label">已结束</div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-button type="primary" size="large" :icon="Plus" @click="showCreate = true" style="width: 100%; height: 100%">
          新建 A/B 测试
        </el-button>
      </el-col>
    </el-row>

    <el-card shadow="hover">
      <el-tabs v-model="activeTab" @tab-change="loadTests">
        <el-tab-pane label="进行中" name="RUNNING" />
        <el-tab-pane label="已结束" name="CONCLUDED" />
        <el-tab-pane label="全部" name="" />
      </el-tabs>

      <el-table :data="tests" stripe v-loading="loading" empty-text="暂无测试">
        <el-table-column prop="testId" label="ID" width="100" />
        <el-table-column prop="topic" label="选题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="platform" label="平台" width="100" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ row.testType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变体" width="80">
          <template #default="{ row }">{{ row.variants?.length || 0 }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'RUNNING' ? 'primary' : 'success'" size="small">
              {{ row.status === 'RUNNING' ? '进行中' : '已结束' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="胜出" width="100">
          <template #default="{ row }">
            <span v-if="row.winnerIndex !== null" style="color: #67c23a; font-weight: 600">
              V{{ row.winnerIndex + 1 }}
            </span>
            <span v-else style="color: #909399">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="showDetail(row)">详情</el-button>
            <el-button v-if="row.status === 'RUNNING'" text type="success" size="small" @click="conclude(row)">结束</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="showCreate" title="新建 A/B 测试" width="600px">
      <el-form :model="createForm" label-width="100px">
        <el-form-item label="选题" required>
          <el-input v-model="createForm.topic" placeholder="如：春日穿搭指南" />
        </el-form-item>
        <el-form-item label="平台">
          <el-select v-model="createForm.platform" style="width: 100%">
            <el-option label="小红书" value="xiaohongshu" />
            <el-option label="知乎" value="zhihu" />
            <el-option label="微博" value="weibo" />
            <el-option label="头条" value="toutiao" />
            <el-option label="百家号" value="baijia" />
            <el-option label="微信公众号" value="wechat" />
          </el-select>
        </el-form-item>
        <el-form-item label="测试类型">
          <el-radio-group v-model="createForm.testType">
            <el-radio value="TITLE">标题</el-radio>
            <el-radio value="STYLE">风格</el-radio>
            <el-radio value="TIME">时间</el-radio>
            <el-radio value="CONTENT">内容</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="变体" required>
          <div v-for="(v, i) in createForm.variants" :key="i" class="variant-input">
            <el-input v-model="createForm.variants[i]" :placeholder="`变体 ${i + 1}`">
              <template #prepend>V{{ i + 1 }}</template>
            </el-input>
            <el-button v-if="createForm.variants.length > 2" text type="danger" :icon="Delete"
                       @click="createForm.variants.splice(i, 1)" />
          </div>
          <el-button :icon="Plus" size="small" @click="createForm.variants.push('')">添加变体</el-button>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="createTest">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailDialog.visible" :title="`测试详情 ${detailDialog.test?.testId}`" width="700px">
      <div v-if="detailDialog.test">
        <h4>变体对比</h4>
        <el-table :data="detailDialog.test.variants || []" border>
          <el-table-column label="#" width="60">
            <template #default="{ row }">V{{ row.variantIndex + 1 }}</template>
          </el-table-column>
          <el-table-column label="描述" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="row.variantIndex === detailDialog.test.winnerIndex ? 'winner' : ''">
                {{ row.description }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="views" label="阅读" width="80" />
          <el-table-column prop="likes" label="点赞" width="80" />
          <el-table-column prop="comments" label="评论" width="80" />
        </el-table>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete } from '@element-plus/icons-vue'
import abtestApi from '../api/abtest'

const tests = ref([])
const stats = ref({})
const activeTab = ref('RUNNING')
const loading = ref(false)
const showCreate = ref(false)
const detailDialog = ref({ visible: false, test: null })

const createForm = ref({
  topic: '',
  platform: 'xiaohongshu',
  testType: 'TITLE',
  variants: ['', '']
})

onMounted(loadAll)

async function loadAll() {
  await Promise.all([loadTests(), loadStats()])
}

async function loadTests() {
  loading.value = true
  try {
    const res = await abtestApi.listByStatus(activeTab.value || undefined)
    if (res.code === 200) tests.value = res.data || []
  } finally { loading.value = false }
}

async function loadStats() {
  try {
    const res = await abtestApi.getStats()
    if (res.code === 200) stats.value = res.data || {}
  } catch (e) {}
}

async function createTest() {
  if (!createForm.value.topic) return ElMessage.warning('请输入选题')
  const variants = createForm.value.variants.filter(v => v.trim())
  if (variants.length < 2) return ElMessage.warning('至少 2 个变体')

  try {
    const res = await abtestApi.createTest({
      ...createForm.value,
      variants,
      operator: 'admin'
    })
    if (res.code === 200) {
      ElMessage.success(`创建成功: ${res.data.testId}`)
      showCreate.value = false
      createForm.value = { topic: '', platform: 'xiaohongshu', testType: 'TITLE', variants: ['', ''] }
      loadAll()
    }
  } catch (e) {
    ElMessage.error('创建失败: ' + e.message)
  }
}

async function showDetail(row) {
  try {
    const res = await abtestApi.getTest(row.testId)
    if (res.code === 200) detailDialog.value = { visible: true, test: res.data }
  } catch (e) { ElMessage.error('加载失败') }
}

async function conclude(row) {
  try {
    await ElMessageBox.confirm(`确认结束 ${row.testId}？`, '确认', { type: 'warning' })
  } catch { return }
  const res = await abtestApi.conclude(row.testId)
  if (res.code === 200) {
    const winner = res.data.winnerIndex !== null ? `V${res.data.winnerIndex + 1}` : '无'
    ElMessage.success(`胜出版本: ${winner}`)
    loadAll()
  }
}
</script>

<style scoped>
.ab-testing { padding: 0; }
.stat-card { text-align: center; padding: 16px 0; }
.stat-value { font-size: 28px; font-weight: bold; }
.stat-label { font-size: 13px; color: #909399; margin-top: 4px; }
.variant-input { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.winner { color: #67c23a; font-weight: 600; }
</style>
