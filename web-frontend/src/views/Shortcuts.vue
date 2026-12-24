<template>
  <el-card shadow="never">
    <template #header>
      <div style="display:flex;justify-content:space-between;align-items:center">
        <b>全局快捷指令</b>
        <el-button type="primary" size="small" @click="openCreate">新建快捷指令</el-button>
      </div>
    </template>

    <el-alert type="info" :closable="false" style="margin-bottom:12px"
              title="快捷指令会直接注册为命令（如 /m）；命令每行一条，玩家身份直接写命令，console: 前缀以控制台身份执行；支持 {player}、{nick} 占位符。" />

    <el-table :data="list" stripe size="small">
      <el-table-column label="指令" width="130">
        <template #default="{ row }"><code>/{{ row.name }}</code></template>
      </el-table-column>
      <el-table-column label="别名" width="160">
        <template #default="{ row }">
          <span v-if="(row.aliases || []).length">{{ row.aliases.map(a => '/' + a).join(', ') }}</span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column prop="description" label="说明" />
      <el-table-column label="权限节点" width="180">
        <template #default="{ row }">{{ row.permission || 'plu.shortcut' }}</template>
      </el-table-column>
      <el-table-column label="冷却" width="80">
        <template #default="{ row }">{{ row.cooldown ? row.cooldown + 's' : '—' }}</template>
      </el-table-column>
      <el-table-column label="命令" min-width="220">
        <template #default="{ row }">
          <div v-for="(c, i) in row.commands" :key="i" style="font-size:12px;color:#8b98a9">/{{ c }}</div>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button size="small" @click="openEdit(row)">编辑</el-button>
          <el-button size="small" type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!list.length" description="暂无快捷指令，点击右上角新建，或编辑 shortcuts.yml" :image-size="60" />
  </el-card>

  <el-dialog v-model="visible" :title="editing ? '编辑快捷指令' : '新建快捷指令'" width="520px">
    <el-form label-width="90px">
      <el-form-item label="指令名">
        <el-input v-model="form.name" :disabled="editing" placeholder="如 m，玩家输入 /m 触发" />
      </el-form-item>
      <el-form-item label="说明">
        <el-input v-model="form.description" placeholder="可选，/shortcut 列表会显示" />
      </el-form-item>
      <el-form-item label="别名">
        <el-input v-model="form.aliasesText" placeholder="多个用逗号分隔，如 m2, main" />
      </el-form-item>
      <el-form-item label="权限节点">
        <el-input v-model="form.permission" placeholder="留空则只需 plu.shortcut（默认所有人可用）" />
      </el-form-item>
      <el-form-item label="冷却(秒)">
        <el-input-number v-model="form.cooldown" :min="0" :max="86400" />
      </el-form-item>
      <el-form-item label="命令">
        <el-input v-model="form.commandsText" type="textarea" :rows="5" placeholder="每行一条，如：&#10;menu main&#10;console: say 欢迎 {player}" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'

const list = ref([])
const visible = ref(false)
const editing = ref(false)
const form = reactive({ name: '', description: '', aliasesText: '', permission: '', cooldown: 0, commandsText: '' })

onMounted(load)

async function load() {
  const d = await api.get('/api/shortcuts')
  list.value = d.shortcuts || []
}

function openCreate() {
  editing.value = false
  Object.assign(form, { name: '', description: '', aliasesText: '', permission: '', cooldown: 0, commandsText: '' })
  visible.value = true
}

function openEdit(row) {
  editing.value = true
  Object.assign(form, {
    name: row.name,
    description: row.description || '',
    aliasesText: (row.aliases || []).join(', '),
    permission: row.permission || '',
    cooldown: row.cooldown || 0,
    commandsText: (row.commands || []).join('\n')
  })
  visible.value = true
}

async function submit() {
  if (!form.name) { ElMessage.warning('请填写指令名'); return }
  const commands = form.commandsText.split('\n').map(s => s.trim()).filter(Boolean)
  if (!commands.length) { ElMessage.warning('至少填写一条命令'); return }
  const payload = {
    description: form.description,
    aliases: form.aliasesText.split(/[,，\s]+/).map(s => s.trim()).filter(Boolean),
    permission: form.permission,
    cooldown: Number(form.cooldown) || 0,
    commands
  }
  if (editing.value) await api.put('/api/shortcuts/' + encodeURIComponent(form.name), payload)
  else await api.post('/api/shortcuts', { ...payload, name: form.name })
  ElMessage.success('已保存')
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm('确定删除快捷指令 /' + row.name + '？', '提示', { type: 'warning' })
  await api.delete('/api/shortcuts/' + encodeURIComponent(row.name))
  ElMessage.success('已删除')
  load()
}
</script>
