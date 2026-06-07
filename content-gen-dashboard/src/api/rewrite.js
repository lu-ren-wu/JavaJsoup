import axios from 'axios'

const api = axios.create({ baseURL: '/api', timeout: 120000 })
api.interceptors.response.use(r => r.data, e => Promise.reject(e))

export default {
  rewrite(data) {
    return api.post('/rewrite', data)
  },
  regenerate(contentId, type = 'REWRITE') {
    return api.post(`/rewrite/regenerate/${contentId}`, { type })
  },
  getHistory(contentId) {
    return api.get(`/rewrite/history/${contentId}`)
  }
}
