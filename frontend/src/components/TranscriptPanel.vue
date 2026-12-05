<script setup lang="ts">
import { watch, nextTick } from "vue";
import type { Schema } from "../api/types";
const props = defineProps<{
  items: Schema["TranscriptSegment"][];
  selected: string;
}>();
watch(
  () => props.selected,
  async (value) => {
    await nextTick();
    if (value) {
      const target = document.getElementById(`transcript-${value}`);
      const container = target?.closest(".transcript-panel");
      if (target && container) {
        container.scrollTo({
          top: target.offsetTop - (container as HTMLElement).offsetTop - 65,
          behavior: "smooth",
        });
        if (window.innerWidth <= 1100)
          target.scrollIntoView({ behavior: "smooth", block: "center" });
      }
    }
  },
);
</script>
<template>
  <aside class="transcript-panel">
    <div class="panel-title">
      <h3 style="margin: 0">会议原文</h3>
      <small>{{ items.length }} 个片段</small>
    </div>
    <article
      v-for="s in items"
      :id="`transcript-${s.refCode}`"
      :key="s.refCode"
      class="transcript-segment"
      :class="{ selected: selected === s.refCode }"
      tabindex="0"
    >
      <header>
        <b>{{ s.refCode }}</b
        ><span>{{ s.speaker }}</span
        ><span
          >{{ Math.floor(s.startMs / 60000) }}:{{
            String(Math.floor(s.startMs / 1000) % 60).padStart(2, "0")
          }}</span
        >
      </header>
      <p>{{ s.content }}</p>
    </article>
    <p v-if="!items.length" class="empty-note">暂无原文片段</p>
  </aside>
</template>
