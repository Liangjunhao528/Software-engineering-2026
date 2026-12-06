<script setup lang="ts">
import { ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import {
  Grid,
  Calendar,
  DataAnalysis,
  Plus,
  SwitchButton,
  Menu,
} from "@element-plus/icons-vue";
import { useAuth } from "../stores/auth";
import { isMock } from "../api/http";
const route = useRoute();
const router = useRouter();
const auth = useAuth();
const menu = ref(false);
function logout() {
  auth.logout();
  router.push("/login");
}
</script>
<template>
  <div class="app-shell">
    <aside class="sidebar" :class="{ open: menu }">
      <router-link to="/" class="brand" @click="menu = false"
        ><span class="brand-mark">声</span
        ><span>声动 · 议行<small>MEETINGACTION</small></span></router-link
      >
      <div class="nav-label">工作空间</div>
      <nav>
        <router-link
          to="/"
          :class="{ active: route.path === '/' }"
          @click="menu = false"
          ><el-icon><Grid /></el-icon>工作台</router-link
        ><router-link
          to="/meetings"
          :class="{ active: route.path.startsWith('/meetings') }"
          @click="menu = false"
          ><el-icon><Calendar /></el-icon>会议空间</router-link
        ><router-link
          v-if="auth.isAdmin"
          to="/admin"
          :class="{ active: route.path === '/admin' }"
          @click="menu = false"
          ><el-icon><DataAnalysis /></el-icon>管理后台</router-link
        >
      </nav>
      <div class="sidebar-bottom">
        <span class="status-dot"></span>让每一次讨论，都有下一步<small
          >Alpha · 团队协作工作台</small
        >
      </div>
    </aside>
    <button
      v-if="menu"
      class="nav-backdrop"
      aria-label="关闭导航"
      @click="menu = false"
    ></button>
    <div class="workspace">
      <header class="topbar">
        <div class="topbar-title">
          <el-button
            class="mobile-menu"
            text
            :icon="Menu"
            aria-label="打开导航"
            @click="menu = !menu"
          /><span>{{ route.meta.title }}</span>
        </div>
        <div class="topbar-right">
          <el-tag v-if="isMock" type="warning" size="small">本地模拟数据</el-tag
          ><span class="avatar">{{
            auth.user?.displayName?.slice(0, 1) || "用"
          }}</span
          ><span class="user-name">{{ auth.user?.displayName }}</span
          ><el-button
            text
            :icon="SwitchButton"
            aria-label="退出登录"
            @click="logout"
            >退出</el-button
          >
        </div>
      </header>
      <main class="main-content"><router-view /></main>
      <footer class="app-footer">
        声动 · 议行 <span>从会议记录，到明确行动。</span>
      </footer>
    </div>
  </div>
</template>
