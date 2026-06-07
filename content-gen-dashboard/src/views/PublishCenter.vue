<template>
  <div class="publish-center">
    <el-row :gutter="16">
      <el-col :span="14">
        <el-card shadow="hover">
          <template #header><span>待发布内容（已通过审核）</span></template>
          <el-input v-model="search" placeholder="搜索内容" clearable size="small" style="margin-bottom: 12px" />
          <el-table :data="filteredContents" stripe highlight-current-row
                    @current-change="onSelect" v-loading="loading" max-height="500"
                    empty-text="没有可发布的内容">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column label="标题" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="title-text">{{ row.title }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="platform" label="平台" width="100" />
            <el-table-column label="质量分" width="80">
              <template #default="{ row }">
                <el-tag v-if="row.qualityScore" :type="row.qualityScore >= 7 ? 'success' : 'warning'" size="small">
                  {{ row.qualityScore?.toFixed(1) }}
                </el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :span="10">
        <el-card shadow="hover">
          <template #header><span>发布配置</span></template>
          <div v-if="!selected" class="empty-hint">
            <el-empty description="请先在左侧选择内容" :image-size="100" />
          </div>
          <div v-else>
            <el-alert :title="`已选择：${selected.title}`" type="info" :closable="false" show-icon style="margin-bottom: 12px" />

            <el-form label-width="80px">
              <el-form-item label="发布模式">
                <el-radio-group v-model="form.mode">
                  <el-radio-button value="image">图文</el-radio-button>
                  <el-radio-button value="video">视频</el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="目标平台">
                <el-checkbox-group v-model="form.platforms">
                  <el-checkbox v-for="p in availablePlatforms" :key="p.value" :value="p.value">{{ p.label }}</el-checkbox>
                </el-checkbox-group>
              </el-form-item>
              <el-form-item v-if="form.mode === 'video'" label="视频路径" required>
                <el-input v-model="form.videoPath" placeholder="绝对路径，如 /data/v.mp4" />
              </el-form-item>
              <el-form-item v-if="form.mode === 'image'" label="图片路径" required>
                <el-input v-model="form.imagesText" type="textarea" :rows="3" placeholder="每行一个绝对路径" />
              </el-form-item>
              <el-form-item label="发布方式">
                <el-radio-group v-model="form.publishMode">
                  <el-radio value="now">立即</el-radio>
                  <el-radio value="schedule">定时</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-button type="primary" size="large" :icon="Promotion"
                         :loading="publishing" :disabled="!canPublish" @click="doPublish" style="width: 100%">
                {{ publishing ? '发布中…' : '发布' }}
              </el-button>
            </el-form>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card v-if="publishResults.length" shadow="hover" style="margin-top: 16px">
      <template #header><span>发布结果</span></template>
      <el-table :data="publishResults" stripe>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatTime(row.time) }}</template>
        </el-table-column>
        <el-table-column prop="platform" label="平台" width="100" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.success ? 'success' : 'danger'" size="small">
              {{ row.success ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="消息" min-width="200" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Promotion } from '@element-plus/icons-vue'
import contentApi from '../api/content'
import reviewApi from '../api/review'
import publishApi from '../api/publish'

const platforms = [
  { value: 'wechat', label: '微信' },
  { value: 'zhihu', label: '知乎' },
  { value: 'toutiao', label: '头条' },
  { value: 'xiaohongshu', label: '小红书' },
  { value: 'weibo', label: '微博' },
  { value: 'baijia', label: '百家号' },
  { value: 'douyin', label: '抖音' },
  { value: 'bilibili', label: 'B 站' }
]

const availablePlatforms = platforms

const contents = ref([])
const selected = ref(null)
const search = ref('')
const loading = ref(false)
const publishing = ref(false)
const publishResults = ref([])

const form = ref({
  mode: 'image',
  platforms: [],
  videoPath: '',
  imagesText: '',
  publishMode: 'now'
})

const filteredContents = computed(() => {
  if (!search.value) return contents.value
  const kw = search.value.toLowerCase()
  return contents.value.filter(c => c.title?.toLowerCase().includes(kw))
})

const canPublish = computed(() => {
  if (!selected.value || !form.value.platforms.length) return false
  if (form.value.mode === 'video' && !form.value.videoPath) return false
  if (form.value.mode === 'image' && !form.value.imagesText.trim()) return false
  return true
})

onMounted(async () => {
  try {
    const res = await reviewApi.listByStatus('APPROVED')
    if (res.code === 200) contents.value = res.data || []
  } catch (e) { console.warn(e) }
})

function onSelect(row) {
  selected.value = row
  if (row?.platform && !form.value.platforms.includes(row.platform)) {
    form.value.platforms = [row.platform]
  }
}

async function doPublish() {
  if (!canPublish.value) return ElMessage.warning('请选择内容和平台')
  publishing.value = true
  try {
    for (const platform of form.value.platforms) {
      const params = {
        platform,
        accountId: 'default',
        mode: form.value.mode
      }
      if (form.value.mode === 'video') {
        params.videoPath = form.value.videoPath
      } else {
        params.imagePaths = form.value.imagesText.split('\n').map(s => s.trim()).filter(Boolean)
      }
      try {
        const res = await publishApi.publishNow({
          ...params,
          title: selected.value.title,
          content: selected.value.body,
          contentId: selected.value.id
        })
        publishResults.value.unshift({
          time: new Date(),
          platform: platformLabel(platform),
          success: res.code === 200,
          message: res.code === 200 ? (res.data?.message || '成功') : res.message
        })
      } catch (e) {
        publishResults.value.unshift({
          time: new Date(), platform: platformLabel(platform), success: false, message: e.message
        })
      }
    }
    ElMessage.success('发布完成')
  } finally { publishing.value = false }
}

function platformLabel(p) { return platforms.find(x => x.value === p)?.label || p }
function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN', { hour12: false })
}
</script>

<style scoped>
.publish-center { padding: 0; }
.empty-hint { padding: 40px 0; }
.title-text { font-weight: 500; }
</style>
