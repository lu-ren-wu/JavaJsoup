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
  generate(params) {
    return api.post('/generate/content', params)
  },
  generateAdvanced(params) {
    return api.post('/generate/content/advanced', params)
  },
  generateWithTemplate(params) {
    return api.post('/generate/content/template', params)
  },
  getTemplates() {
    return api.get('/generate/templates')
  },
  saveTemplate(template) {
    return api.post('/generate/templates', template)
  },
  deleteTemplate(name) {
    return api.delete(`/generate/templates/${name}`)
  },
  clearCache() {
    return api.delete('/generate/cache')
  }
}