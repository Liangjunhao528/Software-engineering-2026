<script setup lang="ts">
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import type { FormInstance, FormRules } from "element-plus";
import { api } from "../api/endpoints";
import type { Schema } from "../api/types";
import { notifyError } from "../utils/error";
import PageHeader from "../components/PageHeader.vue";
const router = useRouter(),
  formRef = ref<FormInstance>(),
  saving = ref(false),
  requestKey = ref(crypto.randomUUID());
const localDate = () => {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")}`;
};
const form = reactive<Schema["MeetingCreateRequest"]>({
  title: "",
  meetingDate: localDate(),
  durationMin: 45,
  rawText: "",
  members: [],
});
const rules: FormRules = {
  title: [
    { required: true, message: "请输入会议标题", trigger: "blur" },
    { min: 1, max: 120, message: "标题为 1—120 字", trigger: "blur" },
    {
      validator: (_r, v, cb) =>
        v?.trim() ? cb() : cb(new Error("标题不能为空")),
      trigger: "blur",
    },
  ],
  meetingDate: [
    { required: true, message: "请选择会议日期", trigger: "change" },
  ],
  durationMin: [
    {
      type: "number",
      required: true,
      min: 1,
      max: 1440,
      message: "时长为 1—1440 分钟",
      trigger: "change",
    },
  ],
  rawText: [
    {
      required: true,
      min: 20,
      max: 20000,
      message: "请输入 20—20000 字的会议原文",
      trigger: "blur",
    },
    {
      validator: (_r, v, cb) =>
        v?.trim().length >= 20 ? cb() : cb(new Error("原文至少 20 字")),
      trigger: "blur",
    },
  ],
};
async function submit() {
  if (saving.value) return;
  const valid = await formRef.value?.validate().catch(() => false);
  if (!valid) return;
  if (form.members?.some((m) => !m.name.trim())) {
    ElMessage.warning("请补全成员姓名，或移除空白成员");
    return;
  }
  saving.value = true;
  try {
    const result = await api.create(
      {
        ...form,
        title: form.title.trim(),
        rawText: form.rawText.trim(),
        members: form.members?.map((m) => ({
          name: m.name.trim(),
          ...(m.alias?.trim() ? { alias: m.alias.trim() } : {}),
        })),
      },
      requestKey.value,
    );
    ElMessage.success("会议已创建");
    await router.push(`/meetings/${result.id}`);
  } catch (e) {
    notifyError(e);
  } finally {
    saving.value = false;
  }
}
</script>
<template>
  <PageHeader
    title="新建会议"
    description="保留讨论原文，交给 Agent 提炼纪要与行动项。"
  />
  <div class="form-layout">
    <section class="panel">
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="submit"
        ><h2>会议基本信息</h2>
        <el-form-item label="会议标题" prop="title"
          ><el-input
            v-model="form.title"
            placeholder="例如：产品迭代周会"
            maxlength="120"
            show-word-limit
        /></el-form-item>
        <div class="form-grid">
          <el-form-item label="会议日期" prop="meetingDate"
            ><el-date-picker
              v-model="form.meetingDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择日期"
              :editable="false" /></el-form-item
          ><el-form-item label="会议时长（分钟）" prop="durationMin"
            ><el-input-number
              v-model="form.durationMin"
              :min="1"
              :max="1440"
              :precision="0"
          /></el-form-item>
        </div>
        <el-form-item label="参会成员（可选）"
          ><div class="full-width">
            <div
              v-for="(member, i) in form.members"
              :key="i"
              class="member-row"
            >
              <el-input
                v-model="member.name"
                placeholder="姓名"
                maxlength="40"
                :aria-label="`成员 ${i + 1} 姓名`"
              /><el-input
                v-model="member.alias"
                placeholder="别名（可选）"
                maxlength="40"
                :aria-label="`成员 ${i + 1} 别名`"
              /><el-button @click="form.members?.splice(i, 1)">移除</el-button>
            </div>
            <el-button
              :disabled="(form.members?.length || 0) >= 50"
              @click="form.members?.push({ name: '', alias: '' })"
              >＋ 添加成员</el-button
            >
          </div></el-form-item
        ><el-form-item label="会议原文" prop="rawText"
          ><el-input
            v-model="form.rawText"
            type="textarea"
            :rows="10"
            placeholder="粘贴会议文字记录，建议按“姓名：发言内容”分行。"
            maxlength="20000"
            show-word-limit
        /></el-form-item>
        <p class="form-tip">
          原文至少 20 字。创建后可开始整理，生成议题、结论、争议和待确认事项。
        </p>
        <div class="form-actions">
          <el-button @click="$router.push('/meetings')">取消</el-button
          ><el-button type="primary" native-type="submit" :loading="saving"
            >创建会议</el-button
          >
        </div></el-form
      >
    </section>
    <aside class="panel help-panel">
      <div class="help-number">从原文到行动 / 3 步</div>
      <h2 style="margin-top: 18px">记录，是共识的起点</h2>
      <h3>01 / 保留完整讨论</h3>
      <p>粘贴文字记录，尽量包含发言人和任务的上下文。</p>
      <h3>02 / 整理四段纪要</h3>
      <p>Agent 提炼议题、结论、争议与待确认事项。</p>
      <h3>03 / 补全并确认</h3>
      <p>回答追问，明确负责人和截止时间，再确认行动项。</p>
    </aside>
  </div>
</template>
