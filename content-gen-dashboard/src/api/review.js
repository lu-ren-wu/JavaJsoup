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
  submitForReview(contentId) {
    return api.post(`/review/submit/${contentId}`)
  },
  approve(contentId, reviewer) {
    return api.post(`/review/${contentId}/approve`, null, { params: { reviewer } })
  },
  reject(contentId, reviewer, reason) {
    return api.post(`/review/${contentId}/reject`, null, { params: { reviewer, reason } })
  },
  getPendingReviews() {
    return api.get('/review/pending')
  },
  getReviewStatus(contentId) {
    return api.get(`/review/status/${contentId}`)
  }
}
