<script setup lang="ts">
import { ref, watch } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { api } from "../api/endpoints";
import type { ActionItem, Meeting, Schema } from "../api/types";
import { notifyError, errorMessages } from "../utils/error";
import StatusTag from "./StatusTag.vue";
import ActionEditDialog from "./ActionEditDialog.vue";
const props = defineProps<{
  data: Schema["ActionListResponse"];
  meeting: Meeting;
}>();
const emit = defineEmits<{ refresh: []; questions: [] }>();
const selected = ref<ActionItem[]>([]),
  editing = ref<ActionItem | null>(null),
  busy = ref<number | null>(null),
  batchBusy = ref(false),
  batchErrors = ref<string[]>([]);
const selectable = (row: ActionItem) =>
  row.status === "PENDING" && row.confirmable;
watch(
  () => props.data,
  () => {
    selected.value = [];
  },
);
async function command(row: ActionItem, action: Schema["ActionCommand"]) {
  if (busy.value !== null) return;
  if (action === "CANCEL") {
    try {
      await ElMessageBox.confirm(
        "取消后该行动项将变为只读。确认取消？",
        "取消行动项",
        {
          type: "warning",
          confirmButtonText: "确认取消",
          cancelButtonText: "保留",
        },
      );
    } catch {
      return;
    }
  }
  busy.value = row.id;
  try {
    await api.patchAction(row.id, { action });
    ElMessage.success("行动项已更新");
    emit("refresh");
  } catch (e) {
    notifyError(e);
    emit("refresh");
  } finally {
    busy.value = null;
  }
}
async function batch() {
  const ids = selected.value.filter(selectable).map((x) => x.id);
  if (!ids.length || batchBusy.value) return;
  batchBusy.value = true;
  batchErrors.value = [];
  try {
    const result = await api.batchConfirm(ids);
    batchErrors.value = result.results
      .filter((r) => !r.success)
      .map(
        (r) =>
          `#${r.id}：${errorMessages[r.code || ""] || r.message || "确认失败"}`,
      );
    ElMessage.success(
      `已确认 ${result.successCount} 项，失败 ${result.failedCount} 项`,
    );
    emit("refresh");
  } catch (e) {
    notifyError(e);
    emit("refresh");
  } finally {
    batchBusy.value = false;
  }
}
</script>
<template>
  <div class="panel-title">
    <h2>明确负责人，推动下一步</h2>
    <el-button @click="emit('questions')">查看追问</el-button>
  </div>
  <div class="action-stats">
    <span
      >全部<b>{{ data.stats.total }}</b></span
    ><span
      >待确认<b>{{ data.stats.pending }}</b></span
    ><span
      >进行中<b>{{ data.stats.inProgress }}</b></span
    ><span
      >已完成<b>{{ data.stats.done }}</b></span
    ><span
      >完成率<b>{{ Math.round(data.stats.completionRate * 100) }}%</b></span
    >
  </div>
  <div class="toolbar">
    <el-button
      type="primary"
      plain
      :disabled="!selected.length || busy !== null"
      :loading="batchBusy"
      @click="batch"
      >批量确认{{ selected.length ? `（${selected.length}）` : "" }}</el-button
    ><small class="muted">仅可选择信息完整且待确认的行动项</small>
  </div>
  <el-alert
    v-for="message in batchErrors"
    :key="message"
    :title="message"
    type="warning"
    :closable="false"
  />
  <div class="table-scroll desktop-table">
    <el-table
      :data="data.items"
      row-key="id"
      @selection-change="(rows: ActionItem[]) => (selected = rows)"
      ><el-table-column
        type="selection"
        width="42"
        :selectable="selectable" /><el-table-column
        label="任务 / 来源"
        min-width="220"
        ><template #default="{ row }"
          ><div>{{ row.task }}</div>
          <small class="muted"
            >#{{ row.id }} · {{ row.sourceRef || "暂无来源" }}</small
          >
          <div
            v-if="row.status === 'PENDING' && !row.confirmable"
            class="blocked-reason"
          >
            {{ row.blockReasons.join("；") }}
          </div></template
        ></el-table-column
      ><el-table-column label="负责人" min-width="90"
        ><template #default="{ row }">{{
          row.ownerName || "待补全"
        }}</template></el-table-column
      ><el-table-column label="截止" min-width="110"
        ><template #default="{ row }">{{
          row.deadline || "待补全"
        }}</template></el-table-column
      ><el-table-column label="状态" width="100"
        ><template #default="{ row }"
          ><StatusTag :status="row.status" /></template></el-table-column
      ><el-table-column label="操作" min-width="190"
        ><template #default="{ row }"
          ><div class="action-ops">
            <template v-if="row.status === 'PENDING'"
              ><el-tooltip
                :disabled="row.confirmable"
                :content="row.blockReasons.join('；') || '当前不可确认'"
                ><span
                  ><el-button
                    size="small"
                    type="primary"
                    :disabled="!row.confirmable || busy !== null || batchBusy"
                    @click="command(row, 'CONFIRM')"
                    >确认</el-button
                  ></span
                ></el-tooltip
              ><el-button
                size="small"
                :disabled="busy !== null || batchBusy"
                @click="editing = row"
                >编辑</el-button
              ></template
            ><el-button
              v-if="row.status === 'CONFIRMED'"
              size="small"
              type="primary"
              :disabled="busy !== null"
              @click="command(row, 'START')"
              >开始</el-button
            ><el-button
              v-if="row.status === 'IN_PROGRESS'"
              size="small"
              type="success"
              :disabled="busy !== null"
              @click="command(row, 'DONE')"
              >完成</el-button
            ><el-button
              v-if="!['DONE', 'CANCELLED'].includes(row.status)"
              size="small"
              text
              :disabled="busy !== null || batchBusy"
              @click="command(row, 'CANCEL')"
              >取消</el-button
            ><span v-else class="muted">只读</span>
          </div></template
        ></el-table-column
      ><template #empty
        ><el-empty
          description="这次会议暂无行动项"
          :image-size="70" /></template
    ></el-table>
  </div>
  <div class="mobile-records">
    <article v-for="row in data.items" :key="row.id" class="mobile-record">
      <div class="record-top">
        <el-checkbox
          :model-value="selected.some((s) => s.id === row.id)"
          :disabled="!selectable(row)"
          :aria-label="`选择行动项 ${row.id}`"
          @change="
            (checked: string | number | boolean) => {
              selected = checked
                ? [...selected, row]
                : selected.filter((s) => s.id !== row.id);
            }
          "
          >#{{ row.id }}</el-checkbox
        ><StatusTag :status="row.status" />
      </div>
      <h3>{{ row.task }}</h3>
      <div class="record-meta">
        <span>负责人：{{ row.ownerName || "待补全" }}</span
        ><span>截止：{{ row.deadline || "待补全" }}</span
        ><span>来源：{{ row.sourceRef || "暂无" }}</span>
      </div>
      <p
        v-if="row.status === 'PENDING' && !row.confirmable"
        class="blocked-reason"
      >
        {{ row.blockReasons.join("；") }}
      </p>
      <div class="action-ops">
        <template v-if="row.status === 'PENDING'"
          ><el-button
            size="small"
            type="primary"
            :disabled="!row.confirmable || busy !== null || batchBusy"
            @click="command(row, 'CONFIRM')"
            >确认</el-button
          ><el-button
            size="small"
            :disabled="busy !== null || batchBusy"
            @click="editing = row"
            >编辑</el-button
          ></template
        ><el-button
          v-if="row.status === 'CONFIRMED'"
          size="small"
          type="primary"
          :disabled="busy !== null"
          @click="command(row, 'START')"
          >开始</el-button
        ><el-button
          v-if="row.status === 'IN_PROGRESS'"
          size="small"
          type="success"
          :disabled="busy !== null"
          @click="command(row, 'DONE')"
          >完成</el-button
        ><el-button
          v-if="!['DONE', 'CANCELLED'].includes(row.status)"
          size="small"
          text
          :disabled="busy !== null || batchBusy"
          @click="command(row, 'CANCEL')"
          >取消</el-button
        ><span v-else class="muted">只读</span>
      </div>
    </article>
    <el-empty v-if="!data.items.length" description="这次会议暂无行动项" />
  </div>
  <ActionEditDialog
    :item="editing"
    :meeting="meeting"
    @close="editing = null"
    @saved="emit('refresh')"
  />
</template>
