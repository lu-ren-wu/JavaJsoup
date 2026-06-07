<template>
  <div class="hotspot-list">
    <el-card shadow="hover">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center;">
          <span>🔥 热点数据列表（tb_hotspot）</span>
          <div>
            <el-tag size="small" type="info" style="margin-right: 10px;">
              共 {{ total }} 条
            </el-tag>
            <el-button size="small" @click="loadData">刷新</el-button>
          </div>
        </div>
      </template>

      <!-- 过滤区 -->
      <el-form :inline="true" :model="filter" class="filter-form">
        <el-form-item label="平台">
          <el-input v-model="filter.platform" placeholder="如 抖音 / 微博" clearable style="width: 160px;" />
        </el-form-item>
        <el-form-item label="关键词聚类">
          <el-input v-model="filter.keywordCluster" placeholder="模糊匹配" clearable style="width: 180px;" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 130px;">
            <el-option label="待处理" value="pending" />
            <el-option label="已使用" value="used" />
            <el-option label="已忽略" value="ignored" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" size="small" @click="onSearch">查询</el-button>
          <el-button size="small" @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 表格 -->
      <el-table
        :data="items"
        stripe
        v-loading="loading"
        empty-text="暂无热点数据"
        style="margin-top: 10px;">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
        <el-table-column prop="platform" label="平台" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ row.platform || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="keywordCluster" label="关键词聚类" min-width="140" show-overflow-tooltip />
        <el-table-column prop="heatScore" label="热度" width="90" sortable>
          <template #default="{ row }">
            <el-tag :type="heatTag(row.heatScore)" size="small">{{ row.heatScore ?? 0 }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sourceUrl" label="来源链接" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <a v-if="row.sourceUrl" :href="row.sourceUrl" target="_blank" style="color: #409EFF;">
              {{ row.sourceUrl }}
            </a>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="crawlTime" label="抓取时间" width="170">
          <template #default="{ row }">{{ formatDate(row.crawlTime) }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :page-sizes="[10, 20, 50, 100]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        background
        style="margin-top: 16px; justify-content: flex-end; display: flex;"
        @size-change="loadData"
        @current-change="loadData" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import hotspotApi from '../api/hotspot'

const items = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)

const filter = reactive({
  platform: '',
  keywordCluster: '',
  status: ''
})

async function loadData() {
  loading.value = true
  try {
    const res = await hotspotApi.getList({
      platform: filter.platform || undefined,
      keywordCluster: filter.keywordCluster || undefined,
      status: filter.status || undefined,
      page: page.value,
      size: size.value
    })
    if (res.code === 200 && res.data) {
      items.value = res.data.items || []
      total.value = res.data.total || 0
    } else {
      ElMessage.error(res.message || '加载失败')
    }
  } catch (e) {
    console.error('加载热点数据失败', e)
    ElMessage.error('加载热点数据失败')
  } finally {
    loading.value = false
  }
}

function onSearch() {
  page.value = 1
  loadData()
}

function onReset() {
  filter.platform = ''
  filter.keywordCluster = ''
  filter.status = ''
  page.value = 1
  loadData()
}

function heatTag(score) {
  if (score == null) return 'info'
  if (score >= 80) return 'danger'
  if (score >= 50) return 'warning'
  return 'info'
}

function statusTag(status) {
  if (status === 'used') return 'success'
  if (status === 'ignored') return 'info'
  return 'warning'  // pending 或空
}

function statusLabel(status) {
  if (status === 'used') return '已使用'
  if (status === 'ignored') return '已忽略'
  return '待处理'
}

/**
 * 把后端返回的时间统一格式化为 YYYY-MM-DD HH:mm:ss。
 * 支持：ISO 字符串（"2026-06-01T12:55:31.366318" / "2026-06-01T12:55:31"）、
 *      Jackson 数组形式 [year, month, day, hour, minute, second, nano]、
 *      以及毫秒/秒级时间戳。
 */
function formatDate(value) {
  if (value == null || value === '') return '-'
  try {
    let d
    if (Array.isArray(value)) {
      // Jackson 默认数组形式：[year, month, day, hour, minute, second, nano]
      const [y, mo, da, h = 0, mi = 0, s = 0] = value
      d = new Date(y, (mo || 1) - 1, da || 1, h, mi, s)
    } else if (typeof value === 'number') {
      d = new Date(value)
    } else {
      // ISO 字符串：把 "T" 换空格、截掉小数秒
      const s = String(value).replace('T', ' ').replace(/\..*$/, '').replace(/-/g, '/')
      d = new Date(s)
    }
    if (isNaN(d.getTime())) return value
    const pad = n => String(n).padStart(2, '0')
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ` +
           `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
  } catch {
    return value
  }
}

onMounted(loadData)
</script>

<style scoped>
.hotspot-list { padding: 0; }
.filter-form { margin-bottom: 4px; }
</style>
