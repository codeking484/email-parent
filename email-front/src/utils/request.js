import axios from 'axios'

// 创建 axios 实例，统一配置后端接口地址
const request = axios.create({
    baseURL: 'http://localhost:8081/api', // 后端接口前缀（和 application.yml 的 context-path 一致）
    timeout: 5000 // 请求超时时间
})

// 请求拦截器（后续可添加 token 认证）
request.interceptors.request.use(
    config => {
        return config
    },
    error => {
        return Promise.reject(error)
    }
)

// 响应拦截器（统一处理返回结果）
request.interceptors.response.use(
    response => {
        return response.data // 只返回后端的 data 部分
    },
    error => {
        return Promise.reject(error)
    }
)

export default request