<template>
  <div class="task-monitor">
    <el-card shadow="hover">
      <template #header>
        <span>定时任务</span>
        <el-button style="float: right;" type="primary" size="small" @click="showScheduleDialog = true">创建任务</el-button>
      </template>
      <el-table :data="tasks" stripe>
        <el-table-column prop="taskId" label="任务ID" width="150" />
        <el-table-column prop="platform" label="平台" width="120" />
        <el-table-column prop="title" label="内容标题" show-overflow-tooltip />
        <el-table-column prop="scheduledTime" label="计划发布时间" width="180">
          <template #default="{ row }">
            {{ new Date(row.scheduledTime).toLocaleString() }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'pending' ? 'warning' : row.status === 'success' ? 'success' : 'info'">
              {{ row.status === 'pending' ? '待执行' : row.status === 'success' ? '已完成' : '已取消' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button type="danger" size="small" @click="cancelTask(row.taskId)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="hover" style="margin-top: 20px;">
      <template #header><span>发布记录</span></template>
      <el-table :data="publishRecords" stripe>
        <el-table-column prop="articleId" label="文章ID" width="150" />
        <el-table-column prop="platform" label="平台" width="120" />
        <el-table-column prop="title" label="标题" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'success' ? 'success' : 'danger'">
              {{ row.status === 'success' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="publishTime" label="发布时间" width="180">
          <template #default="{ row }">
            {{ row.publishTime ? new Date(row.publishTime).toLocaleString() : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="articleUrl" label="链接" width="200">
          <template #default="{ row }">
            <a v-if="row.articleUrl" :href="row.articleUrl" target="_blank">查看</a>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="showScheduleDialog" title="创建定时任务" width="500px">
      <el-form :model="scheduleForm" label-width="100px">
        <el-form-item label="平台">
          <el-select v-model="scheduleForm.platform" placeholder="选择平台">
            <el-option v-for="p in platforms" :key="p" :label="p" :value="p" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="scheduleForm.title" placeholder="输入内容标题" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="scheduleForm.content" type="textarea" rows="4" placeholder="输入内容" />
        </el-form-item>
        <el-form-item label="发布时间">
          <el-date-picker v-model="scheduleForm.scheduledTime" type="datetime" placeholder="选择时间" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showScheduleDialog = false">取消</el-button>
        <el-button type="primary" @click="createTask">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import publishApi from '../api/publish'

const platforms = ['微信公众号', '头条号', '小红书', '知乎', '百家号', '微博', '抖音', 'B站', '快手']
const tasks = ref([])
const publishRecords = ref([])
const showScheduleDialog = ref(false)
const scheduleForm = ref({ platform: '', title: '', content: '', scheduledTime: null })

onMounted(() => {
  loadSchedules()
})

async function loadSchedules() {
  try {
    const res = await publishApi.getSchedules()
    if (res.code === 200 && res.data) {
      tasks.value = res.data
    }
  } catch (e) {
    console.error('加载任务失败', e)
  }
}

async function createTask() {
  if (!scheduleForm.value.platform || !scheduleForm.value.title || !scheduleForm.value.scheduledTime) {
    ElMessage.warning('请填写完整信息')
    return
  }
  try {
    const res = await publishApi.schedule({
      platform: scheduleForm.value.platform,
      title: scheduleForm.value.title,
      content: scheduleForm.value.content,
      scheduledTime: new Date(scheduleForm.value.scheduledTime).getTime()
    })
    if (res.code === 200) {
      ElMessage.success('任务创建成功')
      showScheduleDialog.value = false
      loadSchedules()
    }
  } catch (e) {
    ElMessage.error('创建失败')
  }
}

async function cancelTask(taskId) {
  try {
    const res = await publishApi.cancelSchedule(taskId)
    if (res.code === 200) {
      ElMessage.success('任务已取消')
      loadSchedules()
    }
  } catch (e) {
    ElMessage.error('取消失败')
  }
}
</script>