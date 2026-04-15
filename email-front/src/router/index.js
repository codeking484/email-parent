import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue' // 登录页
import EmailList from '../views/EmailList.vue' // 邮件列表页

// 路由规则
const routes = [
    {
        path: '/', // 默认访问登录页
        name: 'Login',
        component: Login
    },
    {
        path: '/email/list', // 邮件列表页
        name: 'EmailList',
        component: EmailList
    }
]

// 创建路由实例
const router = createRouter({
    history: createWebHistory(),
    routes
})

export default router