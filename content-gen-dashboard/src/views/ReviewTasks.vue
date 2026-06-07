<template>
  <div class="review-tasks">
    <el-row :gutter="20">
      <el-col :span="24">
        <el-card shadow="hover">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center;">
              <span>待审核内容</span>
              <el-button type="primary" size="small" @click="loadPending">刷新</el-button>
            </div>
          </template>

          <el-table :data="pendingTasks" stripe empty-text="暂无待审核内容">
            <el-table-column prop="contentId" label="ID" width="80" />
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column prop="statusLabel" label="状态" width="120">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.status)" size="small">
                  {{ row.statusLabel }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="submitTime" label="提交时间" width="180" />
            <el-table-column label="质量评分" width="120">
              <template #default="{ row }">
                <span v-if="row.autoCheckResult" :style="{ color: scoreColor(row.autoCheckResult.qualityScore) }">
                  {{ row.autoCheckResult.qualityScore?.toFixed(1) || '-' }}/10
                </span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button type="success" size="small" @click="approve(row)">通过</el-button>
                <el-button type="danger" size="small" @click="showRejectDialog(row)">打回</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <!-- 打回对话框 -->
    <el-dialog v-model="rejectDialog.visible" title="打回内容" width="400px">
      <el-form>
        <el-form-item label="打回原因">
          <el-input v-model="rejectDialog.reason" type="textarea" :rows="4" placeholder="请输入修改意见" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectDialog.visible = false">取消</el-button>
        <el-button type="danger" @click="confirmReject">确认打回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import reviewApi from '../api/review'

const pendingTasks = ref([])
const rejectDialog = ref({ visible: false, contentId: null, reason: '' })

onMounted(() => {
  loadPending()
})

async function loadPending() {
  try {
    const res = await reviewApi.getPendingReviews()
    if (res.code === 200) {
      pendingTasks.value = res.data || []
    }
  } catch (e) {
    console.error('加载待审核失败', e)
  }
}

async function approve(row) {
  try {
    await ElMessageBox.confirm(`确认通过内容 #${row.contentId}「${row.title}」？`, '确认')
    const res = await reviewApi.approve(row.contentId, 'admin')
    if (res.code === 200) {
      ElMessage.success('审核通过')
      loadPending()
    }
  } catch (e) {
    if (e !== 'cancel') console.error('审核操作失败', e)
  }
}

function showRejectDialog(row) {
  rejectDialog.value = { visible: true, contentId: row.contentId, reason: '' }
}

async function confirmReject() {
  const { contentId, reason } = rejectDialog.value
  if (!reason.trim()) {
    ElMessage.warning('请输入打回原因')
    return
  }
  try {
    const res = await reviewApi.reject(contentId, 'admin', reason)
    if (res.code === 200) {
      ElMessage.success('已打回')
      rejectDialog.value.visible = false
      loadPending()
    }
  } catch (e) {
    console.error('打回操作失败', e)
  }
}

function statusTagType(status) {
  const map = { AUTO_CHECKING: 'warning', AUTO_FAILED: 'danger', PENDING_REVIEW: 'primary', APPROVED: 'success', REJECTED: 'info' }
  return map[status] || 'info'
}

function scoreColor(score) {
  if (!score) return '#909399'
  if (score >= 8) return '#67C23A'
  if (score >= 6) return '#E6A23C'
  return '#F56C6C'
}
</script>
