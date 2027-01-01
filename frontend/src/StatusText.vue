<script setup>
defineProps({ text: { type: String, required: true } });
</script>
<template>
  <span
    class="record-status"
    :class="{
      'record-status--success': ['启用', '成功', '已答复'].includes(text),
      'record-status--pending': ['待受理', '未读'].includes(text),
      'record-status--error': ['超时', '失败', '拒绝', '已冻结'].includes(text),
      progress: text === '跟进中',
    }"
    ><i class="record-status-dot" aria-hidden="true"></i>{{ text }}</span
  >
</template>
