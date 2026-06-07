import axios from 'axios'

const api = axios.create({ baseURL: '/api', timeout: 30000 })
api.interceptors.response.use(r => r.data, e => Promise.reject(e))

export default {
  listContents(params) {
    return api.get('/contents', { params })
  },
  getContent(id) {
    return api.get(`/contents/${id}`)
  },
  deleteContent(id) {
    return api.delete(`/contents/${id}`)
  },
  updateContent(id, data) {
    return api.put(`/contents/${id}`, data)
  }
}
