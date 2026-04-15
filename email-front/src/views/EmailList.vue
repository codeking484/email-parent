<template>
  <div class="email-list-page">
    <!-- 顶部导航 -->
    <el-header class="header">
      <div class="header-left">
        <el-icon size="24" color="#1989fa"><Mail /></el-icon>
        <span class="header-title">邮件智能回复系统</span>
      </div>
      <el-button type="text" @click="logout">退出登录</el-button>
    </el-header>

    <!-- 主体内容 -->
    <el-main class="main">
      <el-card shadow="hover" class="email-card">
        <div class="card-header">
          <h3>邮件列表</h3>
          <el-button type="primary" size="small" @click="getEmailList">刷新列表</el-button>
        </div>

        <!-- 邮件表格 -->
        <el-table :data="emailList" border stripe style="width: 100%" :loading="loading">
          <el-table-column prop="id" label="ID" width="80" align="center" />
          <el-table-column prop="sender" label="发件人" width="180" />
          <el-table-column prop="recipient" label="收件人" width="180" />
          <el-table-column prop="subject" label="邮件主题" min-width="200" />
          <el-table-column prop="sendTime" label="发送时间" width="200" />
          <el-table-column prop="content" label="邮件内容" min-width="300" show-overflow-tooltip />
          <el-table-column label="操作" width="120" align="center">
            <template #default="scope">
              <el-button type="text" @click="genReply(scope.row)">生成回复</el-button>
            </template>
          </el-table-column>
        </el-table>

        <!-- 分页（可选） -->
        <el-pagination
            v-if="total > 0"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
            :current-page="currentPage"
            :page-sizes="[5, 10, 20]"
            :page-size="pageSize"
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            style="margin-top: 20px; text-align: right"
        >
        </el-pagination>
      </el-card>
    </el-main>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Mail } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import axios from 'axios'

// 路由实例
const router = useRouter()

// 邮件列表数据
const emailList = ref([])
const loading = ref(false)
// 分页参数
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

// 页面加载时自动获取邮件列表
onMounted(() => {
  getEmailList()
})

// 获取邮件列表（调用后端接口）
const getEmailList = async () => {
  loading.value = true
  try {
    // 调用后端邮件查询接口
    const res = await axios.get('http://localhost:8081/api/email/info/list', {
      params: {
        pageNum: currentPage.value,
        pageSize: pageSize.value
      }
    })
    if (res.data.code === 200) {
      emailList.value = res.data.data.records // 适配MyBatis-Plus分页返回格式
      total.value = res.data.data.total
      ElMessage.success('邮件列表加载成功！')
    } else {
      ElMessage.error(res.data.msg)
    }
  } catch (error) {
    ElMessage.error('加载邮件列表失败，请检查后端服务！')
    console.error('加载失败：', error)
  } finally {
    loading.value = false
  }
}

// 分页相关方法
const handleSizeChange = (val) => {
  pageSize.value = val
  getEmailList()
}
const handleCurrentChange = (val) => {
  currentPage.value = val
  getEmailList()
}

// 生成回复（占位逻辑，后续对接AI）
const genReply = (row) => {
  ElMessageBox.alert(
      `已为邮件《${row.subject}》生成智能回复：\n\n尊敬的${row.sender}：\n    您好！您的邮件已收到，我们会尽快处理，感谢您的耐心等待。`,
      '智能回复',
      {
        confirmButtonText: '确定'
      }
  )
}

// 退出登录
const logout = () => {
  ElMessageBox.confirm('确定要退出登录吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    router.push('/') // 跳回登录页
    ElMessage.success('退出登录成功！')
  })
}
</script>

<style scoped>
.email-list-page {
  height: 100vh;
  display: flex;
  flex-direction: column;
}

.header {
  background-color: #fff;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.05);
  padding: 0 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-title {
  font-size: 18px;
  font-weight: 600;
  color: #1989fa;
}

.main {
  flex: 1;
  padding: 20px;
  background-color: #f5f7fa;
  overflow: auto;
}

.email-card {
  max-width: 1200px;
  margin: 0 auto;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 15px;
}

.card-header h3 {
  margin: 0;
  color: #303133;
}
</style>