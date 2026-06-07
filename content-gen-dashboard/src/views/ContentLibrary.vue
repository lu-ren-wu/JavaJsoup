<template>
  <div class="content-library">
    <el-card shadow="hover">
      <el-form :inline="true">
        <el-form-item label="标题">
          <el-input v-model="filters.keyword" placeholder="搜索标题" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="平台">
          <el-select v-model="filters.platform" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="p in platforms" :key="p.value" :label="p.label" :value="p.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" placeholder="全部" clearable style="width: 140px">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已生成" value="generated" />
            <el-option label="审核中" value="PENDING_REVIEW" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已发布" value="PUBLISHED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadList">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="hover" style="margin-top: 16px">
      <el-table :data="contents" stripe v-loading="loading" empty-text="暂无内容">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column label="标题" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <a class="title-link" @click="showDetail(row)">{{ row.title }}</a>
          </template>
        </el-table-column>
        <el-table-column prop="platform" label="平台" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ platformLabel(row.platform) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="数据" width="200">
          <template #default="{ row }">
            👁 {{ row.viewCount || 0 }} 👍 {{ row.likeCount || 0 }} 💬 {{ row.commentCount || 0 }}
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="showDetail(row)">查看</el-button>
            <el-button text type="danger" size="small" @click="deleteContent(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="page.current"
        v-model:page-size="page.size"
        :total="page.total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="loadList"
        @size-change="loadList"
        style="margin-top: 16px; justify-content: flex-end; display: flex" />
    </el-card>

    <el-dialog v-model="detailDialog.visible" :title="detailDialog.content?.title" width="800px">
      <div v-if="detailDialog.content">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="ID">{{ detailDialog.content.id }}</el-descriptions-item>
          <el-descriptions-item label="平台">{{ platformLabel(detailDialog.content.platform) }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(detailDialog.content.status)" size="small">
              {{ statusLabel(detailDialog.content.status) }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>
        <h4 style="margin-top: 16px">正文</h4>
        <pre class="body-preview">{{ detailDialog.content.body }}</pre>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import contentApi from '../api/content'

const platforms = [
  { value: 'xiaohongshu', label: '小红书' },
  { value: 'zhihu', label: '知乎' },
  { value: 'weibo', label: '微博' },
  { value: 'toutiao', label: '头条' },
  { value: 'baijia', label: '百家号' },
  { value: 'wechat', label: '微信' }
]

const filters = ref({ keyword: '', platform: '', status: '' })
const contents = ref([])
const loading = ref(false)
const page = ref({ current: 1, size: 20, total: 0 })
const detailDialog = ref({ visible: false, content: null })

onMounted(loadList)

async function loadList() {
  loading.value = true
  try {
    const res = await contentApi.listContents({ ...filters.value, page: page.value.current, size: page.value.size })
    if (res.code === 200) {
      contents.value = res.data.list || []
      page.value.total = res.data.total || 0
    }
  } finally { loading.value = false }
}

function resetFilters() {
  filters.value = { keyword: '', platform: '', status: '' }
  page.value.current = 1
  loadList()
}

function showDetail(row) {
  detailDialog.value = { visible: true, content: row }
}

async function deleteContent(row) {
  try {
    await ElMessageBox.confirm(`确认删除「${row.title}」？`, '警告', { type: 'warning' })
    const res = await contentApi.deleteContent(row.id)
    if (res.code === 200) {
      ElMessage.success('已删除')
      loadList()
    }
  } catch (e) { if (e !== 'cancel') ElMessage.error('删除失败') }
}

function platformLabel(p) { return platforms.find(x => x.value === p)?.label || p }
function statusLabel(s) {
  return { DRAFT: '草稿', generated: '已生成', PENDING_REVIEW: '审核中',
           APPROVED: '已通过', PUBLISHED: '已发布', REJECTED: '已打回' }[s] || s
}
function statusTagType(s) {
  return { DRAFT: 'info', generated: '', PENDING_REVIEW: 'primary',
           APPROVED: 'success', PUBLISHED: 'success', REJECTED: 'danger' }[s] || 'info'
}
function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { hour12: false })
}
</script>

<style scoped>
.content-library { padding: 0; }
.title-link { color: #409EFF; cursor: pointer; }
.title-link:hover { text-decoration: underline; }
.body-preview {
  white-space: pre-wrap;
  word-break: break-word;
  background: #fafafa;
  padding: 12px;
  border-radius: 4px;
  max-height: 400px;
  overflow-y: auto;
  font-family: 'PingFang SC', sans-serif;
  font-size: 14px;
  line-height: 1.7;
}
</style>
