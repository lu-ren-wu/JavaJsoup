import axios from 'axios'

const api = axios.create({ baseURL: '/api', timeout: 30000 })
api.interceptors.response.use(r => r.data, e => Promise.reject(e))

export default {
  createTest(data) {
    return api.post('/abtest', data)
  },
  listByStatus(status) {
    return api.get('/abtest/list', { params: { status } })
  },
  getTest(testId) {
    return api.get(`/abtest/${testId}`)
  },
  conclude(testId) {
    return api.post(`/abtest/${testId}/conclude`)
  },
  recordData(testId, index, data) {
    return api.post(`/abtest/${testId}/variants/${index}/record`, data)
  },
  getStats() {
    return api.get('/abtest/stats')
  }
}
