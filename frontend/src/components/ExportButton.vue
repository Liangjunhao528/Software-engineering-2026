<script setup lang="ts">
import { ref } from "vue";
import { Download } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import { api } from "../api/endpoints";
import { notifyError } from "../utils/error";
const props = defineProps<{ meetingId: number; ready: boolean }>();
const busy = ref(false);
async function download() {
  if (busy.value || !props.ready) return;
  busy.value = true;
  try {
    const file = await api.export(props.meetingId);
    if (!file.content?.trim()) throw { message: "导出内容为空，请稍后重试" };
    const url = URL.createObjectURL(
      new Blob([file.content], { type: file.contentType }),
    );
    const a = document.createElement("a");
    a.href = url;
    a.download = file.fileName;
    document.body.append(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    ElMessage.success("Markdown 已导出");
  } catch (e) {
    notifyError(e);
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <el-button
    :icon="Download"
    :disabled="!ready"
    :loading="busy"
    @click="download"
    >导出 Markdown</el-button
  >
</template>
