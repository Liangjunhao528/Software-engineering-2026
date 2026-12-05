<script setup lang="ts">
import { computed, ref } from "vue";
import type { Schema } from "../api/types";
import TranscriptPanel from "./TranscriptPanel.vue";
const props = defineProps<{
  minutes: Schema["MinutesResponse"];
  transcript: Schema["TranscriptResponse"];
}>();
const selected = ref("");
const definitions = [
  ["TOPIC", "议题"],
  ["CONCLUSION", "结论"],
  ["DISPUTE", "争议"],
  ["PENDING", "待确认"],
];
const sections = computed(() =>
  definitions.map(([type, title]) => ({
    type,
    title,
    items: [
      ...(props.minutes.sections.find((s) => s.type === type)?.items || []),
    ].sort((a, b) => a.seq - b.seq),
  })),
);
</script>
<template>
  <div class="minutes-grid">
    <div>
      <section v-for="(s, i) in sections" :key="s.type" class="minutes-section">
        <h3>
          <span class="section-number">0{{ i + 1 }}</span
          >{{ s.title }}
        </h3>
        <div v-for="item in s.items" :key="item.id" class="minute-item">
          {{ item.content
          }}<button
            v-for="reference in item.refs"
            :key="reference"
            class="ref-chip"
            :aria-label="`定位原文 ${reference}`"
            @click="selected = reference"
          >
            {{ reference }}
          </button>
        </div>
        <p v-if="!s.items.length" class="muted">本段暂无内容</p>
      </section>
    </div>
    <TranscriptPanel :items="transcript.items" :selected="selected" />
  </div>
</template>
