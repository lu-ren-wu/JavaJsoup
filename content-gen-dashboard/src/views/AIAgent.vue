<template>
  <div class="ai-agent">
    <el-row :gutter="16">
      <el-col :span="9">
        <el-card shadow="hover">
          <template #header><span>AI 智能体</span></template>
          <el-form :model="form" label-width="80px" label-position="top">
            <el-form-item label="工作流模板">
              <el-select v-model="form.workflow" style="width: 100%">
                <el-option label="自由模式（FREE）" value="FREE" />
                <el-option label="标准发布（STANDARD_PUBLISH）" value="STANDARD_PUBLISH" />
                <el-option label="质量提升（QUALITY_IMPROVE）" value="QUALITY_IMPROVE" />
                <el-option label="A/B 测试（AB_TEST）" value="AB_TEST" />
                <el-option label="多平台适配（MULTI_PLATFORM）" value="MULTI_PLATFORM" />
              </el-select>
            </el-form-item>
            <el-form-item label="你的目标">
              <el-input v-model="form.goal" type="textarea" :rows="6"
                        placeholder="用自然语言描述你的目标..." />
            </el-form-item>
            <el-form-item label="最大步数">
              <el-slider v-model="form.maxSteps" :min="3" :max="20" show-input />
            </el-form-item>
            <el-button type="primary" size="large" :loading="executing" :disabled="!form.goal.trim()"
                       @click="execute" style="width: 100%">
              {{ executing ? 'Agent 思考中…' : '执行' }}
            </el-button>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="15">
        <el-card v-if="!result" shadow="hover">
          <el-empty description="在左侧输入目标后点击'执行'" />
        </el-card>

        <el-card v-else shadow="hover">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center;">
              <span>执行结果 <el-tag size="small" :type="result.status === 'SUCCESS' ? 'success' : 'warning'">{{ result.status }}</el-tag></span>
              <el-tag size="small">步数 {{ result.totalSteps }} ｜ {{ result.costMs }}ms</el-tag>
            </div>
          </template>
          <el-tabs v-model="resultTab">
            <el-tab-pane label="最终答复" name="answer">
              <div class="final-answer">{{ result.finalAnswer }}</div>
              <div v-if="result.errorMessage" style="margin-top: 12px">
                <el-alert :title="result.errorMessage" type="error" :closable="false" />
              </div>
            </el-tab-pane>
            <el-tab-pane :label="`思考轨迹 (${result.trace?.length || 0})`" name="trace">
              <el-timeline>
                <el-timeline-item v-for="step in result.trace" :key="step.step"
                                   :timestamp="`第 ${step.step} 步`"
                                   :type="step.action?.includes('finalize') ? 'success' : 'primary'">
                  <el-card shadow="never">
                    <div><strong>{{ step.action }}</strong></div>
                    <pre class="trace-code">{{ step.observation }}</pre>
                  </el-card>
                </el-timeline-item>
              </el-timeline>
            </el-tab-pane>
          </el-tabs>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import axios from 'axios'

const api = axios.create({ baseURL: '/api', timeout: 300000 })
api.interceptors.response.use(r => r.data, e => Promise.reject(e))

const form = ref({ workflow: 'FREE', goal: '', maxSteps: 10 })
const executing = ref(false)
const result = ref(null)
const resultTab = ref('answer')

async function execute() {
  if (!form.value.goal.trim()) return ElMessage.warning('请输入目标')
  executing.value = true
  result.value = null
  resultTab.value = 'answer'
  try {
    const res = await api.post('/agent/execute', { ...form.value, operator: 'admin' })
    if (res.code === 200) {
      result.value = res.data
      ElMessage.success('执行完成')
    } else {
      ElMessage.error(res.message)
    }
  } catch (e) {
    ElMessage.error('执行异常: ' + e.message)
  } finally { executing.value = false }
}
</script>

<style scoped>
.ai-agent { padding: 0; }
.final-answer {
  white-space: pre-wrap;
  word-break: break-word;
  background: #fafafa;
  padding: 16px;
  border-radius: 4px;
  line-height: 1.7;
}
.trace-code {
  white-space: pre-wrap;
  word-break: break-word;
  background: #f5f7fa;
  padding: 8px;
  border-radius: 3px;
  font-size: 12px;
  margin: 4px 0 0;
  font-family: monospace;
  max-height: 200px;
  overflow-y: auto;
}
</style>
