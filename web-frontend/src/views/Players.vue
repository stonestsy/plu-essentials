<template>
  <el-card shadow="never">
    <template #header>
      <div style="display:flex;justify-content:space-between;align-items:center">
        <b>在线玩家 ({{ players.length }})</b>
        <span>
          <el-button size="small" @click="limitsVisible = true">分组限制</el-button>
          <el-button size="small" @click="load">刷新</el-button>
        </span>
      </div>
    </template>
    <el-table :data="players" stripe size="small" style="width:100%">
      <el-table-column prop="name" label="玩家" width="140" />
      <el-table-column label="状态" width="200">
        <template #default="{ row }">
          <el-tag size="small" type="primary">{{ row.gamemode }}</el-tag>
          <el-tag v-if="row.flying" size="small" type="warning">飞行</el-tag>
          <el-tag v-if="row.god" size="small" type="danger">神</el-tag>
          <el-tag v-if="row.vanished" size="small" type="info">隐身</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="生命/饥饿" width="110">
        <template #default="{ row }">❤{{ row.health }} 🍗{{ row.food }}</template>
      </el-table-column>
      <el-table-column prop="level" label="等级" width="70" />
      <el-table-column prop="primaryGroup" label="权限组" width="100" />
      <el-table-column prop="balance" label="余额" width="90">
        <template #default="{ row }">{{ row.balance !== undefined ? '$' + row.balance : '-' }}</template>
      </el-table-column>
      <el-table-column prop="world" label="世界" width="120" />
      <el-table-column prop="ping" label="延迟" width="70" />
      <el-table-column label="操作" width="450">
        <template #default="{ row }">
          <el-button size="small" type="success" @click="action(row.name,'heal')">治疗</el-button>
          <el-button size="small" type="primary" @click="action(row.name,'feed')">喂食</el-button>
          <el-button size="small" @click="action(row.name,'fly')">飞行</el-button>
          <el-button size="small" @click="action(row.name,'god')">神</el-button>
          <el-button size="small" type="warning" @click="gm(row.name)">模式</el-button>
          <el-button size="small" @click="msg(row.name)">消息</el-button>
          <el-button size="small" @click="inv(row.name)">背包</el-button>
          <el-button size="small" @click="openLimits(row.name)">限制</el-button>
          <el-button size="small" type="danger" @click="banPlayer(row.name)">封禁</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-dialog v-model="invShow" title="玩家背包" width="600px">
    <el-table :data="invItems" size="small" max-height="400">
      <el-table-column prop="slot" label="槽位" width="60" />
      <el-table-column prop="type" label="物品" />
      <el-table-column prop="amount" label="数量" width="70" />
      <el-table-column prop="name" label="名称" />
    </el-table>
  </el-dialog>
  <el-dialog v-model="limitsShow" :title="'玩家限制 - ' + limitsPlayer" width="540px">
    <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
              title="玩家覆盖优先于分组限制与配置默认值；留空表示不覆盖。" />
    <el-form label-width="110px">
      <el-form-item v-for="d in limitsDefs" :key="d.key" :label="d.label">
        <el-input v-model="limitsForm[d.key]" size="small" style="width:130px"
                  :placeholder="'生效 ' + (limitsEffective[d.key] === null || limitsEffective[d.key] === undefined ? '默认 ' + d.default : limitsEffective[d.key])"
                  @change="savePlayerLimit(d)" />
        <el-tag size="small" :type="sourceTagType(d.key)" style="margin-left:8px">{{ sourceText(d.key) }}</el-tag>
        <span style="margin-left:10px;color:#8b98a9;font-size:12px">范围 {{ d.min }}-{{ d.max }}</span>
      </el-form-item>
    </el-form>
  </el-dialog>
  <GroupLimitsDialog v-model="limitsVisible" :keys="['homes']" />
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'
import GroupLimitsDialog from '../components/GroupLimitsDialog.vue'

const players = ref([])
const limitsVisible = ref(false)
const limitsShow = ref(false)
const limitsPlayer = ref('')
const limitsDefs = ref([])
const limitsForm = reactive({})
const limitsEffective = ref({})
const limitsSources = ref({})

async function openLimits(name) {
  limitsPlayer.value = name
  limitsShow.value = true
  await loadPlayerLimits()
}

async function loadPlayerLimits() {
  const d = await api.get('/api/player-limits/' + encodeURIComponent(limitsPlayer.value))
  limitsDefs.value = d.defs || []
  limitsEffective.value = d.effective || {}
  limitsSources.value = d.sources || {}
  const ov = d.overrides || {}
  Object.keys(limitsForm).forEach(k => delete limitsForm[k])
  for (const def of limitsDefs.value) {
    limitsForm[def.key] = ov[def.key] === undefined ? '' : String(ov[def.key])
  }
}

function sourceText(key) {
  const s = limitsSources.value[key] || 'default'
  if (s === 'player') return '玩家覆盖'
  if (s === 'default') return '默认'
  return '来自 ' + s
}

function sourceTagType(key) {
  const s = limitsSources.value[key] || 'default'
  if (s === 'player') return 'warning'
  return s === 'default' ? 'info' : 'success'
}

async function savePlayerLimit(def) {
  const v = String(limitsForm[def.key] || '').trim()
  if (v !== '' && !/^\d+$/.test(v)) { ElMessage.warning('请输入非负整数，留空表示不覆盖'); return }
  if (v !== '' && (Number(v) < def.min || Number(v) > def.max)) {
    ElMessage.warning(`${def.label} 范围为 ${def.min}-${def.max}`)
    return
  }
  await api.post('/api/player-limits/' + encodeURIComponent(limitsPlayer.value), { key: def.key, value: v })
  ElMessage.success(v === '' ? '已取消覆盖' : '已保存')
  await loadPlayerLimits()
}
const invShow = ref(false)
const invItems = ref([])

onMounted(load)

async function load() {
  const d = await api.get('/api/players')
  players.value = d.players || []
}

async function action(name, act, body = {}) {
  await api.post('/api/players/' + name + '/' + act, body)
  ElMessage.success('操作成功')
  load()
}

async function gm(name) {
  try {
    const { value } = await ElMessageBox.prompt('输入游戏模式 (survival/creative/adventure/spectator)', '切换模式', { inputValue: 'survival' })
    await action(name, 'gamemode', { value })
  } catch {}
}

async function msg(name) {
  try {
    const { value } = await ElMessageBox.prompt('发送消息给 ' + name, '私聊', { inputValue: '' })
    await action(name, 'message', { value })
  } catch {}
}

async function inv(name) {
  const d = await api.post('/api/players/' + name + '/inventory')
  invItems.value = d.inventory || []
  invShow.value = true
}

async function banPlayer(name) {
  try {
    const { value } = await ElMessageBox.prompt('封禁原因 (留空默认)', '封禁 ' + name, { inputValue: '' })
    await api.post('/api/bans', { name, reason: value || '违反服务器规则', duration: '' })
    ElMessage.success('已封禁 ' + name)
    load()
  } catch {}
}
</script>
