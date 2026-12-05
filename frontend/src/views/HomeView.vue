<script setup lang="ts">
import { computed } from 'vue';
import { useRouter } from 'vue-router';

interface User {
  id: number;
  username: string;
  displayName: string;
  role: 'USER' | 'ADMIN';
}

function readUser(): User | null {
  try {
    const raw = localStorage.getItem('user');
    return raw ? (JSON.parse(raw) as User) : null;
  } catch {
    return null;
  }
}

const router = useRouter();
const user = computed(() => readUser());

function logout() {
  localStorage.removeItem('token');
  localStorage.removeItem('user');
  router.push('/login');
}
</script>

<template>
  <div class="page">
    <header class="topbar">
      <strong>声动·议行</strong>
      <div class="right">
        <span>{{ user?.displayName ?? '未登录' }}</span>
        <el-button link type="primary" @click="logout">退出</el-button>
      </div>
    </header>

    <main class="content">
      <h1>工作台</h1>
      <p class="muted">骨架占位页。按 01-任务清单.md 的 F3 换成真实工作台。</p>

      <div class="cards">
        <el-card shadow="never">
          <div class="label">会议数</div>
          <div class="value">—</div>
        </el-card>
        <el-card shadow="never">
          <div class="label">待确认行动项</div>
          <div class="value">—</div>
        </el-card>
        <el-card shadow="never">
          <div class="label">行动项完成率</div>
          <div class="value">—</div>
        </el-card>
        <el-card shadow="never">
          <div class="label">Agent 状态</div>
          <div class="value">—</div>
        </el-card>
      </div>

      <el-empty description="还没有会议，下一步实现会议列表与新建" />
    </main>
  </div>
</template>

<style scoped>
.page {
  min-height: 100%;
}

.topbar {
  height: 56px;
  padding: 0 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
}

.right {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #4b5563;
}

.content {
  max-width: 1100px;
  margin: 0 auto;
  padding: 32px 24px;
}

h1 {
  margin: 0 0 6px;
  font-size: 26px;
}

.muted {
  color: #6b7280;
  margin: 0 0 24px;
}

.cards {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 24px;
}

.label {
  color: #6b7280;
  font-size: 13px;
}

.value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  color: #1f4e8c;
}

@media (max-width: 860px) {
  .cards {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
