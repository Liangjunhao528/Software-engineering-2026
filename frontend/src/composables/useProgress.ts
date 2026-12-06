import { ref, onUnmounted } from "vue";
import { api } from "../api/endpoints";
import type { Schema } from "../api/types";
import { errorText } from "../utils/error";
export function useProgress(onReady: () => Promise<void>) {
  const progress = ref<Schema["ProgressResponse"]>(),
    error = ref(""),
    running = ref(false);
  let timer: ReturnType<typeof setTimeout> | undefined;
  let generation = 0;
  let failures = 0;
  function stop() {
    generation++;
    running.value = false;
    if (timer) clearTimeout(timer);
  }
  async function start(id: number) {
    stop();
    const current = generation;
    running.value = true;
    error.value = "";
    failures = 0;
    async function tick() {
      try {
        const value = await api.progress(id);
        if (current !== generation) return;
        progress.value = value;
        failures = 0;
        if (value.ready || value.clarifying || value.failed) {
          stop();
          if (value.ready || value.clarifying) await onReady();
          else
            error.value = errorText({ code: value.errorCode || "AGENT_001" });
          return;
        }
      } catch (e) {
        if (current !== generation) return;
        failures++;
        if (failures >= 3) {
          stop();
          error.value = "进度查询连续失败 3 次，请检查连接后重试";
          return;
        }
      }
      if (current === generation) timer = setTimeout(tick, 1500);
    }
    await tick();
  }
  onUnmounted(stop);
  return { progress, error, running, start, stop };
}
