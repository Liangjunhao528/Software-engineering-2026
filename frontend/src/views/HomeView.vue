<script setup lang="ts">
import { ref, onMounted } from "vue";
import { Calendar, Plus, ArrowRight } from "@element-plus/icons-vue";
import { api } from "../api/endpoints";
import type { Schema } from "../api/types";
import { errorText } from "../utils/error";
import PageHeader from "../components/PageHeader.vue";
import StatusTag from "../components/StatusTag.vue";
import LoadError from "../components/LoadError.vue";
const agentLabels: Record<string, string> = {
  SUCCESS: "运行成功",
  RUNNING: "运行中",
  FAILED: "运行失败",
};
const data = ref<Schema["DashboardSummary"]>(),
  loading = ref(true),
  error = ref("");
async function load() {
  loading.value = true;
  error.value = "";
  try {
    data.value = await api.dashboard();
  } catch (e) {
    error.value = errorText(e);
  } finally {
    loading.value = false;
  }
}
onMounted(load);
</script>
<template>
  <PageHeader title="工作台" description="把握会议进展，推动每一项共识落地。"
    ><el-button
      type="primary"
      :icon="Plus"
      @click="$router.push('/meetings/new')"
      >新建会议</el-button
    ></PageHeader
  ><LoadError v-if="error" :message="error" @retry="load" />
  <div v-else v-loading="loading" style="min-height: 300px">
    <template v-if="data"
      ><div class="stat-grid">
        <div class="stat-card">
          <div class="stat-label">
            累计会议 <el-icon><Calendar /></el-icon>
          </div>
          <div class="stat-value">{{ data.meetingCount }}</div>
          <div class="stat-note">团队讨论，在这里汇聚</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">待确认行动项</div>
          <div class="stat-value">{{ data.pendingActionCount }}</div>
          <div class="stat-note">补全信息，明确下一步</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">行动项完成率</div>
          <div class="stat-value">
            {{ Math.round(data.completionRate * 100) }}<small>%</small>
          </div>
          <el-progress
            :percentage="Math.round(data.completionRate * 100)"
            :show-text="false"
            :stroke-width="4"
          />
        </div>
        <div class="stat-card accent">
          <div class="stat-label">Agent 最近状态</div>
          <div class="stat-value" style="font-size: 24px">
            {{ agentLabels[data.agentHealth?.lastStatus || ""] || "暂无运行" }}
          </div>
          <div class="stat-note">
            累计运行 {{ data.agentHealth?.totalRuns ?? 0 }} 次
          </div>
        </div>
      </div>
      <div class="two-columns">
        <section class="panel">
          <div class="panel-title">
            <h2>最近会议</h2>
            <el-button text @click="$router.push('/meetings')"
              >全部会议 <el-icon><ArrowRight /></el-icon
            ></el-button>
          </div>
          <router-link
            v-for="m in data.recentMeetings"
            :key="m.id"
            :to="`/meetings/${m.id}`"
            class="meeting-row"
            ><span class="meeting-icon"
              ><el-icon><Calendar /></el-icon></span
            ><span class="meeting-title"
              ><strong>{{ m.title }}</strong
              ><small
                >{{ m.meetingDate }} · {{ m.actionCount ?? 0 }} 项行动</small
              ></span
            ><StatusTag :status="m.status" /></router-link
          ><el-empty
            v-if="!data.recentMeetings.length"
            description="还没有会议，从第一次记录开始"
            ><el-button type="primary" @click="$router.push('/meetings/new')"
              >新建会议</el-button
            ></el-empty
          >
        </section>
        <section class="panel">
          <div class="panel-title">
            <h2>今日待办</h2>
            <small>{{ data.todayTodos.length }} 项</small>
          </div>
          <router-link
            v-for="t in data.todayTodos"
            :key="t.id"
            :to="`/meetings/${t.meetingId}?tab=actions`"
            ><div class="todo-row">
              <p>{{ t.task }}</p>
              <small>截止 {{ t.deadline }} · </small
              ><StatusTag :status="t.status" /></div></router-link
          ><el-empty
            v-if="!data.todayTodos.length"
            description="今天暂无待办"
            :image-size="80"
          />
        </section></div
    ></template>
  </div>
</template>
