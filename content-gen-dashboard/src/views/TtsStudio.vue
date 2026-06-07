<template>
  <div class="tts-studio">
    <el-row :gutter="16">
      <el-col :span="10">
        <el-card shadow="hover" class="input-card">
          <template #header><span>文本输入</span></template>
          <el-form :model="form" label-width="80px">
            <el-form-item label="文本">
              <el-input v-model="form.text" type="textarea" :rows="10"
                        placeholder="输入要转换为语音的文字（≤ 2000 字）"
                        maxlength="2000" show-word-limit />
              <div class="form-hint">字符: {{ form.text.length }} ｜ 预计: {{ estimate(form.text) }}s</div>
            </el-form-item>
            <el-form-item label="音色">
              <el-select v-model="form.voice" style="width: 100%">
                <el-option v-for="(label, v) in voices" :key="v" :label="`${label} (${v})`" :value="v" />
              </el-select>
            </el-form-item>
            <el-form-item label="语速">
              <el-slider v-model="form.speed" :min="0.5" :max="2.0" :step="0.1" show-input />
            </el-form-item>
            <el-form-item label="音量">
              <el-slider v-model="form.volume" :min="0" :max="100" :step="5" show-input />
            </el-form-item>
            <el-button type="primary" size="large" :loading="synthesizing" :disabled="!form.text.trim()"
                       @click="synthesize" style="width: 100%">
              {{ synthesizing ? '合成中…' : '开始合成' }}
            </el-button>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card shadow="hover">
          <template #header><span>音频预览</span></template>
          <div v-if="!lastResult" class="empty-preview">
            <el-icon :size="60" color="#c0c4cc"><Microphone /></el-icon>
            <p>合成后将在此显示播放器</p>
          </div>
          <div v-else>
            <audio :src="lastResult.audioUrl" controls autoplay style="width: 100%"></audio>
            <el-descriptions :column="2" border size="small" style="margin-top: 12px">
              <el-descriptions-item label="文件大小">{{ formatSize(lastResult.fileSizeBytes) }}</el-descriptions-item>
              <el-descriptions-item label="预计时长">{{ (lastResult.durationMs / 1000).toFixed(1) }}s</el-descriptions-item>
              <el-descriptions-item label="引擎">
                <el-tag size="small" :type="lastResult.provider === 'ALIYUN' ? 'success' : 'warning'">
                  {{ lastResult.provider === 'ALIYUN' ? '阿里云' : 'Mock' }}
                </el-tag>
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Microphone } from '@element-plus/icons-vue'
import ttsApi from '../api/tts'

const form = ref({
  text: '今天给大家分享一个非常实用的技巧。人工智能正在改变内容创作的方式。',
  voice: 'zhimiao_emo',
  speed: 1.0,
  volume: 50
})

const voices = ref({})
const synthesizing = ref(false)
const lastResult = ref(null)

onMounted(loadVoices)

async function loadVoices() {
  try {
    const res = await ttsApi.getVoices()
    if (res.code === 200) voices.value = res.data
  } catch (e) { console.warn(e) }
}

async function synthesize() {
  if (!form.value.text.trim()) return ElMessage.warning('请输入文本')
  synthesizing.value = true
  lastResult.value = null
  try {
    const res = await ttsApi.synthesize(form.value)
    if (res.code === 200) {
      lastResult.value = res.data
      ElMessage.success('合成成功')
    } else {
      ElMessage.error(res.message)
    }
  } catch (e) {
    ElMessage.error('合成失败: ' + e.message)
  } finally {
    synthesizing.value = false
  }
}

function estimate(text) {
  if (!text) return 0
  let cn = 0
  for (const c of text) if (c >= '一' && c <= '鿿') cn++
  return (cn / 4).toFixed(1)
}

function formatSize(bytes) {
  if (!bytes || bytes < 1024) return (bytes || 0) + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}
</script>

<style scoped>
.tts-studio { padding: 0; }
.input-card { min-height: 600px; }
.form-hint { font-size: 12px; color: #909399; margin-top: 4px; }
.empty-preview {
  text-align: center;
  padding: 60px 0;
  color: #c0c4cc;
}
.empty-preview p { margin-top: 12px; font-size: 13px; }
</style>
