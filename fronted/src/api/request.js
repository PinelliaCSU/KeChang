import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

// 创建 axios 实例
const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

let authRedirecting = false

// 请求拦截器：添加 Token
request.interceptors.request.use(
  config => {
    const userStore = useUserStore()
    if (userStore.token) {
      authRedirecting = false
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  error => Promise.reject(error)
)

// 响应拦截器：统一错误处理
request.interceptors.response.use(
  response => {
    const payload = response.data
    if (payload && typeof payload.code === 'number' && payload.code !== 200) {
      const message = payload.message || '请求失败'
      ElMessage.error(message)
      return Promise.reject({ response: { ...response, data: payload }, message })
    }
    return response
  },
  error => {
    const { response } = error
    if (response) {
      switch (response.status) {
        case 401:
          if (useUserStore().token && !authRedirecting) {
            authRedirecting = true
            useUserStore().clearLoginData()
            if (router.currentRoute.value.path !== '/login') {
              ElMessage.error('登录已过期，请重新登录')
              router.replace('/login')
            }
          }
          break
        case 403:
          ElMessage.error('权限不足，无法访问该资源')
          break
        case 404:
          ElMessage.error('请求的资源不存在')
          break
        case 500:
          ElMessage.error('服务器内部错误')
          break
        default:
          ElMessage.error(response.data?.message || '请求失败')
      }
    } else {
      ElMessage.error('网络连接异常，请检查网络')
    }
    return Promise.reject(error)
  }
)

export default request
