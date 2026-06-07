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
  // 选题
  listTopics(status, platform) {
    const params = {}
    if (status) params.status = status
    if (platform) params.platform = platform
    return api.get('/topics', { params })
  },
  getTopic(id) {
    return api.get(`/topics/${id}`)
  },
  createTopic(topic) {
    return api.post('/topics', topic)
  },
  updateTopic(id, topic) {
    return api.put(`/topics/${id}`, topic)
  },
  deleteTopic(id) {
    return api.delete(`/topics/${id}`)
  },

  // AI 推荐
  getRecommendations(count = 5) {
    return api.get('/topics/recommendations', { params: { count } })
  },
  applyRecommendations(suggestions) {
    return api.post('/topics/recommendations/apply', suggestions)
  },

  // 行业热词
  getHotWords(category = 'all', count = 50) {
    return api.get('/topics/hotwords', { params: { category, count } })
  },
  refreshHotWords() {
    return api.post('/topics/hotwords/refresh')
  },
  createTopicsFromHotWords(words, platform = '通用') {
    return api.post('/topics/hotwords/create-topics', { words, platform })
  },
  getHotWordSources() {
    return api.get('/topics/hotwords/sources')
  },

  // 统计
  getStats() {
    return api.get('/topics/stats')
  }
}
