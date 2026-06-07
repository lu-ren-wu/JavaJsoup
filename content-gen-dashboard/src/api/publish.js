import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000
})

api.interceptors.response.use(
  response => response.data,
  error => Promise.reject(error)
)

export default {
  publish(params) {
    return api.post('/publish/content', params)
  },
  publishMulti(params) {
    return api.post('/publish/content/multi', params)
  },
  schedule(params) {
    return api.post('/publish/schedule', params)
  },
  getSchedules() {
    return api.get('/publish/schedule')
  },
  cancelSchedule(taskId) {
    return api.delete(`/publish/schedule/${taskId}`)
  },
  getPlatforms() {
    return api.get('/publish/platforms')
  },
  validatePlatform(platform) {
    return api.get(`/publish/platforms/validate?platform=${platform}`)
  }
}