import axios from 'axios'

const api = axios.create({ baseURL: '/api', timeout: 120000 })
api.interceptors.response.use(r => r.data, e => Promise.reject(e))

export default {
  synthesize(data) {
    return api.post('/tts/synthesize', data)
  },
  getVoices() {
    return api.get('/tts/voices')
  }
}
