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
  getPlatforms() {
    return api.get('/hotspot/platforms')
  },
  getSummary() {
    return api.get('/hotspot/summary')
  },
  getList(params) {
    return api.get('/hotspot/list', { params })
  },
  crawlAll() {
    return api.post('/hotspot/crawl/all')
  },
  crawlPlatform(platform) {
    return api.post(`/hotspot/crawl/${platform}`)
  }
}