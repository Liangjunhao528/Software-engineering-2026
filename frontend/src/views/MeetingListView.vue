<script setup lang="ts">
import { ref, onMounted } from "vue";
import { Plus, Search } from "@element-plus/icons-vue";
import { api } from "../api/endpoints";
import type { Schema } from "../api/types";
import { errorText } from "../utils/error";
import PageHeader from "../components/PageHeader.vue";
import StatusTag from "../components/StatusTag.vue";
import LoadError from "../components/LoadError.vue";
const data = ref<Schema["MeetingListResponse"]>(),
  page = ref(1),
  keyword = ref(""),
  status = ref<Schema["MeetingStatus"] | "">(""),
  loading = ref(false),
  error = ref("");
let sequence = 0;
async function load() {
  const current = ++sequence;
  loading.value = true;
  error.value = "";
  try {
    const result = await api.meetings({
      page: page.value,
      size: 20,
      status: status.value || undefined,
      keyword: keyword.value.trim() || undefined,
    });
    if (current === sequence) data.value = result;
  } catch (e) {
    if (current === sequence) error.value = errorText(e);
  } finally {
    if (current === sequence) loading.value = false;
  }
}
function search() {
  page.value = 1;
  load();
}
onMounted(load);
</script>
<template>
  <PageHeader
    title="会议空间"
    description="从一次讨论开始，让信息、共识和行动保持连接。"
    ><el-button
      type="primary"
      :icon="Plus"
      @click="$router.push('/meetings/new')"
      >新建会议</el-button
    ></PageHeader
  >
  <section class="panel">
    <form class="toolbar" @submit.prevent="search">
      <el-input
        v-model="keyword"
        :prefix-icon="Search"
        placeholder="搜索会议标题"
        clearable
        aria-label="搜索会议标题"
        @clear="search"
      /><el-select v-model="status" aria-label="会议状态" @change="search"
        ><el-option label="全部状态" value="" /><el-option
          v-for="(label, value) in {
            DRAFT: '待整理',
            PROCESSING: '整理中',
            CLARIFYING: '待补全',
            READY: '已就绪',
            FAILED: '失败',
          }"
          :key="value"
          :label="label"
          :value="value" /></el-select
      ><el-button native-type="submit" :loading="loading">搜索</el-button>
    </form>
    <LoadError v-if="error" :message="error" @retry="load" /><template v-else
      ><div v-loading="loading" class="table-scroll desktop-table">
        <el-table
          :data="data?.items || []"
          @row-click="
            (row: Schema['MeetingListItem']) =>
              $router.push(`/meetings/${row.id}`)
          "
          ><el-table-column prop="title" label="会议名称" min-width="210"
            ><template #default="{ row }"
              ><el-button
                link
                type="primary"
                @click.stop="$router.push(`/meetings/${row.id}`)"
                >{{ row.title }}</el-button
              ></template
            ></el-table-column
          ><el-table-column
            prop="meetingDate"
            label="会议日期"
            width="125"
          /><el-table-column label="时长" width="90"
            ><template #default="{ row }"
              >{{ row.durationMin }} 分钟</template
            ></el-table-column
          ><el-table-column label="状态" width="105"
            ><template #default="{ row }"
              ><StatusTag :status="row.status" /></template></el-table-column
          ><el-table-column label="行动项" min-width="135"
            ><template #default="{ row }"
              >{{ row.actionCount }} 项 /
              {{ row.pendingCount }} 待确认</template
            ></el-table-column
          ><template #empty
            ><el-empty description="暂无符合条件的会议"
              ><el-button type="primary" @click="$router.push('/meetings/new')"
                >新建会议</el-button
              ></el-empty
            ></template
          ></el-table
        >
      </div>
      <div v-loading="loading" class="mobile-records">
        <router-link
          v-for="m in data?.items || []"
          :key="m.id"
          :to="`/meetings/${m.id}`"
          class="mobile-record"
          ><div class="record-top">
            <small>{{ m.meetingDate }}</small
            ><StatusTag :status="m.status" />
          </div>
          <h3>{{ m.title }}</h3>
          <div class="record-meta">
            <span>{{ m.durationMin }} 分钟</span
            ><span
              >{{ m.actionCount }} 项行动 / {{ m.pendingCount }} 待确认</span
            >
          </div></router-link
        ><el-empty
          v-if="data && !data.items.length"
          description="暂无符合条件的会议"
          ><el-button type="primary" @click="$router.push('/meetings/new')"
            >新建会议</el-button
          ></el-empty
        >
      </div>
      <div class="pagination">
        <el-pagination
          v-model:current-page="page"
          :page-size="20"
          :total="data?.total || 0"
          layout="prev, pager, next"
          :pager-count="5"
          @current-change="load"
        /></div
    ></template>
  </section>
</template>
