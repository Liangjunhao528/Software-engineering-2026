<script setup lang="ts">
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { request, type ApiError } from '../api/http';

interface User {
  id: number;
  username: string;
  displayName: string;
  role: 'USER' | 'ADMIN';
}

interface LoginResponse {
  token: string;
  expiresIn: number;
  user: User;
}

const router = useRouter();
const route = useRoute();

const username = ref('demo');
const password = ref('Demo@123');
const loading = ref(false);

const messages: Record<string, string> = {
  AUTH_001: '用户名或密码错误',
  AUTH_002: '登录已过期，请重新登录',
  AUTH_003: '账号已被禁用'
};

async function submit() {
  if (!username.value.trim() || !password.value) {
    ElMessage.warning('请输入用户名和密码');
    return;
  }

  loading.value = true;
  try {
    const data = await request<LoginResponse>({
      url: '/auth/login',
      method: 'POST',
      data: { username: username.value.trim(), password: password.value }
    });
    localStorage.setItem('token', data.token);
    localStorage.setItem('user', JSON.stringify(data.user));
    ElMessage.success(`欢迎，${data.user.displayName}`);
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/';
    await router.push(redirect);
  } catch (err) {
    const e = err as ApiError;
    ElMessage.error(messages[e.code] ?? e.message ?? '登录失败');
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-page">
    <div class="brand">
      <h1>声动·议行</h1>
      <p>MeetingAction · 会议文字到行动项</p>
    </div>

    <el-card class="login-card" shadow="always">
      <h2>登录</h2>
      <p class="hint">alpha 演示账号：demo / Demo@123</p>

      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="用户名">
          <el-input v-model="username" autocomplete="username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="password"
            type="password"
            show-password
            autocomplete="current-password"
            placeholder="请输入密码"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="submit" @click="submit">
          登录
        </el-button>
      </el-form>

      <p class="footer">管理员账号：admin / Admin@123</p>
    </el-card>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100%;
  display: grid;
  grid-template-columns: 1fr 420px;
  align-items: center;
  gap: 48px;
  padding: 48px 8vw;
  background: linear-gradient(135deg, #e8f0fb 0%, #f7f9fc 60%);
}

.brand h1 {
  margin: 0 0 12px;
  font-size: 44px;
  color: #1f4e8c;
}

.brand p {
  margin: 0;
  color: #5b6b82;
  font-size: 17px;
}

.login-card {
  border-radius: 14px;
  padding: 8px;
}

.login-card h2 {
  margin: 4px 0 6px;
  color: #1f2937;
}

.hint,
.footer {
  color: #7b8794;
  font-size: 13px;
}

.submit {
  width: 100%;
  margin-top: 4px;
}

@media (max-width: 860px) {
  .login-page {
    grid-template-columns: 1fr;
    gap: 24px;
    padding: 32px 20px;
  }

  .brand h1 {
    font-size: 32px;
  }
}
</style>
