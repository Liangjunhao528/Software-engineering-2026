<template>
  <el-result
    icon="warning"
    title="403 · 无管理员权限"
    sub-title="当前账号可以继续使用会议与行动项功能。"
    ><template #extra
      ><el-button type="primary" @click="$router.push('/')"
        >返回工作台</el-button
      ></template
    ></el-result
  >
</template>
