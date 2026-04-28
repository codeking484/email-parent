<template>
  <div class="login-page">
    <!-- 动态粒子背景 -->
    <div class="particles">
      <div v-for="i in 20" :key="i" class="particle" :style="particleStyle(i)"></div>
    </div>
    <div class="glow-orb orb-primary"></div>
    <div class="glow-orb orb-secondary"></div>
    <div class="glow-orb orb-tertiary"></div>

    <div class="login-card glass-panel">
      <!-- 顶部装饰线 -->
      <div class="card-accent"></div>

      <div class="login-title">
        <div class="brand-icon">
          <el-icon size="24"><Promotion /></el-icon>
        </div>
        <h2 class="brand">Smart<span>Mail</span></h2>
        <p class="subtitle">{{ isLoginMode ? 'AI 智能邮件中枢 · 身份验证' : '注册新的管理员节点' }}</p>
        <div class="mode-indicator">
          <span :class="['mode-dot', isLoginMode ? 'active' : '']"></span>
          <span class="mode-label">{{ isLoginMode ? '安全登录' : '账号注册' }}</span>
        </div>
      </div>

      <el-form
          ref="loginFormRef"
          :model="form"
          :rules="rules"
          label-width="0"
          class="login-form"
      >
        <el-form-item prop="username">
          <el-input
              v-model="form.username"
              placeholder="管理员账号"
              size="large"
              class="dark-input"
              :prefix-icon="User"
          />
        </el-form-item>

        <el-form-item prop="password" style="margin-top: 16px;">
          <el-input
              v-model="form.password"
              type="password"
              placeholder="访问秘钥"
              size="large"
              show-password
              class="dark-input"
              :prefix-icon="Lock"
              @keyup.enter="isLoginMode ? handleLogin() : handleRegister()"
          />
        </el-form-item>

        <el-form-item v-if="!isLoginMode" prop="confirmPassword" style="margin-top: 16px;">
          <el-input
              v-model="form.confirmPassword"
              type="password"
              placeholder="再次确认秘钥"
              size="large"
              show-password
              class="dark-input"
              :prefix-icon="Lock"
          />
        </el-form-item>

        <el-form-item style="margin-top: 28px;">
          <el-button
              type="primary"
              size="large"
              class="login-btn-grad"
              @click="isLoginMode ? handleLogin() : handleRegister()"
              :loading="loading"
          >
            <span v-if="!loading">{{ isLoginMode ? '授 权 登 入' : '注 册 新 节 点' }}</span>
            <span v-else>验 证 中...</span>
          </el-button>
        </el-form-item>

        <div class="toggle-mode">
          <span class="toggle-hint">{{ isLoginMode ? '还没有账号？' : '已有账号？' }}</span>
          <el-button type="primary" link @click="toggleMode">
            {{ isLoginMode ? '申请注册' : '返回登录' }}
          </el-button>
        </div>
      </el-form>

      <el-alert
          v-if="showAlert"
          :title="alertMsg"
          :type="alertType"
          closable
          @close="showAlert = false"
          class="alert-box-dark"
          show-icon
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { User, Lock, Promotion } from '@element-plus/icons-vue'
import axios from 'axios'

const router = useRouter()

// 模式控制：true 为登录，false 为注册
const isLoginMode = ref(true)

// 表单数据
const form = reactive({
  username: 'admin',
  password: '123456',
  confirmPassword: ''
})

// 密码一致性校验
const validateConfirmPassword = (rule, value, callback) => {
  if (!isLoginMode.value && value !== form.password) {
    callback(new Error('两次输入的秘钥不一致'))
  } else {
    callback()
  }
}

// 表单校验规则
const rules = reactive({
  username: [{ required: true, message: '请输入管理员账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入授权凭证秘钥', trigger: 'blur' }],
  confirmPassword: [
    { required: true, message: '请再次输入秘钥以确认', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' }
  ]
})

const loading = ref(false)
const showAlert = ref(false)
const alertMsg = ref('')
const alertType = ref('success')
const loginFormRef = ref(null)

// 粒子背景随机样式
const particleStyle = (i) => ({
  left: `${(i * 37 + 13) % 100}%`,
  top: `${(i * 23 + 7) % 100}%`,
  animationDelay: `${(i * 0.7) % 8}s`,
  animationDuration: `${6 + (i % 5) * 2}s`,
  width: `${2 + (i % 3)}px`,
  height: `${2 + (i % 3)}px`,
  opacity: 0.15 + (i % 5) * 0.08
})

onMounted(() => {
  localStorage.removeItem('isLogin')
  localStorage.removeItem('username')
})

// 切换登录/注册模式
const toggleMode = () => {
  isLoginMode.value = !isLoginMode.value
  loginFormRef.value?.resetFields() // 清空表单和错误提示
  showAlert.value = false
  // 清空内容
  if (!isLoginMode.value) {
    form.username = ''
    form.password = ''
  }
}

/**
 * 登录核心逻辑
 */
const handleLogin = async () => {
  const valid = await loginFormRef.value.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  showAlert.value = false;

  try {
    const res = await axios.post('http://localhost:8081/sys/user/login', {
      username: form.username,
      password: form.password
    });

    if (res.data.code === 200) {
      localStorage.setItem('isLogin', 'true');
      localStorage.setItem('username', form.username);
      alertMsg.value = '验证成功！正在建立加密信道...';
      alertType.value = 'success';
      ElMessage.success('欢迎回归，中枢已连接🎉');

      setTimeout(() => { router.push('/email/list'); }, 1200);
    } else {
      alertMsg.value = res.data.msg || '凭证校验失败，请重试';
      alertType.value = 'error';
      ElMessage.error(alertMsg.value);
    }
  } catch (error) {
    alertMsg.value = '无法连接主脑，请确认后端服务端口 8081 已开启';
    alertType.value = 'error';
  } finally {
    loading.value = false;
    showAlert.value = true;
  }
}

/**
 * 注册核心逻辑
 */
const handleRegister = async () => {
  const valid = await loginFormRef.value.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  showAlert.value = false;

  try {
    // 调用后端的注册接口
    const res = await axios.post('http://localhost:8081/sys/user/register', {
      username: form.username,
      password: form.password
    });

    if (res.data.code === 200) {
      alertMsg.value = '注册成功！请切换至登录模式';
      alertType.value = 'success';
      ElMessage.success('新节点注册成功，请登录');

      // 注册成功后自动切回登录模式
      setTimeout(() => {
        isLoginMode.value = true;
        form.confirmPassword = '';
        showAlert.value = false;
      }, 1500);
    } else {
      alertMsg.value = res.data.msg || '注册失败，该账号可能已被占用';
      alertType.value = 'error';
    }
  } catch (error) {
    alertMsg.value = '网络请求异常，请确认后端注册接口已部署';
    alertType.value = 'error';
  } finally {
    loading.value = false;
    showAlert.value = true;
  }
}
</script>

<style scoped>
.login-page {
  position: fixed;
  top: 0; left: 0;
  width: 100vw; height: 100vh;
  background: radial-gradient(ellipse at 30% 20%, #1a1f3a 0%, #0f172a 60%, #020617 100%);
  display: flex;
  justify-content: center;
  align-items: center;
  margin: 0;
  overflow: hidden;
  font-family: 'Inter', 'PingFang SC', sans-serif;
  z-index: 9999;
}

/* 粒子动画 */
.particle {
  position: absolute;
  border-radius: 50%;
  background: rgba(148, 163, 184, 0.6);
  animation: drift linear infinite;
  pointer-events: none;
}
@keyframes drift {
  0% { transform: translateY(0) scale(1); opacity: 0.3; }
  50% { transform: translateY(-30px) scale(1.5); opacity: 0.6; }
  100% { transform: translateY(-60px) scale(1); opacity: 0; }
}

/* 光晕球 */
.glow-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(100px);
  z-index: 0;
  animation: float 12s ease-in-out infinite alternate;
}
.orb-primary {
  width: 450px; height: 450px;
  background: rgba(99, 102, 241, 0.18);
  top: -120px; left: -80px;
}
.orb-secondary {
  width: 320px; height: 320px;
  background: rgba(139, 92, 246, 0.14);
  bottom: -80px; right: -60px;
  animation-delay: -6s;
}
.orb-tertiary {
  width: 200px; height: 200px;
  background: rgba(52, 211, 153, 0.08);
  top: 50%; left: 60%;
  animation-delay: -3s;
}
@keyframes float {
  0% { transform: translate(0, 0) scale(1); }
  100% { transform: translate(40px, 30px) scale(1.1); }
}

/* 毛玻璃卡片 */
.glass-panel {
  width: 440px;
  padding: 0;
  border-radius: 22px;
  background: rgba(15, 23, 42, 0.75);
  backdrop-filter: blur(24px);
  border: 1px solid rgba(255, 255, 255, 0.06);
  box-shadow:
    0 30px 60px -15px rgba(0, 0, 0, 0.5),
    inset 0 1px 0 rgba(255, 255, 255, 0.04);
  z-index: 10;
  overflow: hidden;
  position: relative;
}

.card-accent {
  height: 3px;
  background: linear-gradient(90deg, #6366f1, #8b5cf6, #a78bfa, #6366f1);
  background-size: 200% 100%;
  animation: shimmer 3s ease infinite;
}
@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

.login-title {
  text-align: center;
  padding: 36px 40px 10px;
}
.brand-icon {
  width: 52px; height: 52px;
  border-radius: 14px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  margin-bottom: 16px;
  box-shadow: 0 8px 25px rgba(99, 102, 241, 0.3);
}
.brand {
  margin: 0;
  font-size: 30px;
  font-weight: 800;
  color: #fff;
  letter-spacing: -0.5px;
}
.brand span {
  background: linear-gradient(135deg, #818cf8, #a78bfa);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}
.subtitle {
  color: #94a3b8;
  font-size: 13px;
  margin: 8px 0 0 0;
  letter-spacing: 0.5px;
}
.mode-indicator {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 14px;
}
.mode-dot {
  width: 7px; height: 7px;
  border-radius: 50%;
  background: #475569;
  transition: all 0.4s ease;
}
.mode-dot.active {
  background: #34d399;
  box-shadow: 0 0 10px #34d399;
}
.mode-label {
  font-size: 11px;
  color: #64748b;
  letter-spacing: 1px;
}

/* 表单 */
.login-form {
  padding: 24px 40px 32px;
}

:deep(.el-input__wrapper) {
  background-color: rgba(30, 41, 59, 0.6) !important;
  border: 1px solid rgba(148, 163, 184, 0.15) !important;
  box-shadow: none !important;
  border-radius: 11px;
  padding: 6px 14px;
  transition: all 0.3s ease;
}
:deep(.el-input__wrapper:hover) {
  border-color: rgba(148, 163, 184, 0.3) !important;
}
:deep(.el-input__wrapper.is-focus) {
  border-color: #6366f1 !important;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.15) !important;
  background-color: rgba(30, 41, 59, 0.8) !important;
}
:deep(.el-input__inner) {
  color: #e2e8f0 !important;
  font-size: 14px;
}
:deep(.el-input__inner::placeholder) {
  color: #475569 !important;
}
:deep(.el-input__prefix) {
  color: #64748b;
}

.login-btn-grad {
  width: 100%;
  height: 50px;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 3px;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #4f46e5) !important;
  border: none !important;
  box-shadow: 0 8px 20px -5px rgba(99, 102, 241, 0.4);
  transition: all 0.3s ease !important;
  color: #fff !important;
}
.login-btn-grad:hover {
  transform: translateY(-2px);
  box-shadow: 0 14px 28px -5px rgba(99, 102, 241, 0.5);
  background: linear-gradient(135deg, #818cf8, #6366f1) !important;
}

.toggle-mode {
  margin-top: 18px;
  text-align: center;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
}
.toggle-hint {
  font-size: 13px;
  color: #64748b;
}
:deep(.el-button--link) {
  color: #818cf8 !important;
  font-weight: 600;
  font-size: 13px;
}
:deep(.el-button--link:hover) {
  color: #a5b4fc !important;
}

.alert-box-dark {
  margin: 0 40px 28px;
  background-color: rgba(15, 23, 42, 0.7) !important;
  border: 1px solid #334155;
  border-radius: 10px;
  color: #f8fafc;
}
:deep(.el-alert__title) {
  font-size: 13px;
  font-weight: 500;
}
</style>