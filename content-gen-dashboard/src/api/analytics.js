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
  getPerformance(contentId) {
    return api.get(`/analytics/performance/${contentId}`)
  },
  getPlatformOverview(platform, days = 30) {
    return api.get(`/analytics/platform/${platform}`, { params: { days } })
  },
  getTopContent(limit = 10, sortBy = 'view') {
    return api.get('/analytics/top', { params: { limit, sortBy } })
  },
  createABTest(data) {
    return api.post('/analytics/abtest', data)
  },
  concludeABTest(testId) {
    return api.post(`/analytics/abtest/${testId}/conclude`)
  },
  getRunningTests() {
    return api.get('/analytics/abtest/running')
  },
  getROI(contentId) {
    return api.get(`/analytics/roi/${contentId}`)
  },
  getROIOverview() {
    return api.get('/analytics/roi/overview')
  },
  getTopEarning(limit = 10) {
    return api.get('/analytics/top-earning', { params: { limit } })
  }
}
