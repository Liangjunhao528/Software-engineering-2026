<script setup lang="ts">
import { ref, watch, onUnmounted } from "vue";
import { onBeforeRouteLeave, useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { api } from "../api/endpoints";
import type { Meeting, Schema } from "../api/types";
import { errorText, notifyError } from "../utils/error";
import { useProgress } from "../composables/useProgress";
import PageHeader from "../components/PageHeader.vue";
import StatusTag from "../components/StatusTag.vue";
import LoadError from "../components/LoadError.vue";
import MinutesPanel from "../components/MinutesPanel.vue";
import ActionTable from "../components/ActionTable.vue";
import QuestionDrawer from "../components/QuestionDrawer.vue";
import ExportButton from "../components/ExportButton.vue";
const route = useRoute(),
  router = useRouter();
const meeting = ref<Meeting>(),
  minutes = ref<Schema["MinutesResponse"]>(),
  transcript = ref<Schema["TranscriptResponse"]>(),
  actions = ref<Schema["ActionListResponse"]>(),
  questions = ref<Schema["QuestionListResponse"]>();
const loading = ref(false),
  error = ref(""),
  resultError = ref(""),
  resultsLoading = ref(false),
  processing = ref(false),
  drawer = ref(false),
  tab = ref("overview");
let generation = 0;
const stages = [
  ["QUEUED", "排队"],
  ["CLEANING", "清洗原文"],
  ["MINUTES", "提炼纪要"],
  ["ACTIONS", "生成行动项"],
  ["QUESTIONS", "生成追问"],
  ["DONE", "完成"],
];
const {
  progress,
  error: progressError,
  running,
  start,
  stop,
} = useProgress(async () => {
  const id = meeting.value?.id;
  if (id) await load(id);
});
async function results() {
  if (
    !meeting.value ||
    !["READY", "CLARIFYING"].includes(meeting.value.status)
  ) {
    drawer.value = false;
    return;
  }
  const id = meeting.value.id;
  const current = generation;
  resultsLoading.value = true;
  resultError.value = "";
  try {
    const [mi, tr, ac, qu] = await Promise.all([
      api.minutes(id),
      api.transcript(id),
      api.actions(id),
      api.questions(id),
    ]);
    if (current !== generation) return;
    minutes.value = mi;
    transcript.value = tr;
    actions.value = ac;
    questions.value = qu;
    const hasOpen = qu.items.some((item) => item.status === "OPEN");
    drawer.value = meeting.value.status === "CLARIFYING" && hasOpen;
  } catch (e) {
    if (current === generation) resultError.value = errorText(e);
  } finally {
    if (current === generation) resultsLoading.value = false;
  }
}
async function load(id = Number(route.params.id)) {
  stop();
  const current = ++generation;
  loading.value = true;
  error.value = "";
  try {
    if (!Number.isSafeInteger(id) || id < 1)
      throw { message: "会议编号不合法" };
    const value = await api.meeting(id);
    if (current !== generation) return;
    meeting.value = value;
    if (["READY", "CLARIFYING"].includes(value.status)) await results();
    else if (value.status === "PROCESSING") void start(id);
    else drawer.value = false;
  } catch (e) {
    if (current === generation) error.value = errorText(e);
  } finally {
    if (current === generation) loading.value = false;
  }
}
async function process() {
  if (!meeting.value || processing.value) return;
  processing.value = true;
  try {
    await api.process(meeting.value.id);
    meeting.value.status = "PROCESSING";
    ElMessage.success("已开始整理");
    void start(meeting.value.id);
  } catch (e) {
    notifyError(e);
    await load();
  } finally {
    processing.value = false;
  }
}
function changeTab(value: string | number) {
  router.replace({ query: { ...route.query, tab: String(value) } });
}
watch(progress, (value) => {
  if (!value || meeting.value?.id !== value.meetingId) return;
  if (value.failed) meeting.value.status = "FAILED";
  else if (value.status === "CLARIFYING") meeting.value.status = "CLARIFYING";
});
function closeDrawer() {
  if (meeting.value?.status !== "CLARIFYING") drawer.value = false;
}
onBeforeRouteLeave(() => {
  if (meeting.value?.status === "CLARIFYING") {
    ElMessage.warning("请先补全会议信息，再离开当前页面");
    return false;
  }
  return true;
});
watch(
  () => route.query.tab,
  (value) => {
    tab.value = ["minutes", "actions"].includes(String(value))
      ? String(value)
      : "overview";
  },
  { immediate: true },
);
watch(
  () => route.params.id,
  () => {
    meeting.value = undefined;
    minutes.value = undefined;
    transcript.value = undefined;
    actions.value = undefined;
    questions.value = undefined;
    drawer.value = false;
    void load();
  },
  { immediate: true },
);
onUnmounted(() => {
  generation++;
  stop();
});
</script>
<template>
  <PageHeader
    :title="meeting?.title || '会议详情'"
    description="回顾讨论、校准共识，明确接下来的行动。"
    ><el-button @click="$router.push('/meetings')">返回列表</el-button
    ><ExportButton
      v-if="meeting"
      :meeting-id="meeting.id"
      :ready="meeting.status === 'READY'" /></PageHeader
  ><LoadError v-if="error" :message="error" @retry="load()" />
  <div v-else v-loading="loading" style="min-height: 300px">
    <template v-if="meeting"
      ><section class="panel">
        <div class="panel-title">
          <h2>会议概览</h2>
          <StatusTag :status="meeting.status" />
        </div>
        <div class="detail-meta">
          <span>{{ meeting.meetingDate }}</span
          ><span>{{ meeting.durationMin }} 分钟</span
          ><span>{{
            meeting.members.map((m) => m.name).join("、") || "暂无参会成员"
          }}</span>
        </div>
        <template v-if="meeting.status === 'DRAFT'"
          ><el-alert
            title="会议已保存，开始整理后将生成纪要与行动项。"
            type="info"
            :closable="false"
          /><el-button type="primary" :loading="processing" @click="process"
            >开始整理</el-button
          ></template
        ><template v-else-if="meeting.status === 'PROCESSING'"
          ><div class="progress-stage">
            <div
              v-for="(stage, i) in stages"
              :key="stage[0]"
              class="stage"
              :class="{
                current: progress?.stage === stage[0],
                finished: i < stages.findIndex((s) => s[0] === progress?.stage),
              }"
            >
              <span>{{ i + 1 }}</span
              >{{ stage[1] }}
            </div>
          </div>
          <p class="muted">
            {{ running ? "正在整理会议，请稍候……" : "进度查询已暂停" }}
            <small v-if="progress"
              >已用时 {{ Math.round(progress.elapsedMs / 1000) }} 秒</small
            >
          </p>
          <el-alert
            v-if="progressError"
            :title="progressError"
            type="error"
            :closable="false"
          /><el-button v-if="!running" @click="start(meeting.id)"
            >重试进度查询</el-button
          ></template
        ><el-alert
          v-else-if="meeting.status === 'CLARIFYING'"
          title="还有关键信息没有确定，请先完成追问补全。"
          type="warning"
          :closable="false"
        /><el-alert
          v-else-if="meeting.status === 'FAILED'"
          title="整理失败，请联系后端负责人排查后重试。"
          type="error"
          :description="progressError"
          :closable="false"
        />
      </section>
      <section class="panel">
        <el-tabs :model-value="tab" @tab-change="changeTab"
          ><el-tab-pane label="会议原文" name="overview" /><el-tab-pane
            label="四段纪要"
            name="minutes"
            :disabled="
              !['READY', 'CLARIFYING'].includes(meeting.status)
            " /><el-tab-pane
            label="行动项与追问"
            name="actions"
            :disabled="!['READY', 'CLARIFYING'].includes(meeting.status)"
        /></el-tabs>
        <div v-if="tab === 'overview'">
          <h3>讨论原文</h3>
          <p
            style="
              white-space: pre-wrap;
              line-height: 2;
              font-size: 14px;
              overflow-wrap: anywhere;
            "
          >
            {{ meeting.rawText }}
          </p>
        </div>
        <template
          v-else-if="['READY', 'CLARIFYING'].includes(meeting.status)"
          ><LoadError
            v-if="resultError"
            :message="resultError"
            @retry="results" />
          <div v-else v-loading="resultsLoading" style="min-height: 150px">
            <MinutesPanel
              v-if="tab === 'minutes' && minutes && transcript"
              :minutes="minutes"
              :transcript="transcript"
            /><ActionTable
              v-if="tab === 'actions' && actions"
              :data="actions"
              :meeting="meeting"
              @refresh="results"
              @questions="drawer = true"
            /></div></template
        ><el-empty v-else description="会议尚未整理完成" />
      </section>
      <QuestionDrawer
        :open="drawer"
        :items="questions?.items || []"
        :meeting-date="meeting.meetingDate"
        :mandatory="meeting.status === 'CLARIFYING'"
        @close="closeDrawer"
        @refresh="load()"
    /></template>
  </div>
</template>
