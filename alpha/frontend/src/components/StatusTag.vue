<script setup lang="ts">
import { computed } from "vue";
const props = defineProps<{ status: string }>();
const labels: Record<string, string> = {
  DRAFT: "待整理",
  PROCESSING: "整理中",
  CLARIFYING: "待补全",
  READY: "已就绪",
  FAILED: "失败",
  PENDING: "待确认",
  CONFIRMED: "已确认",
  IN_PROGRESS: "进行中",
  DONE: "已完成",
  CANCELLED: "已取消",
  OPEN: "待回答",
  ANSWERED: "已回答",
  SKIPPED: "已跳过",
  SUCCESS: "成功",
  RUNNING: "运行中",
};
const tone = computed(() =>
  ["READY", "DONE", "SUCCESS", "ANSWERED"].includes(props.status)
    ? "success"
    : ["FAILED"].includes(props.status)
      ? "danger"
      : ["PENDING", "OPEN", "CLARIFYING"].includes(props.status)
        ? "warning"
        : ["DRAFT", "CANCELLED", "SKIPPED"].includes(props.status)
          ? "info"
          : "primary",
);
</script>
<template>
  <el-tag :type="tone" effect="light" round>{{
    labels[status] || status
  }}</el-tag>
</template>
