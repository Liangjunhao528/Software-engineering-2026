<script setup lang="ts">
import { reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { api } from "../api/endpoints";
import type { Question } from "../api/types";
import { notifyError } from "../utils/error";
import StatusTag from "./StatusTag.vue";
const props = defineProps<{
  open: boolean;
  items: Question[];
  meetingDate: string;
  mandatory?: boolean;
}>();
const emit = defineEmits<{ close: []; refresh: [] }>();
const answers = reactive<Record<number, string>>({}),
  busy = ref<number | null>(null);
function requestClose(done: () => void) {
  if (!props.mandatory) done();
}
async function answer(q: Question) {
  if (busy.value !== null) return;
  const value = answers[q.id]?.trim();
  if (!value) {
    ElMessage.warning("请先填写回答");
    return;
  }
  if (q.field === "DEADLINE" && value < props.meetingDate) {
    ElMessage.warning("截止日期不能早于会议日期");
    return;
  }
  busy.value = q.id;
  try {
    await api.answer(
      q.id,
      q.options.length ? { optionValue: value } : { answer: value },
    );
    ElMessage.success("回答已提交，行动项已刷新");
    emit("refresh");
  } catch (e) {
    notifyError(e);
    emit("refresh");
  } finally {
    busy.value = null;
  }
}
async function skip(q: Question) {
  try {
    await ElMessageBox.confirm(
      "跳过后本条追问将关闭，未补全的行动项可能仍无法确认。",
      "跳过追问",
      {
        confirmButtonText: "确定跳过",
        cancelButtonText: "返回",
        type: "warning",
      },
    );
  } catch {
    return;
  }
  if (busy.value !== null) return;
  busy.value = q.id;
  try {
    await api.skip(q.id);
    ElMessage.success("已跳过");
    emit("refresh");
  } catch (e) {
    notifyError(e);
    emit("refresh");
  } finally {
    busy.value = null;
  }
}
</script>
<template>
  <el-drawer
    :model-value="open"
    :title="mandatory ? '请先补全会议信息' : '待补全的信息'"
    size="430px"
    :close-on-click-modal="!mandatory"
    :close-on-press-escape="!mandatory"
    :show-close="!mandatory"
    :before-close="requestClose"
    @close="emit('close')"
    ><p class="muted" style="font-size: 13px; line-height: 1.8">
      {{
        mandatory
          ? "还有关键信息没有确定。请逐条回答，全部补全后会议才能进入“已就绪”。"
          : "明确负责人、截止日期和任务内容，让行动项具备执行条件。"
      }}
    </p>
    <article v-for="q in items" :key="q.id" class="question-card">
      <div class="panel-title">
        <small>{{
          q.actionItemId ? `行动项 #${q.actionItemId}` : "会议级追问"
        }}</small
        ><StatusTag :status="q.status" />
      </div>
      <h3>{{ q.prompt }}</h3>
      <template v-if="q.status === 'OPEN'"
        ><el-select
          v-if="q.options.length"
          v-model="answers[q.id]"
          :filterable="q.field === 'OWNER_MEMBER_ID'"
          :allow-create="q.field === 'OWNER_MEMBER_ID'"
          default-first-option
          :placeholder="
            q.field === 'OWNER_MEMBER_ID'
              ? '选择参会成员，或直接输入姓名'
              : '请选择回答'
          "
          :aria-label="q.prompt"
          ><el-option
            v-for="option in q.options"
            :key="option.value"
            :label="option.label"
            :value="option.value" /></el-select
        ><el-date-picker
          v-else-if="q.field === 'DEADLINE'"
          v-model="answers[q.id]"
          type="date"
          value-format="YYYY-MM-DD"
          :editable="false"
          placeholder="选择截止日期"
        /><el-input
          v-else
          v-model="answers[q.id]"
          type="textarea"
          :maxlength="q.field === 'OWNER_MEMBER_ID' ? 40 : 500"
          :aria-label="q.prompt"
          :placeholder="
            q.field === 'OWNER_MEMBER_ID'
              ? '输入负责人姓名'
              : q.field === 'MISSING_ACTION'
                ? '填写补充的行动项；如确认没有后续动作，输入“无”'
                : '填写回答'
          "
        />
        <div class="question-actions">
          <el-button
            type="primary"
            :loading="busy === q.id"
            :disabled="busy !== null && busy !== q.id"
            @click="answer(q)"
            >提交回答</el-button
          ><el-button
            v-if="!mandatory"
            :disabled="busy !== null"
            @click="skip(q)"
            >跳过</el-button
          >
        </div></template
      >
      <p v-else class="muted">
        {{
          q.status === "ANSWERED"
            ? `已回答：${q.options.find((o) => o.value === q.answer)?.label || q.answer || "已提交"}`
            : "此追问已跳过"
        }}
      </p>
    </article>
    <el-empty v-if="!items.length" description="暂时没有追问"
  /></el-drawer>
</template>
