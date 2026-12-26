<template>
  <el-card shadow="never">
    <template #header>
      <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
        <b>审计日志 ({{ filtered.length }}/{{ logs.length }})</b>
        <span style="display:flex;align-items:center;gap:8px">
          <el-input v-model="actor" size="small" placeholder="操作者筛选" clearable style="width:140px" />
          <el-input v-model="kw" size="small" placeholder="关键字 / 对象" clearable style="width:170px" />
          <el-select v-model="limit" size="small" style="width:120px" @change="load">
            <el-option :value="100" label="最近 100" />
            <el-option :value="300" label="最近 300" />
            <el-option :value="1000" label="最近 1000" />
          </el-select>
          <el-button size="small" @click="load">刷新</el-button>
          <el-button size="small" type="danger" @click="clearLogs">清空</el-button>
        </span>
      </div>
    </template>
    <el-table :data="filtered" size="small" stripe>
      <el-table-column label="时间" width="170">
        <template #default="{ row }">{{ fmt(row.time) }}</template>
      </el-table-column>
      <el-table-column prop="actor" label="操作者" width="150" />
      <el-table-column prop="action" label="操作" width="150" />
      <el-table-column prop="target" label="对象" width="180" />
      <el-table-column prop="detail" label="详情" />
    </el-table>
    <el-empty v-if="!filtered.length" description="暂无审计记录" :image-size="60" />
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'

const logs = ref([])
const limit = ref(200)
const actor = ref('')
const kw = ref('')

const filtered = computed(() => logs.value.filter(l => {
  if (actor.value && !String(l.actor).toLowerCase().includes(actor.value.toLowerCase())) return false
  if (!kw.value) return true
  const k = kw.value.toLowerCase()
  return [l.action, l.target, l.detail].some(v => String(v || '').toLowerCase().includes(k))
}))

onMounted(load)

async function load() {
  const d = await api.get('/api/audit?limit=' + limit.value)
  logs.value = d.logs || []
}

async function clearLogs() {
  try {
    await ElMessageBox.confirm('确定清空全部审计日志？该操作不可恢复。', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await api.post('/api/audit', {})
  ElMessage.success('已清空')
  await load()
}

function fmt(ts) {
  if (!ts) return '-'
  const d = new Date(ts)
  const p = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} `
    + `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
</script>
