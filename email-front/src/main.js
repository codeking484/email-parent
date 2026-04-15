import { createApp } from 'vue'
import './style.css'
import App from './App.vue'
// 引入Element Plus核心+样式
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
// 引入所有图标（也可以按需引入）
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

const app = createApp(App)
// 注册Element Plus
app.use(ElementPlus)
// 注册所有图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
    app.component(key, component)
}
app.mount('#app')