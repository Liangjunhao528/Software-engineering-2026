<script setup lang="ts">
import { ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { useAuth } from "../stores/auth";
import { notifyError } from "../utils/error";
import { isMock } from "../api/http";
const username = ref("demo"),
  password = ref("Demo@123"),
  loading = ref(false);
const route = useRoute(),
  router = useRouter(),
  auth = useAuth();
async function submit() {
  if (loading.value) return;
  if (!username.value.trim() || !password.value) {
    ElMessage.warning("请输入用户名和密码");
    return;
  }
  loading.value = true;
  try {
    await auth.login(username.value.trim(), password.value);
    const path = route.query.redirect;
    await router.push(
      typeof path === "string" && path.startsWith("/") && !path.startsWith("//")
        ? path
        : "/",
    );
  } catch (e) {
    notifyError(e);
  } finally {
    loading.value = false;
  }
}
</script>
<template>
  <div class="login-page">
    <section class="login-story">
      <div class="brand">
        <span class="brand-mark">声</span
        ><span>声动 · 议行<small>MEETINGACTION</small></span>
      </div>
      <div class="login-copy">
        <div class="eyebrow">把讨论的价值，延续到会后</div>
        <h1>每个好想法，<br />都有<span>下一步。</span></h1>
        <p>
          会议原文、结构化纪要与行动项，在同一个空间里连接。让团队的共识真正落地。
        </p>
        <div class="story-steps">
          <span>01 记录讨论</span><span>02 提炼共识</span
          ><span>03 确认行动</span>
        </div>
      </div>
      <div class="login-foot">专注沟通 · 清晰协作 · 有序推进</div>
    </section>
    <section class="login-form-area">
      <div class="login-form">
        <div class="eyebrow">欢迎回到工作空间</div>
        <h2>登录你的账号</h2>
        <p class="muted">从这里开始，把会议变成行动。</p>
        <el-alert
          v-if="isMock"
          title="当前为本地演示，数据保存在此浏览器中"
          type="warning"
          :closable="false"
        /><el-form label-position="top" @submit.prevent="submit"
          ><el-form-item label="用户名"
            ><el-input
              v-model="username"
              size="large"
              autocomplete="username"
              placeholder="请输入用户名"
              maxlength="40" /></el-form-item
          ><el-form-item label="密码"
            ><el-input
              v-model="password"
              size="large"
              type="password"
              show-password
              autocomplete="current-password"
              placeholder="请输入密码"
              maxlength="72" /></el-form-item
          ><el-button
            type="primary"
            size="large"
            native-type="submit"
            :loading="loading"
            class="full-width"
            >登录工作空间 →</el-button
          ></el-form
        >
        <div class="demo-accounts">
          <strong>Alpha 演示账号</strong><span>普通用户　demo / Demo@123</span
          ><span>管理员　　admin / Admin@123</span>
        </div>
      </div>
      <small class="muted">声动 · 议行 / Alpha</small>
    </section>
  </div>
</template>
