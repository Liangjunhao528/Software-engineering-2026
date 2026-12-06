<script setup lang="ts">
import { reactive, ref, watch } from "vue";
import { ElMessage } from "element-plus";
import { api } from "../api/endpoints";
import type { ActionItem, Meeting } from "../api/types";
import { notifyError } from "../utils/error";
const props = defineProps<{ item: ActionItem | null; meeting: Meeting }>();
const emit = defineEmits<{ close: []; saved: [] }>();
const busy = ref(false);
const form = reactive({
  task: "",
  ownerName: "",
  deadline: null as string | null,
});
watch(
  () => props.item,
  (item) => {
    if (item) {
      form.task = item.task;
      form.ownerName = item.ownerName ?? "";
      form.deadline = item.deadline ?? null;
    }
  },
  { immediate: true },
);
async function save() {
  if (!props.item || busy.value) return;
  if (!form.task.trim() || form.task.length > 500) {
    ElMessage.warning("任务内容为 1—500 字");
    return;
  }
  if (form.ownerName.trim().length > 40) {
    ElMessage.warning("负责人姓名不能超过 40 字");
    return;
  }
  if (form.deadline && form.deadline < props.meeting.meetingDate) {
    ElMessage.warning("截止日期不能早于会议日期");
    return;
  }
  busy.value = true;
  try {
    await api.patchAction(props.item.id, {
      action: "UPDATE",
      task: form.task.trim(),
      ownerName: form.ownerName.trim() || null,
      deadline: form.deadline || null,
    });
    ElMessage.success("行动项已更新");
    emit("saved");
    emit("close");
  } catch (e) {
    notifyError(e);
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <el-dialog
    :model-value="!!item"
    title="编辑行动项"
    width="500px"
    :close-on-click-modal="!busy"
    @close="emit('close')"
    ><el-form label-position="top" @submit.prevent="save"
      ><el-form-item label="任务内容"
        ><el-input
          v-model="form.task"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit /></el-form-item
      ><el-form-item label="负责人"
        ><el-select
          v-model="form.ownerName"
          clearable
          filterable
          allow-create
          default-first-option
          placeholder="选择参会成员，或直接输入姓名"
          class="full-width"
          ><el-option
            v-for="member in meeting.members"
            :key="member.id"
            :value="member.name"
            :label="member.name" /></el-select
        ><small class="muted">未选择参会人时也可以直接输入负责人姓名</small></el-form-item
      ><el-form-item label="截止日期"
        ><el-date-picker
          v-model="form.deadline"
          type="date"
          value-format="YYYY-MM-DD"
          :editable="false"
          :disabled-date="
            (date: Date) => {
              const d = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
              return d < meeting.meetingDate;
            }
          " /></el-form-item></el-form
    ><template #footer
      ><el-button :disabled="busy" @click="emit('close')">取消</el-button
      ><el-button type="primary" :loading="busy" @click="save"
        >保存修改</el-button
      ></template
    ></el-dialog
  >
</template>
