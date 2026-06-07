<template>
  <div class="system-config">
    <!-- 顶部 toolbar -->
    <el-card shadow="never" style="margin-bottom: 16px;">
      <div class="toolbar">
        <div>
          <h2 style="margin: 0;">⚙️ 系统配置</h2>
          <div style="color: #909399; font-size: 13px; margin-top: 4px;">
            管理 API Key、平台凭证、媒体与缓存等运行时配置 · 修改后<strong>立即生效</strong>（部分路径类配置下次发布时应用）
          </div>
        </div>
        <div>
          <el-button @click="reloadAll">
            <el-icon style="margin-right: 4px;"><Refresh /></el-icon>重新加载
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 加载状态 -->
    <div v-if="loading && groups.length === 0" style="text-align: center; padding: 40px;">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span style="margin-left: 8px;">加载中...</span>
    </div>

    <!-- 分组卡片 -->
    <el-card
      v-for="g in groups"
      :key="g.group"
      shadow="hover"
      style="margin-bottom: 16px;"
    >
      <template #header>
        <div class="card-header">
          <span>
            <strong>{{ g.label }}</strong>
            <el-tag size="small" type="info" style="margin-left: 8px;">
              {{ g.items.length }} 项
            </el-tag>
          </span>
        </div>
      </template>

      <el-table :data="g.items" stripe>
        <el-table-column label="字段" min-width="220">
          <template #default="{ row }">
            <div style="display: flex; align-items: center;">
              <strong>{{ row.label }}</strong>
              <el-tooltip v-if="row.description" :content="row.description" placement="top">
                <el-icon style="margin-left: 6px; color: #909399;"><QuestionFilled /></el-icon>
              </el-tooltip>
              <el-tag v-if="row.isAdvanced" size="small" type="warning" style="margin-left: 6px;">高级</el-tag>
            </div>
            <div style="color: #909399; font-size: 12px; margin-top: 2px;">
              <code>{{ row.key }}</code>
              <span v-if="row.valueType" style="margin-left: 6px;">[{{ row.valueType }}]</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="当前值" min-width="280">
          <template #default="{ row }">
            <el-input
              v-if="row.valueType === 'boolean'"
              v-model="row._editValue"
              type="select"
              placeholder="请选择"
              style="width: 140px;"
            >
              <el-option label="true" :value="true" />
              <el-option label="false" :value="false" />
            </el-input>
            <el-input
              v-else-if="row.isSecret"
              v-model="row._editValue"
              type="password"
              show-password
              :placeholder="getSecretPlaceholder(row)"
              style="width: 100%;"
            />
            <el-input
              v-else-if="row.valueType === 'int' || row.valueType === 'double'"
              v-model.number="row._editValue"
              type="number"
              :step="row.valueType === 'double' ? 0.1 : 1"
              style="width: 100%;"
            />
            <el-input
              v-else
              v-model="row._editValue"
              :placeholder="row.value"
              style="width: 100%;"
            />
          </template>
        </el-table-column>

        <el-table-column label="去开通" width="120" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.registerUrl"
              type="primary"
              link
              size="small"
              @click="openRegister(row.registerUrl, row.label)"
            >
              去开通 ↗
            </el-button>
            <span v-else style="color: #c0c4cc;">—</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="120" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
              type="primary"
              size="small"
              :loading="row._saving"
              :disabled="!isDirty(row)"
              @click="saveOne(row)"
            >
              保存
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-empty v-if="!loading && groups.length === 0" description="暂无配置" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh, Loading, QuestionFilled
} from '@element-plus/icons-vue'
import configApi from '../api/config'

const groups = ref([])
const loading = ref(false)

function isDirty(row) {
  if (row._editValue === undefined || row._editValue === null) return false
  // 敏感字段：输入框为空时不允许保存，避免把已有密钥误清空；
  // 同时不与已遮蔽的 row.value 比较——否则未改动时也会被判为脏。
  if (row.isSecret) {
    return String(row._editValue).length > 0
  }
  return String(row._editValue) !== String(row.value)
}

function getSecretPlaceholder(row) {
  if (row.value) {
    return `已设置: ${row.value}（输入新值覆盖保存；输入框为空时保存按钮禁用）`
  }
  return '请输入密钥'
}

function openRegister(url, label) {
  if (!url) return
  ElMessageBox.confirm(
    `即将跳转到【${label}】的官方控制台申请页面。\n\n确定打开吗？`,
    '去开通',
    { confirmButtonText: '打开', cancelButtonText: '取消', type: 'info' }
  ).then(() => {
    window.open(url, '_blank', 'noopener,noreferrer')
  }).catch(() => {})
}

async function loadAll() {
  loading.value = true
  try {
    const res = await configApi.listAll()
    if (res.code === 200) {
      groups.value = (res.data || []).map(g => ({
        group: g.group,
        label: g.label,
        items: g.items.map(it => ({
          ...it,
          _editValue: coerceForEdit(it),
          _saving: false
        }))
      }))
    } else {
      ElMessage.error(res.message || '加载配置失败')
    }
  } catch (e) {
    console.error('加载配置失败', e)
    ElMessage.error('加载配置失败: ' + (e?.message || '网络异常'))
  } finally {
    loading.value = false
  }
}

function coerceForEdit(item) {
  if (item.valueType === 'boolean') {
    return item.value === 'true' || item.value === true
  }
  if (item.valueType === 'int' || item.valueType === 'double') {
    if (item.value === '' || item.value === null || item.value === undefined) return null
    return Number(item.value)
  }
  // 敏感字段：不要把后端返回的遮蔽字符串（如 "yo****ey"）预填到输入框，
  // 否则用户在原值后追加字符保存，会把遮蔽字符串当成真值写回数据库。
  // 保留空输入，让用户必须显式输入新值；原值通过 placeholder 提示。
  if (item.isSecret) {
    return ''
  }
  return item.value || ''
}

async function saveOne(row) {
  row._saving = true
  try {
    const valueToSave = row.valueType === 'boolean'
      ? String(row._editValue)
      : (row._editValue === null || row._editValue === undefined ? '' : String(row._editValue))
    const res = await configApi.update(row.key, { value: valueToSave })
    if (res.code === 200) {
      // 更新本地显示值（敏感字段保持遮蔽）
      row.value = row.isSecret ? '****' : valueToSave
      // 若是当前行的原始 value 因 secret 被遮蔽，存一下真实值到 _editValue 用于后续 diff
      if (row.isSecret) {
        row._lastSaved = valueToSave
      }
      ElMessage.success(`${row.label} 已保存`)
    } else {
      ElMessage.error(res.message || '保存失败')
    }
  } catch (e) {
    console.error('保存配置失败', e)
    ElMessage.error('保存失败: ' + (e?.message || '网络异常'))
  } finally {
    row._saving = false
  }
}

async function reloadAll() {
  loading.value = true
  try {
    await configApi.reload()
    ElMessage.success('已触发重载')
    await loadAll()
  } catch (e) {
    ElMessage.error('重载失败')
    loading.value = false
  }
}

onMounted(() => {
  loadAll()
})
</script>

<style scoped>
.system-config { padding: 0; }
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.card-header { display: flex; justify-content: space-between; align-items: center; }
</style>
