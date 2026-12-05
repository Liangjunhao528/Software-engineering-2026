<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { api } from "../../api/endpoints";
import type { Schema } from "../../api/types";
import { errorText } from "../../utils/error";
import PageHeader from "../../components/PageHeader.vue";
import StatusTag from "../../components/StatusTag.vue";
import LoadError from "../../components/LoadError.vue";
const data = ref<Schema["AdminStats"]>(),
  loading = ref(false),
  error = ref("");
const max = computed(() =>
  Math.max(
    1,
    ...(data.value?.trend7d.flatMap((p) => [p.meetings, p.runs]) || []),
  ),
);
const totalModels = computed(
  () => data.value?.modelShare.reduce((a, b) => a + b.runs, 0) || 1,
);
async function load() {
  loading.value = true;
  error.value = "";
  try {
    data.value = await api.admin();
  } catch (e) {
    error.value = errorText(e);
  } finally {
    loading.value = false;
  }
}
onMounted(load);
</script>
<template>
  <PageHeader title="管理后台" description="查看团队使用情况与 Agent 运行概况。"
    ><el-button :loading="loading" @click="load"
      >刷新统计</el-button
    ></PageHeader
  ><LoadError v-if="error" :message="error" @retry="load" />
  <div v-else v-loading="loading" style="min-height: 300px">
    <template v-if="data"
      ><div class="stat-grid">
        <div
          v-for="s in [
            { label: '用户数', value: data.userCount },
            { label: '会议总数', value: data.meetingCount },
            { label: 'Agent 运行次数', value: data.agentRunCount },
            {
              label: '运行成功率',
              value: Math.round(data.successRate * 100) + '%',
            },
          ]"
          :key="s.label"
          class="stat-card"
        >
          <div class="stat-label">{{ s.label }}</div>
          <div class="stat-value">{{ s.value }}</div>
        </div>
      </div>
      <div class="two-columns">
        <section class="panel">
          <div class="panel-title">
            <h2>最近 7 日</h2>
            <small>深蓝：会议 / 浅绿：运行</small>
          </div>
          <div
            class="trend"
            role="img"
            aria-label="最近七日会议与 Agent 运行趋势"
          >
            <div
              v-for="point in data.trend7d"
              :key="point.date"
              class="trend-column"
            >
              <div class="trend-bars">
                <i
                  :style="{ height: (point.meetings / max) * 100 + '%' }"
                  :title="`会议 ${point.meetings}`"
                /><i
                  class="runs"
                  :style="{ height: (point.runs / max) * 100 + '%' }"
                  :title="`运行 ${point.runs}`"
                />
              </div>
              <small
                >{{ point.date.slice(5) }}<br />{{ point.meetings }} /
                {{ point.runs }}</small
              >
            </div>
          </div>
        </section>
        <section class="panel">
          <div class="panel-title"><h2>模型使用占比</h2></div>
          <div
            v-for="model in data.modelShare"
            :key="model.model"
            class="model-row"
          >
            <div>
              <span>{{ model.model }}</span
              ><span>{{ model.runs }} 次</span>
            </div>
            <el-progress
              :percentage="Math.round((model.runs / totalModels) * 100)"
              :stroke-width="7"
            />
          </div>
          <el-empty
            v-if="!data.modelShare.length"
            description="暂无运行记录"
            :image-size="60"
          />
        </section>
      </div>
      <section class="panel" style="margin-top: 20px">
        <div class="panel-title"><h2>最近运行</h2></div>
        <div class="table-scroll desktop-table">
          <el-table :data="data.recentRuns"
            ><el-table-column
              prop="id"
              label="运行编号"
              width="100"
            /><el-table-column
              prop="meetingId"
              label="会议编号"
              width="100"
            /><el-table-column
              prop="model"
              label="模型"
              min-width="140"
            /><el-table-column
              prop="stage"
              label="阶段"
              width="110"
            /><el-table-column label="状态" width="100"
              ><template #default="{ row }"
                ><StatusTag :status="row.status" /></template></el-table-column
            ><el-table-column label="耗时" width="100"
              ><template #default="{ row }"
                >{{ (row.latencyMs / 1000).toFixed(1) }} 秒</template
              ></el-table-column
            ></el-table
          >
        </div>
        <div class="mobile-records">
          <article
            v-for="run in data.recentRuns"
            :key="run.id"
            class="mobile-record"
          >
            <div class="record-top">
              <b>运行 #{{ run.id }}</b
              ><StatusTag :status="run.status" />
            </div>
            <h3>{{ run.model }}</h3>
            <div class="record-meta">
              <span>会议 #{{ run.meetingId }}</span
              ><span
                >{{ run.stage }} /
                {{ (run.latencyMs / 1000).toFixed(1) }} 秒</span
              >
            </div>
          </article>
          <el-empty v-if="!data.recentRuns.length" description="暂无运行记录" />
        </div></section
    ></template>
  </div>
</template>
