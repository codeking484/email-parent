<template>
  <div class="login-page">
    <div class="particles">
      <div v-for="i in 20" :key="i" class="particle" :style="particleStyle(i)"></div>
    </div>
    <div class="glow-orb orb-primary"></div>
    <div class="glow-orb orb-secondary"></div>
    <div class="glow-orb orb-tertiary"></div>

    <div class="login-card glass-panel">
      <div class="card-accent"></div>

      <div class="login-title">
        <div class="brand-icon">
          <el-icon size="24"><Promotion /></el-icon>
        </div>
        <h2 class="brand">Smart<span>Mail</span></h2>
        <p class="subtitle">{{ modeTitle }}</p>
        <div class="mode-tabs">
          <span :class="['mode-tab', mode === 'login' ? 'active' : '']" @click="switchMode('login')">登录</span>
          <span :class="['mode-tab', mode === 'register' ? 'active' : '']" @click="switchMode('register')">注册</span>
          <span :class="['mode-tab', mode === 'forgot' ? 'active' : '']" @click="switchMode('forgot')">找回密码</span>
        </div>
      </div>

      <!-- 登录模式 -->
      <el-form v-if="mode === 'login'" ref="loginFormRef" :model="form" :rules="loginRules" label-width="0" class="login-form" @keyup.enter="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="管理员账号" size="large" class="dark-input" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password" style="margin-top:16px;">
          <el-input v-model="form.password" type="password" placeholder="访问秘钥" size="large" show-password class="dark-input" :prefix-icon="Lock" />
        </el-form-item>
        <div style="text-align:right; margin-top:4px;">
          <el-button type="primary" link size="small" @click="switchMode('forgot')">忘记密码？</el-button>
        </div>
        <el-form-item style="margin-top:24px;">
          <el-button type="primary" size="large" class="login-btn-grad" @click="handleLogin" :loading="loading">
            <span v-if="!loading">授 权 登 入</span><span v-else>验 证 中...</span>
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 注册模式 -->
      <el-form v-if="mode === 'register'" ref="registerFormRef" :model="form" :rules="registerRules" label-width="0" class="login-form">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="管理员账号" size="large" class="dark-input" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password" style="margin-top:16px;">
          <el-input v-model="form.password" type="password" placeholder="需6-16位，含字母与数字" size="large" show-password class="dark-input" :prefix-icon="Lock" />
        </el-form-item>
        <el-form-item prop="confirmPassword" style="margin-top:16px;">
          <el-input v-model="form.confirmPassword" type="password" placeholder="再次确认秘钥" size="large" show-password class="dark-input" :prefix-icon="Lock" />
        </el-form-item>
        <el-form-item prop="email" style="margin-top:16px;">
          <el-input v-model="form.email" placeholder="绑定的发信邮箱" size="large" class="dark-input" :prefix-icon="Message" />
        </el-form-item>
        <el-form-item prop="emailAuthCode" style="margin-top:16px;">
          <el-input v-model="form.emailAuthCode" type="password" placeholder="邮箱SMTP授权码" size="large" show-password class="dark-input" :prefix-icon="Key" />
        </el-form-item>
        <el-form-item prop="captcha" style="margin-top:16px;">
          <div style="display:flex; gap:10px; width:100%;">
            <el-input v-model="form.captcha" placeholder="验证码" size="large" class="dark-input" style="flex:1;" />
            <el-button type="primary" plain :disabled="captchaCountdown > 0" @click="fetchConsoleCaptcha"
              style="width:120px; border-radius:12px; height:48px; background:rgba(99,102,241,0.1); border:1px solid #334155; color:#a5b4fc;">
              {{ captchaCountdown > 0 ? `${captchaCountdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item style="margin-top:24px;">
          <el-button type="primary" size="large" class="login-btn-grad" @click="handleRegister" :loading="loading">
            <span v-if="!loading">完 成 注 册</span><span v-else>注 册 中...</span>
          </el-button>
        </el-form-item>
        <div class="toggle-hint-row">
          <span class="toggle-hint">已有账号？</span>
          <el-button type="primary" link @click="switchMode('login')">返回登录</el-button>
        </div>
      </el-form>

      <!-- 找回密码模式 -->
      <el-form v-if="mode === 'forgot'" ref="forgotFormRef" :model="form" :rules="forgotRules" label-width="0" class="login-form">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" size="large" class="dark-input" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="email" style="margin-top:16px;">
          <el-input v-model="form.email" placeholder="绑定的邮箱地址" size="large" class="dark-input" :prefix-icon="Message" />
        </el-form-item>
        <el-form-item prop="captcha" style="margin-top:16px;">
          <div style="display:flex; gap:10px; width:100%;">
            <el-input v-model="form.captcha" placeholder="验证码" size="large" class="dark-input" style="flex:1;" />
            <el-button type="primary" plain :disabled="captchaCountdown > 0" @click="fetchConsoleCaptcha"
              style="width:120px; border-radius:12px; height:48px; background:rgba(99,102,241,0.1); border:1px solid #334155; color:#a5b4fc;">
              {{ captchaCountdown > 0 ? `${captchaCountdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item prop="newPassword" style="margin-top:16px;">
          <el-input v-model="form.newPassword" type="password" placeholder="设置新密码（6-16位，含字母与数字）" size="large" show-password class="dark-input" :prefix-icon="Lock" />
        </el-form-item>
        <el-form-item style="margin-top:24px;">
          <el-button type="primary" size="large" class="login-btn-grad" @click="handleForgotPassword" :loading="loading">
            <span v-if="!loading">重 置 密 码</span><span v-else>处 理 中...</span>
          </el-button>
        </el-form-item>
        <div class="toggle-hint-row">
          <span class="toggle-hint">想起密码了？</span>
          <el-button type="primary" link @click="switchMode('login')">返回登录</el-button>
        </div>
      </el-form>

      <el-alert v-if="showAlert" :title="alertMsg" :type="alertType" closable @close="showAlert = false" class="alert-box-dark" show-icon />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { User, Lock, Promotion, Message, Key } from '@element-plus/icons-vue'
import axios from 'axios'

axios.defaults.withCredentials = true
const router = useRouter()

const mode = ref('login')
const modeTitle = computed(() => mode.value === 'login' ? 'AI 智能邮件中枢 · 身份验证' : mode.value === 'register' ? '注册新的管理员节点' : '重置管理员访问凭证')

const form = reactive({
  username: '', password: '', confirmPassword: '',
  email: '', emailAuthCode: '', captcha: '', newPassword: ''
})

const captchaCountdown = ref(0)
const loading = ref(false)
const showAlert = ref(false)
const alertMsg = ref('')
const alertType = ref('success')
const loginFormRef = ref(null)
const registerFormRef = ref(null)
const forgotFormRef = ref(null)

const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) callback(new Error('两次输入的秘钥不一致'))
  else callback()
}

const loginRules = reactive({
  username: [{ required: true, message: '请输入管理员账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入授权凭证秘钥', trigger: 'blur' }]
})

const registerRules = reactive({
  username: [{ required: true, message: '请输入管理员账号', trigger: 'blur' }],
  password: [{ required: true, message: '需6-16位且含字母和数字', trigger: 'blur' }],
  confirmPassword: [{ required: true, message: '请再次输入秘钥', trigger: 'blur' }, { validator: validateConfirm, trigger: 'blur' }],
  email: [{ required: true, message: '必须绑定发信邮箱', trigger: 'blur' }],
  emailAuthCode: [{ required: true, message: '必须提供SMTP授权码', trigger: 'blur' }],
  captcha: [{ required: true, message: '请输入控制台验证码', trigger: 'blur' }]
})

const forgotRules = reactive({
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  email: [{ required: true, message: '请输入绑定的邮箱', trigger: 'blur' }],
  captcha: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  newPassword: [{ required: true, message: '请输入新密码', trigger: 'blur' }]
})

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

const switchMode = (m) => {
  mode.value = m
  showAlert.value = false
  captchaCountdown.value = 0
  Object.keys(form).forEach(k => form[k] = '')
}

const fetchConsoleCaptcha = async () => {
  try {
    const res = await axios.get('http://localhost:8081/sys/user/getConsoleCaptcha')
    if (res.data.code === 200) {
      ElMessage.success('验证码已生成，请在后端控制台查看')
      captchaCountdown.value = 60
      const timer = setInterval(() => { captchaCountdown.value--; if (captchaCountdown.value <= 0) clearInterval(timer) }, 1000)
    }
  } catch (error) { ElMessage.error('无法连接后端服务') }
}

const handleLogin = async () => {
  const valid = await loginFormRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true; showAlert.value = false
  try {
    const res = await axios.post('http://localhost:8081/sys/user/login', { username: form.username, password: form.password })
    if (res.data.code === 200) {
      localStorage.setItem('isLogin', 'true')
      localStorage.setItem('username', form.username)
      ElMessage.success('欢迎回归，中枢已连接')
      setTimeout(() => { window.location.href = '/email.html' }, 1000)
    } else {
      alertMsg.value = res.data.msg || '凭证校验失败'
      alertType.value = 'error'
      showAlert.value = true
    }
  } catch (error) {
    alertMsg.value = '无法连接主脑，请确认后端端口8081已开启'
    alertType.value = 'error'
    showAlert.value = true
  } finally { loading.value = false }
}

const handleRegister = async () => {
  const valid = await registerFormRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true; showAlert.value = false
  try {
    const res = await axios.post(`http://localhost:8081/sys/user/register?captcha=${form.captcha}`, {
      username: form.username, password: form.password, email: form.email, emailAuthCode: form.emailAuthCode
    })
    if (res.data.code === 200) {
      ElMessage.success('注册成功，请登录')
      setTimeout(() => switchMode('login'), 1200)
    } else {
      alertMsg.value = res.data.msg || '注册失败'
      alertType.value = 'error'
      showAlert.value = true
    }
  } catch (error) {
    alertMsg.value = '网络请求异常'
    alertType.value = 'error'
    showAlert.value = true
  } finally { loading.value = false }
}

const handleForgotPassword = async () => {
  const valid = await forgotFormRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true; showAlert.value = false
  try {
    const res = await axios.post(`http://localhost:8081/sys/user/forgotPwd?captcha=${form.captcha}`, {
      username: form.username, email: form.email, newPassword: form.newPassword
    })
    if (res.data.code === 200) {
      ElMessage.success('密码已重置，请使用新密码登录')
      setTimeout(() => switchMode('login'), 1200)
    } else {
      alertMsg.value = res.data.msg || '重置失败'
      alertType.value = 'error'
      showAlert.value = true
    }
  } catch (error) {
    alertMsg.value = '网络请求异常'
    alertType.value = 'error'
    showAlert.value = true
  } finally { loading.value = false }
}
</script>

<style scoped>
.login-page {
  position: fixed; top: 0; left: 0;
  width: 100vw; height: 100vh;
  background: radial-gradient(ellipse at 30% 20%, #1a1f3a 0%, #0f172a 60%, #020617 100%);
  display: flex; justify-content: center; align-items: center;
  overflow: hidden; font-family: 'Inter', 'PingFang SC', sans-serif; z-index: 9999;
}

.particle { position: absolute; border-radius: 50%; background: rgba(148,163,184,0.6); animation: drift linear infinite; pointer-events: none; }
@keyframes drift {
  0% { transform: translateY(0) scale(1); opacity: 0.3; }
  50% { transform: translateY(-30px) scale(1.5); opacity: 0.6; }
  100% { transform: translateY(-60px) scale(1); opacity: 0; }
}

.glow-orb { position: absolute; border-radius: 50%; filter: blur(100px); z-index: 0; animation: float 12s ease-in-out infinite alternate; }
.orb-primary { width: 450px; height: 450px; background: rgba(99,102,241,0.18); top: -120px; left: -80px; }
.orb-secondary { width: 320px; height: 320px; background: rgba(139,92,246,0.14); bottom: -80px; right: -60px; animation-delay: -6s; }
.orb-tertiary { width: 200px; height: 200px; background: rgba(52,211,153,0.08); top: 50%; left: 60%; animation-delay: -3s; }
@keyframes float { 0% { transform: translate(0,0) scale(1); } 100% { transform: translate(40px,30px) scale(1.1); } }

.glass-panel {
  width: 460px; padding: 0;
  border-radius: 22px;
  background: rgba(15,23,42,0.75);
  backdrop-filter: blur(24px);
  border: 1px solid rgba(255,255,255,0.06);
  box-shadow: 0 30px 60px -15px rgba(0,0,0,0.5), inset 0 1px 0 rgba(255,255,255,0.04);
  z-index: 10; overflow: hidden; position: relative;
}

.card-accent {
  height: 3px;
  background: linear-gradient(90deg, #6366f1, #8b5cf6, #a78bfa, #6366f1);
  background-size: 200% 100%;
  animation: shimmer 3s ease infinite;
}
@keyframes shimmer { 0% { background-position: 200% 0; } 100% { background-position: -200% 0; } }

.login-title { text-align: center; padding: 32px 36px 6px; }
.brand-icon {
  width: 52px; height: 52px; border-radius: 14px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  display: inline-flex; align-items: center; justify-content: center;
  color: #fff; margin-bottom: 14px;
  box-shadow: 0 8px 25px rgba(99,102,241,0.3);
}
.brand { margin: 0; font-size: 28px; font-weight: 800; color: #fff; letter-spacing: -0.5px; }
.brand span { background: linear-gradient(135deg, #818cf8, #a78bfa); -webkit-background-clip: text; -webkit-text-fill-color: transparent; }
.subtitle { color: #94a3b8; font-size: 13px; margin: 6px 0 14px; letter-spacing: 0.5px; }

.mode-tabs { display: flex; justify-content: center; gap: 0; background: rgba(30,41,59,0.4); border-radius: 10px; padding: 3px; margin: 0 20px; }
.mode-tab {
  flex: 1; text-align: center; padding: 7px 0; font-size: 12px; font-weight: 600;
  border-radius: 8px; cursor: pointer; color: #64748b; transition: all 0.3s ease;
}
.mode-tab.active { background: rgba(99,102,241,0.25); color: #a5b4fc; }
.mode-tab:hover { color: #94a3b8; }

.login-form { padding: 20px 36px 28px; }

:deep(.el-input__wrapper) {
  background-color: rgba(30,41,59,0.6) !important;
  border: 1px solid rgba(148,163,184,0.15) !important;
  box-shadow: none !important; border-radius: 11px; padding: 6px 14px; transition: all 0.3s ease;
}
:deep(.el-input__wrapper:hover) { border-color: rgba(148,163,184,0.3) !important; }
:deep(.el-input__wrapper.is-focus) { border-color: #6366f1 !important; box-shadow: 0 0 0 3px rgba(99,102,241,0.15) !important; }
:deep(.el-input__inner) { color: #e2e8f0 !important; font-size: 14px; }
:deep(.el-input__inner::placeholder) { color: #475569 !important; }
:deep(.el-input__prefix) { color: #64748b; }

.login-btn-grad {
  width: 100%; height: 50px; font-size: 15px; font-weight: 700; letter-spacing: 3px;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #4f46e5) !important;
  border: none !important;
  box-shadow: 0 8px 20px -5px rgba(99,102,241,0.4);
  transition: all 0.3s ease !important; color: #fff !important;
}
.login-btn-grad:hover { transform: translateY(-2px); box-shadow: 0 14px 28px -5px rgba(99,102,241,0.5); }

.toggle-hint-row { margin-top: 14px; text-align: center; display: flex; align-items: center; justify-content: center; gap: 4px; }
.toggle-hint { font-size: 13px; color: #64748b; }
:deep(.el-button--link) { color: #818cf8 !important; font-weight: 600; font-size: 13px; }
:deep(.el-button--link:hover) { color: #a5b4fc !important; }

.alert-box-dark { margin: 0 36px 24px; background-color: rgba(15,23,42,0.7) !important; border: 1px solid #334155; border-radius: 10px; color: #f8fafc; }
:deep(.el-alert__title) { font-size: 13px; font-weight: 500; }
</style>
