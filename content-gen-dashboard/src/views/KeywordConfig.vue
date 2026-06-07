<template>
  <div class="topic-manager">
    <!-- 1. 行业热词看板 -->
    <el-card shadow="hover">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center;">
          <span>
            🔥 行业热词
            <el-tag size="small" type="info" style="margin-left: 8px;">
              {{ sourceCount }} 个数据源
            </el-tag>
          </span>
          <div>
            <el-select v-model="hotwordCategory" size="small" style="width: 120px; margin-right: 10px;">
              <el-option label="全部分类" value="all" />
              <el-option label="科技" value="科技" />
              <el-option label="教育" value="教育" />
              <el-option label="生活" value="生活" />
              <el-option label="时尚" value="时尚" />
              <el-option label="美食" value="美食" />
              <el-option label="财经" value="财经" />
              <el-option label="健康" value="健康" />
            </el-select>
            <el-button size="small" @click="refreshHotWords">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="hotWords" stripe empty-text="暂无热词数据，点击「刷新」获取">
        <el-table-column label="热度" width="80">
          <template #default="{ row }">
            <el-tag :type="heatLevel(row.heatScore)" size="small">{{ row.heatScore }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="word" label="热词" min-width="200" />
        <el-table-column prop="category" label="分类" width="100" />
        <el-table-column prop="sources" label="来源" width="160">
          <template #default="{ row }">
            <el-tag v-for="s in row.sources" :key="s" size="small" style="margin-right: 4px;">{{ s }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="createTopicFromWord(row)">建选题</el-button>
            <el-button size="small" @click="quickGenerate(row.word)">生成</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="hotWords.length > 0" style="margin-top: 15px;">
        <el-button type="success" size="small" @click="batchCreateTopics">
          一键创建 {{ selectedTopics.length }} 个选题
        </el-button>
      </div>
    </el-card>

    <!-- 2. 选题列表 -->
    <el-card shadow="hover" style="margin-top: 20px;">
      <template #header>
        <div style="display: flex; justify-content: space-between;">
          <span>📋 选题管理</span>
          <div>
            <el-button size="small" @click="showCreateDialog = true">新建选题</el-button>
            <el-button size="small" @click="showAiRecommend = true">AI 推荐选题</el-button>
          </div>
        </div>
      </template>

      <el-table :data="topics" stripe empty-text="暂无选题，从上方热词建选题或手动创建">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="title" label="选题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="targetPlatform" label="目标平台" width="110" />
        <el-table-column prop="sourceType" label="来源" width="100">
          <template #default="{ row }">
            <el-tag :type="sourceTypeTag(row.sourceType)" size="small">
              {{ row.sourceType === 'MANUAL' ? '手动' : row.sourceType === 'AI_RECOMMEND' ? 'AI推荐' : row.sourceType === 'HOTWORD' ? '热词' : row.sourceType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="heatScore" label="热度" width="80" sortable />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="generateFromTopic(row)">生成内容</el-button>
            <el-button size="small" @click="deleteTopic(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- AI 推荐弹窗 -->
    <el-dialog v-model="showAiRecommend" title="AI 选题推荐" width="700px">
      <el-table :data="aiSuggestions" stripe v-if="aiSuggestions.length > 0">
        <el-table-column prop="title" label="标题" min-width="200" />
        <el-table-column prop="suggestedPlatform" label="平台" width="100" />
        <el-table-column prop="keywords" label="关键词" width="150">
          <template #default="{ row }">{{ row.keywords?.join(', ') }}</template>
        </el-table-column>
        <el-table-column prop="heatScore" label="推荐指数" width="100" sortable />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="applyAiSuggestion(row)">采纳</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="暂无推荐，请稍后再试" />
      <template #footer>
        <el-button @click="showAiRecommend = false">关闭</el-button>
        <el-button type="primary" @click="loadAiRecommendations">刷新推荐</el-button>
      </template>
    </el-dialog>

    <!-- 新建选题弹窗 -->
    <el-dialog v-model="showCreateDialog" title="新建选题" width="500px">
      <el-form :model="newTopic" label-width="80px">
        <el-form-item label="选题标题">
          <el-input v-model="newTopic.title" placeholder="输入选题标题" />
        </el-form-item>
        <el-form-item label="目标平台">
          <el-select v-model="newTopic.targetPlatform" style="width: 100%">
            <el-option label="通用" value="通用" />
            <el-option label="微信公众号" value="微信公众号" />
            <el-option label="知乎" value="知乎" />
            <el-option label="头条号" value="头条号" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="newTopic.description" type="textarea" :rows="3" placeholder="选题背景/写作角度" />
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="newTopic.keywords" placeholder="逗号分隔的关键词" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" @click="doCreateTopic">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import topicApi from '../api/topic'
import generateApi from '../api/generate'

// --- 热词 ---
const hotWords = ref([])
const hotwordCategory = ref('all')
const sourceCount = ref(0)
const selectedTopics = computed(() => hotWords.value.filter(w => w.heatScore > 80))

async function refreshHotWords() {
  try {
    const res = await topicApi.getHotWords(hotwordCategory.value, 50)
    if (res.code === 200) hotWords.value = res.data || []

    const srcRes = await topicApi.getHotWordSources()
    if (srcRes.code === 200) sourceCount.value = srcRes.data?.length || 0
  } catch (e) {
    console.error('加载热词失败', e)
  }
}

function heatLevel(score) {
  if (score >= 85) return 'danger'
  if (score >= 70) return 'warning'
  return 'info'
}

async function createTopicFromWord(row) {
  try {
    const res = await topicApi.createTopicsFromHotWords([row.word], '通用')
    if (res.code === 200) {
      ElMessage.success(`选题「${row.word}」已创建`)
      loadTopics()
    }
  } catch (e) {
    ElMessage.error('创建选题失败')
  }
}

async function batchCreateTopics() {
  const words = hotWords.value.filter(w => w.heatScore > 80).map(w => w.word)
  if (words.length === 0) { ElMessage.warning('没有热度足够的热词'); return }
  try {
    const res = await topicApi.createTopicsFromHotWords(words.slice(0, 10), '通用')
    if (res.code === 200) {
      ElMessage.success(`批量创建 ${res.data?.length || 0} 个选题`)
      loadTopics()
    }
  } catch (e) {
    ElMessage.error('批量创建失败')
  }
}

function quickGenerate(word) {
  generateForm.keyword = word
  showGenerateDialog.value = true
}

// --- 选题列表 ---
const topics = ref([])

async function loadTopics() {
  try {
    const res = await topicApi.listTopics()
    if (res.code === 200) topics.value = res.data || []
  } catch (e) {
    console.error('加载选题失败', e)
  }
}

function statusTag(status) {
  const map = { DRAFT: 'info', ASSIGNED: 'warning', GENERATED: 'primary', PUBLISHED: 'success', ARCHIVED: 'default' }
  return map[status] || 'info'
}

function statusLabel(status) {
  const map = { DRAFT: '草稿', ASSIGNED: '进行中', GENERATED: '已生成', PUBLISHED: '已发布', ARCHIVED: '已归档' }
  return map[status] || status
}

function sourceTypeTag(type) {
  return type === 'MANUAL' ? '' : type === 'AI_RECOMMEND' ? 'warning' : 'success'
}

// --- AI 推荐 ---
const showAiRecommend = ref(false)
const aiSuggestions = ref([])

async function loadAiRecommendations() {
  try {
    const res = await topicApi.getRecommendations(5)
    if (res.code === 200) aiSuggestions.value = res.data || []
  } catch (e) {
    console.error('加载AI推荐失败', e)
  }
}

async function applyAiSuggestion(suggestion) {
  try {
    const res = await topicApi.applyRecommendations([suggestion])
    if (res.code === 200) {
      ElMessage.success(`已采纳: ${suggestion.title}`)
      loadTopics()
    }
  } catch (e) {
    ElMessage.error('采纳失败')
  }
}

// --- 新建选题 ---
const showCreateDialog = ref(false)
const newTopic = ref({ title: '', targetPlatform: '通用', description: '', keywords: '' })

async function doCreateTopic() {
  if (!newTopic.value.title.trim()) { ElMessage.warning('请输入选题标题'); return }
  try {
    const res = await topicApi.createTopic(newTopic.value)
    if (res.code === 200) {
      ElMessage.success('选题创建成功')
      showCreateDialog.value = false
      newTopic.value = { title: '', targetPlatform: '通用', description: '', keywords: '' }
      loadTopics()
    }
  } catch (e) {
    ElMessage.error('创建失败')
  }
}

// --- 一键生成 ---
const showGenerateDialog = ref(false)
const generateForm = ref({ keyword: '', platform: '知乎', template: '' })

async function generateFromTopic(row) {
  generateForm.value.keyword = row.title
  generateForm.value.platform = row.targetPlatform || '知乎'
  try {
    const res = await generateApi.generateWithTemplate({
      keyword: generateForm.value.keyword,
      template: generateForm.value.platform,
      platform: generateForm.value.platform
    })
    if (res.code === 200) ElMessage.success(`内容生成成功: ${row.title}`)
    else ElMessage.error(res.message || '生成失败')
  } catch (e) {
    ElMessage.error('生成失败')
  }
}

async function deleteTopic(id) {
  try {
    await ElMessageBox.confirm('确认删除该选题？', '确认')
    const res = await topicApi.deleteTopic(id)
    if (res.code === 200) {
      ElMessage.success('已删除')
      loadTopics()
    }
  } catch (e) {
    if (e !== 'cancel') console.error('删除失败', e)
  }
}

onMounted(() => {
  refreshHotWords()
  loadTopics()
})
</script>

<style scoped>
.el-card { margin-bottom: 16px; }
</style>
