<template>
  <div class="login-page">
    <div class="glow-orb orb-primary"></div>
    <div class="glow-orb orb-secondary"></div>

    <el-card class="login-card glass-panel" shadow="never">
      <div class="login-title">
        <h2 class="brand">
          <el-icon style="margin-right: 10px; font-size: 28px; color: #fff;">
            <Promotion />
          </el-icon>
          Smart<span>Mail</span>
        </h2>
        <p class="subtitle">{{ isLoginMode ? 'GLM-4 智能语义中枢登录' : '注册新的独立节点' }}</p>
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
              placeholder="请输入管理员账号"
              size="large"
              class="dark-input"
              :prefix-icon="User"
          />
        </el-form-item>

        <el-form-item prop="password" style="margin-top: 20px;">
          <el-input
              v-model="form.password"
              type="password"
              :placeholder="isLoginMode ? '请输入访问秘钥' : '需6-16位，含字母与数字'"
              size="large"
              show-password
              class="dark-input"
              :prefix-icon="Lock"
              @keyup.enter="isLoginMode ? handleLogin() : handleRegister()"
          />
        </el-form-item>

        <el-form-item v-if="!isLoginMode" prop="confirmPassword" style="margin-top: 20px;">
          <el-input
              v-model="form.confirmPassword"
              type="password"
              placeholder="请再次确认秘钥"
              size="large"
              show-password
              class="dark-input"
              :prefix-icon="Lock"
          />
        </el-form-item>

        <el-form-item v-if="!isLoginMode" prop="email" style="margin-top: 20px;">
          <el-input
              v-model="form.email"
              placeholder="请输入绑定的发信邮箱"
              size="large"
              class="dark-input"
              :prefix-icon="Message"
          />
        </el-form-item>

        <el-form-item v-if="!isLoginMode" prop="emailAuthCode" style="margin-top: 20px;">
          <el-input
              v-model="form.emailAuthCode"
              type="password"
              placeholder="请输入该邮箱的 SMTP 授权码"
              size="large"
              show-password
              class="dark-input"
              :prefix-icon="Key"
          />
        </el-form-item>

        <el-form-item v-if="!isLoginMode" prop="captcha" style="margin-top: 20px;">
          <div style="display: flex; gap: 10px; width: 100%;">
            <el-input
                v-model="form.captcha"
                placeholder="验证码"
                size="large"
                class="dark-input"
                style="flex: 1;"
            />
            <el-button
                type="primary"
                plain
                :disabled="captchaCountdown > 0"
                @click="fetchConsoleCaptcha"
                style="width: 120px; border-radius: 12px; height: 48px; background: rgba(99, 102, 241, 0.1); border: 1px solid #334155; color: #a5b4fc;"
            >
              {{ captchaCountdown > 0 ? `${captchaCountdown}s` : '获取验证码' }}
            </el-button>
          </div>
        </el-form-item>

        <el-form-item style="margin-top: 35px;">
          <el-button
              type="primary"
              size="large"
              class="login-btn-grad"
              @click="isLoginMode ? handleLogin() : handleRegister()"
              :loading="loading"
          >
            {{ loading ? '通信建立中...' : (isLoginMode ? '授权登入系统' : '完成节点注册') }}
          </el-button>
        </el-form-item>

        <div class="toggle-mode">
          <el-button type="primary" link @click="toggleMode">
            {{ isLoginMode ? '没有权限？绑定邮箱注册新节点' : '已有权限？返回安全登录' }}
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
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { User, Lock, Promotion, Message, Key } from '@element-plus/icons-vue'
import axios from 'axios'

// 核心配置：允许携带跨域 Cookie 会话凭证
axios.defaults.withCredentials = true

const router = useRouter()
const isLoginMode = ref(true)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  email: '',
  emailAuthCode: '',
  captcha: ''
})

const captchaCountdown = ref(0) // 新增：验证码倒计时
const loading = ref(false)
const showAlert = ref(false)
const alertMsg = ref('')
const alertType = ref('success')
const loginFormRef = ref(null)

const validateConfirmPassword = (rule, value, callback) => {
  if (!isLoginMode.value && value !== form.password) {
    callback(new Error('两次输入的秘钥不一致'))
  } else {
    callback()
  }
}

const rules = reactive({
  username: [{ required: true, message: '请输入管理员账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入授权凭证秘钥', trigger: 'blur' }],
  confirmPassword: [
    { required: true, message: '请再次输入秘钥以确认', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' }
  ],
  email: [{ required: true, message: '必须绑定发信邮箱以实现数据隔离', trigger: 'blur' }],
  emailAuthCode: [{ required: true, message: '必须提供对应邮箱的 SMTP 授权码', trigger: 'blur' }],
  captcha: [{ required: true, message: '请输入控制台验证码', trigger: 'blur' }]
})

onMounted(() => {
  localStorage.removeItem('isLogin')
  localStorage.removeItem('username')
})

// 修改点：改为获取后端控制台验证码的逻辑
const fetchConsoleCaptcha = async () => {
  try {
    const res = await axios.get('http://localhost:8081/sys/user/getConsoleCaptcha')
    if (res.data.code === 200) {
      ElMessage.success('验证码已生成，请在后端控制台查看')
      // 开启60秒倒计时
      captchaCountdown.value = 60
      const timer = setInterval(() => {
        captchaCountdown.value--
        if (captchaCountdown.value <= 0) clearInterval(timer)
      }, 1000)
    }
  } catch (error) {
    ElMessage.error('无法连接后端服务，请检查网络')
  }
}

const toggleMode = () => {
  isLoginMode.value = !isLoginMode.value
  loginFormRef.value?.resetFields()
  showAlert.value = false
  if (!isLoginMode.value) {
    form.username = ''
    form.password = ''
    form.email = ''
    form.emailAuthCode = ''
    form.captcha = ''
    captchaCountdown.value = 0 // 切换模式重置倒计时
  }
}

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

      setTimeout(() => {
        window.location.href = '/email.html';
      }, 1200);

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

const handleRegister = async () => {
  const valid = await loginFormRef.value.validate().catch(() => false);
  if (!valid) return;

  loading.value = true;
  showAlert.value = false;

  try {
    const res = await axios.post(`http://localhost:8081/sys/user/register?captcha=${form.captcha}`, {
      username: form.username,
      password: form.password,
      email: form.email,
      emailAuthCode: form.emailAuthCode
    });

    if (res.data.code === 200) {
      alertMsg.value = '节点注册成功！请使用新凭证登录';
      alertType.value = 'success';
      ElMessage.success('配置已入库，安全隔离生效');

      setTimeout(() => {
        isLoginMode.value = true;
        form.confirmPassword = '';
        showAlert.value = false;
      }, 1500);
    } else {
      alertMsg.value = res.data.msg || '注册失败，拦截生效';
      alertType.value = 'error';
    }
  } catch (error) {
    alertMsg.value = '网络请求异常，请确认后端接口与跨域配置';
    alertType.value = 'error';
  } finally {
    loading.value = false;
    showAlert.value = true;
  }
}
</script>

<style scoped>
/* 样式部分保持不变，保持美观 */
.login-page {
  position: fixed;
  top: 0;
  left: 0;
  width: 100vw;
  height: 100vh;
  background-color: #0f172a;
  display: flex;
  justify-content: center;
  align-items: center;
  margin: 0;
  overflow: hidden;
  font-family: 'Inter', 'PingFang SC', sans-serif;
  z-index: 9999;
}

.glow-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  z-index: 0;
  animation: float 10s ease-in-out infinite alternate;
}

.orb-primary {
  width: 400px;
  height: 400px;
  background: rgba(99, 102, 241, 0.25);
  top: -100px;
  left: -100px;
}

.orb-secondary {
  width: 300px;
  height: 300px;
  background: rgba(139, 92, 246, 0.2);
  bottom: -50px;
  right: -50px;
  animation-delay: -5s;
}

@keyframes float {
  0% { transform: translate(0, 0); }
  100% { transform: translate(50px, 50px); }
}

.glass-panel {
  width: 450px;
  padding: 30px 40px;
  border-radius: 20px;
  background: rgba(30, 41, 59, 0.6);
  backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  box-shadow: 0 25px 50px -12px rgba(0, 0, 0, 0.5);
  z-index: 10;
}

.login-title {
  text-align: center;
  margin-bottom: 35px;
}

.brand {
  margin: 0;
  font-size: 32px;
  font-weight: 800;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  letter-spacing: 1px;
}

.brand span { color: #6366f1; }

.subtitle {
  color: #94a3b8;
  font-size: 14px;
  margin-top: 10px;
  letter-spacing: 1px;
}

:deep(.el-input__wrapper) {
  background-color: #1e293b !important;
  border: 1px solid #334155 !important;
  box-shadow: none !important;
  border-radius: 12px;
  padding: 8px 15px;
  transition: all 0.3s;
}

:deep(.el-input__wrapper.is-focus) {
  border-color: #6366f1 !important;
  box-shadow: 0 0 0 2px rgba(99, 102, 241, 0.2) !important;
}

:deep(.el-input__inner) { color: #f8fafc !important; }
:deep(.el-input__inner::placeholder) { color: #64748b !important; }

.login-btn-grad {
  width: 100%;
  height: 50px;
  font-size: 16px;
  font-weight: 600;
  border-radius: 12px;
  background: linear-gradient(135deg, #6366f1, #4f46e5) !important;
  border: none !important;
  box-shadow: 0 10px 15px -3px rgba(99, 102, 241, 0.4);
  transition: transform 0.2s, box-shadow 0.2s !important;
  color: #fff !important;
}

.login-btn-grad:hover {
  transform: translateY(-2px);
  box-shadow: 0 15px 20px -3px rgba(99, 102, 241, 0.5);
  background: linear-gradient(135deg, #7c7ff5, #6366f1) !important;
}

.toggle-mode {
  margin-top: 15px;
  text-align: center;
}

:deep(.el-button--link) {
  color: #818cf8 !important;
  font-weight: 500;
}

:deep(.el-button--link:hover) { color: #a5b4fc !important; }

.alert-box-dark {
  margin-top: 20px;
  background-color: rgba(15, 23, 42, 0.8) !important;
  border: 1px solid #334155;
  border-radius: 10px;
  color: #f8fafc;
}

:deep(.el-alert__title) {
  font-size: 14px;
  font-weight: 500;
}
</style>