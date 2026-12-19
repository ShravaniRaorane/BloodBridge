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
  return error?.response?.data?.message
    || error?.response?.data?.error
    || error?.message
    || 'Something went wrong. Please try again.'
}
