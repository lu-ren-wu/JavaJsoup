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
  // 分组列出（is_secret 字段值已遮蔽为 "****"）
  listAll:    ()       => api.get('/config'),
  // 取单个 group
  getGroup:   (name)   => api.get(`/config/group/${name}`),
  // 取单条明文（v1 无鉴权，admin 排障用）
  getRaw:     (key)    => api.get(`/config/raw/${encodeURIComponent(key)}`),
  // 更新单条配置
  update:     (key, body) => api.put(`/config/${encodeURIComponent(key)}`, body),
  // 手动触发 reload（兜底轮询之外立刻生效）
  reload:     ()       => api.post('/config/reload')
}
