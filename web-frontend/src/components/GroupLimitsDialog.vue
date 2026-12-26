<template>
  <el-dialog :model-value="modelValue" title="分组限制" width="760px"
             @update:model-value="v => emit('update:modelValue', v)" @open="load">
    <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
              title="留空表示不单独设置：依次回退父组 → 权限节点 → 配置默认值。修改后立即对在线玩家生效。" />
    <el-table :data="groups" size="small" stripe v-loading="loading">
      <el-table-column prop="name" label="分组" width="150">
        <template #default="{ row }">
          <b>{{ row.name }}</b>
          <el-tag v-if="row.parent" size="small" type="info" style="margin-left:6px">{{ row.parent }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="weight" label="权重" width="70" />
      <el-table-column v-for="d in visibleDefs" :key="d.key" :label="d.label" min-width="140">
        <template #default="{ row }">
          <el-input size="small" :model-value="cellValue(row, d)"
                    :placeholder="'默认 ' + d.default"
                    @change="v => save(row, d, v)" />
        </template>
      </el-table-column>
    </el-table>
    <div style="margin-top:8px;color:#909399;font-size:12px">
      {{ hint }}
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../api'

const props = defineProps({
  modelValue: Boolean,
  // 只显示当前页面相关的限制项；为空则显示全部
  keys: { type: Array, default: () => [] }
})
const emit = defineEmits(['update:modelValue'])

const defs = ref([])
const groups = ref([])
const loading = ref(false)

const visibleDefs = computed(() => props.keys.length
  ? defs.value.filter(d => props.keys.includes(d.key))
  : defs.value)

const hint = computed(() => visibleDefs.value
  .map(d => `${d.label}: ${d.min}-${d.max}，默认 ${d.default}`)
  .join('　'))

async function load() {
  loading.value = true
  try {
    const d = await api.get('/api/group-limits')
    defs.value = d.defs || []
    groups.value = (d.groups || []).slice()
      .sort((a, b) => (b.weight - a.weight) || String(a.name).localeCompare(String(b.name)))
  } finally {
    loading.value = false
  }
}

function cellValue(row, def) {
  const v = row.limits ? row.limits[def.key] : undefined
  return v === undefined || v === null ? '' : String(v)
}

async function save(row, def, raw) {
  const value = String(raw == null ? '' : raw).trim()
  if (value !== '' && !/^\d+$/.test(value)) {
    ElMessage.warning('请输入非负整数，留空表示继承')
    return
  }
  if (value !== '' && (Number(value) < def.min || Number(value) > def.max)) {
    ElMessage.warning(`${def.label} 范围为 ${def.min}-${def.max}`)
    return
  }
  const res = await api.post('/api/group-limits', { group: row.name, key: def.key, value })
  if (res && res.limits) row.limits = res.limits
  ElMessage.success(value === '' ? '已改为继承' : '已保存')
}
</script>
