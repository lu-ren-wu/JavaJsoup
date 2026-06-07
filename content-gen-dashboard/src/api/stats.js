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
  getDashboard() {
    return api.get('/stats/dashboard')
  },
  getPlatformStats(platform) {
    return api.get(`/stats/platform/${platform}`)
  },
  getAllPlatformStats() {
    return api.get('/stats/platform')
  },
  getDailyStats(params) {
    return api.get('/stats/daily', { params })
  },
  getTopContents(params) {
    return api.get('/stats/top', { params })
  },
  getRevenueStats() {
    return api.get('/stats/revenue')
  },
  refreshStats(platform) {
    return api.post(`/stats/refresh/${platform}`)
  }
}