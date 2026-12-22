import axios from 'axios'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8081',
  headers: { 'Content-Type': 'application/json' },
})

let accessToken = null
export function setAccessToken(token) {
  accessToken = token || null
}

api.interceptors.request.use((config) => {
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      window.dispatchEvent(new Event('bloodbridge:unauthorized'))
    }
    const requestUrl = error.config?.url
    let isAdminRequest = requestUrl?.startsWith('/api/admin')
    if (requestUrl) {
      try {
        const path = new URL(requestUrl, error.config?.baseURL || window.location.origin).pathname
        isAdminRequest = path === '/api/admin' || path.startsWith('/api/admin/')
      } catch {
        isAdminRequest = requestUrl.startsWith('/api/admin')
      }
    }
    if (error.response?.status === 403 && isAdminRequest) {
      window.dispatchEvent(new Event('bloodbridge:admin-forbidden'))
    }
    return Promise.reject(error)
  },
)

export function getErrorMessage(error) {
  const status = error?.response?.status
  const serverMessage = error?.response?.data?.message || error?.response?.data?.error
  if (serverMessage && !/^(forbidden|access denied|unauthorized)$/i.test(serverMessage)) {
    return serverMessage
  }
  if (status === 401) return 'Your session has expired. Please sign in again.'
  if (status === 403) return 'You do not have permission to perform this action.'
  if (status === 429) return 'Too many requests. Please wait a moment and try again.'
  if (error?.code === 'ERR_NETWORK' || (!error?.response && error?.message === 'Network Error')) {
    return 'Unable to reach BloodBridge. Check your connection and try again.'
  }
  if (status >= 500) return 'BloodBridge is temporarily unavailable. Please try again.'
  return error?.message || 'Something went wrong. Please try again.'
}
