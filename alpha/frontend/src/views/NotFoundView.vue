<template>
  <el-result
    icon="info"
    title="页面不存在"
    sub-title="请检查链接或返回会议列表。"
    ><template #extra
      ><el-button type="primary" @click="$router.push('/meetings')"
        >查看会议</el-button
      ></template
    ></el-result
  >
</template>
