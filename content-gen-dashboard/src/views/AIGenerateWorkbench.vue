<template>
  <div class="ai-workbench">
    <el-row :gutter="16">
      <el-col :span="9">
        <el-card shadow="hover">
          <template #header><span>AI 创作配置</span></template>
          <el-form :model="form" label-width="80px" label-position="top">
            <el-form-item label="选题关键词" required>
              <el-input v-model="form.keyword" placeholder="如：夏日穿搭" maxlength="100" show-word-limit />
            </el-form-item>
            <el-form-item label="目标平台" required>
              <el-radio-group v-model="form.platform">
                <el-radio-button value="xiaohongshu">小红书</el-radio-button>
                <el-radio-button value="zhihu">知乎</el-radio-button>
                <el-radio-button value="weibo">微博</el-radio-button>
                <el-radio-button value="toutiao">头条</el-radio-button>
                <el-radio-button value="baijia">百家号</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="目标字数">
              <el-slider v-model="form.wordCount" :min="300" :max="3000" :step="100" show-stops />
            </el-form-item>
            <el-form-item label="额外要求">
              <el-input v-model="form.extra" type="textarea" :rows="3" placeholder="可选补充要求" />
            </el-form-item>
            <el-button type="primary" :loading="loading" :disabled="!form.keyword.trim()" @click="generate" style="width: 100%">
              {{ loading ? '生成中…' : '开始生成' }}
            </el-button>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="15">
        <el-card v-if="!result" shadow="hover">
          <el-empty description="在左侧填配置后点'开始生成'" />
        </el-card>

        <el-card v-else shadow="hover">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center;">
              <span>生成结果</span>
              <div>
                <el-tag v-if="result.fromCache" type="info" size="small">来自缓存</el-tag>
                <el-button size="small" @click="generate">重新生成</el-button>
              </div>
            </div>
          </template>
          <h2 style="margin-top: 0;">{{ result.title || form.keyword }}</h2>
          <el-row :gutter="12" style="margin: 12px 0;" v-if="evaluation">
            <el-col :span="6" v-for="d in scoreCards" :key="d.key">
              <div class="score-card" :class="scoreClass(d.value)">
                <div class="score-label">{{ d.label }}</div>
                <div class="score-value">{{ d.value?.toFixed(1) || '-' }}</div>
              </div>
            </el-col>
          </el-row>
          <div class="body-content">
            <pre>{{ result.content }}</pre>
          </div>
          <div style="margin-top: 12px; text-align: right;">
            <el-button @click="copyContent">复制</el-button>
            <el-button type="primary" @click="submitForReview">提交审核</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import generateApi from '../api/generate'
import reviewApi from '../api/review'

const router = useRouter()

const form = ref({
  keyword: '',
  platform: 'xiaohongshu',
  wordCount: 1000,
  extra: ''
})

const loading = ref(false)
const result = ref(null)
const evaluation = ref(null)

const scoreCards = computed(() => evaluation.value ? [
  { key: 'readability', label: '可读性', value: evaluation.value.readability },
  { key: 'logic', label: '逻辑性', value: evaluation.value.logic },
  { key: 'density', label: '信息密度', value: evaluation.value.density },
  { key: 'overall', label: '综合', value: evaluation.value.overall }
] : [])

async function generate() {
  if (!form.value.keyword.trim()) return ElMessage.warning('请输入关键词')
  loading.value = true
  result.value = null
  evaluation.value = null
  try {
    const res = await generateApi.generateContentAdvanced(form.value.keyword, form.value.platform, {
      style: 'default',
      wordCount: form.value.wordCount,
      extraRequirements: form.value.extra
    })
    if (res.code === 200) {
      result.value = res.data
      ElMessage.success('生成完成')
      runEvaluation()
    } else {
      ElMessage.error(res.message)
    }
  } catch (e) {
    ElMessage.error('生成失败: ' + e.message)
  } finally {
    loading.value = false
  }
}

async function runEvaluation() {
  if (!result.value?.content) return
  try {
    const res = await generateApi.evaluateContent(
      result.value.title || form.value.keyword,
      result.value.content,
      form.value.platform
    )
    if (res.code === 200) evaluation.value = res.data
  } catch (e) { console.warn(e) }
}

function scoreClass(score) {
  if (!score) return ''
  if (score >= 8) return 'excellent'
  if (score >= 6) return 'good'
  return 'poor'
}

function copyContent() {
  if (!result.value?.content) return
  navigator.clipboard.writeText(result.value.content)
    .then(() => ElMessage.success('已复制'))
    .catch(() => ElMessage.error('复制失败'))
}

async function submitForReview() {
  if (!result.value?.contentId) {
    ElMessage.warning('未获取到内容 ID')
    return
  }
  try {
    const res = await reviewApi.submitForReview(result.value.contentId)
    if (res.code === 200) {
      ElMessage.success('已提交审核')
      router.push('/review')
    }
  } catch (e) {
    ElMessage.error('提交失败: ' + e.message)
  }
}
</script>

<style scoped>
.ai-workbench { padding: 0; }
.score-card { padding: 12px; border-radius: 6px; text-align: center; background: #f5f7fa; }
.score-card.excellent { background: #f0f9ff; border: 1px solid #67c23a; }
.score-card.good { background: #fdf6ec; border: 1px solid #e6a23c; }
.score-card.poor { background: #fef0f0; border: 1px solid #f56c6c; }
.score-label { font-size: 12px; color: #909399; }
.score-value { font-size: 22px; font-weight: 600; margin-top: 4px; }
.body-content {
  background: #fafafa;
  padding: 16px;
  border-radius: 4px;
  max-height: 500px;
  overflow-y: auto;
}
.body-content pre {
  white-space: pre-wrap;
  word-break: break-word;
  font-family: 'PingFang SC', sans-serif;
  font-size: 14px;
  line-height: 1.7;
  margin: 0;
}
</style>
