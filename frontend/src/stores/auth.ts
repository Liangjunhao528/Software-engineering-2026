import { defineStore } from "pinia";
import { ref, computed } from "vue";
import { api } from "../api/endpoints";
import type { User } from "../api/types";
function cached(): User | null {
  try {
    return JSON.parse(localStorage.getItem("user") || "null");
  } catch {
    return null;
  }
}
export const useAuth = defineStore("auth", () => {
  const user = ref<User | null>(cached());
  const token = ref(localStorage.getItem("token") || "");
  const isAdmin = computed(() => user.value?.role === "ADMIN");
  async function login(username: string, password: string) {
    const data = await api.login({ username, password });
    token.value = data.token;
    user.value = data.user;
    localStorage.setItem("token", data.token);
    localStorage.setItem("user", JSON.stringify(data.user));
  }
  function logout() {
    token.value = "";
    user.value = null;
    localStorage.removeItem("token");
    localStorage.removeItem("user");
  }
  return { user, token, isAdmin, login, logout };
});
