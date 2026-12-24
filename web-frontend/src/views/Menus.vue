<template>
  <el-row :gutter="16">
    <el-col :span="7">
      <el-card shadow="never">
        <template #header>
          <div style="display:flex;justify-content:space-between;align-items:center">
            <b>菜单列表</b>
            <el-button type="primary" size="small" @click="createVisible = true">新建</el-button>
          </div>
        </template>
        <el-menu :default-active="activeId" @select="select">
          <el-menu-item v-for="m in menus" :key="m.id" :index="m.id">
            {{ m.id }} <span style="margin-left:8px;color:#909399">{{ m.title }}</span>
          </el-menu-item>
        </el-menu>
        <el-empty v-if="!menus.length" description="暂无菜单" :image-size="60" />
      </el-card>
    </el-col>

    <el-col :span="17">
      <el-card v-if="current" shadow="never">
        <template #header>
          <div style="display:flex;justify-content:space-between;align-items:center">
            <b>编辑：{{ current.id }}</b>
            <div>
              <el-button size="small" type="danger" @click="removeMenu">删除菜单</el-button>
              <el-button size="small" type="primary" @click="saveMenu">保存菜单</el-button>
            </div>
          </div>
        </template>

        <el-form label-width="90px">
          <el-form-item label="标题">
            <el-input v-model="current.title" placeholder="支持 & 颜色代码" />
          </el-form-item>
          <el-form-item label="行数">
            <el-input-number v-model="current.size" :min="9" :max="54" :step="9" />
            <span style="margin-left:10px;color:#909399">每行 9 格，9-54</span>
          </el-form-item>
          <el-form-item label="权限节点">
            <el-input v-model="current.permission" placeholder="打开菜单所需权限，留空只需 plu.menu" />
          </el-form-item>
          <el-form-item label="打开音效">
            <el-input v-model="current.openSound" placeholder="如 UI_BUTTON_CLICK（留空无音效）" />
          </el-form-item>
          <el-form-item label="短命令">
            <el-input v-model="current.bindCommand" placeholder="如 shop，输入 /shop 直接打开此菜单" />
          </el-form-item>
          <el-form-item label="命令别名">
            <el-input v-model="current.bindAliasesText" placeholder="多个用逗号或空格分隔，如 st, cd" />
          </el-form-item>
          <el-form-item label="绑定物品">
            <div style="width:100%">
              <el-row :gutter="8">
                <el-col :span="8"><el-input v-model="current.bindItem.material" placeholder="材质，如 COMPASS" /></el-col>
                <el-col :span="8"><el-input v-model="current.bindItem.name" placeholder="物品名称，支持 & 颜色" /></el-col>
                <el-col :span="8"><el-input-number v-model="current.bindItem.amount" :min="1" :max="64" style="width:100%" /></el-col>
              </el-row>
              <el-input v-model="current.bindItem.loreText" type="textarea" :rows="2" placeholder="物品描述，每行一条（可选）" style="margin-top:8px" />
              <el-input v-model="current.bindItem.nbtText" type="textarea" :rows="2" placeholder="NBT 标签，每行一条 key=value，如 menu=shop" style="margin-top:8px" />
              <div style="color:#909399;font-size:12px;margin-top:4px">
                右键持有该物品（材质与 NBT 全部匹配）打开菜单；可用 /menu item {{ current.id }} 获取；潜行时不触发。
              </div>
            </div>
          </el-form-item>
        </el-form>

        <div style="display:flex;justify-content:space-between;align-items:center;margin:10px 0">
          <b>菜单项</b>
          <el-button type="primary" size="small" @click="openItem(null)">添加菜单项</el-button>
        </div>

        <el-table :data="current.items" stripe size="small">
          <el-table-column prop="slot" label="槽位" width="70" />
          <el-table-column prop="material" label="材料" width="130" />
          <el-table-column prop="name" label="名称" />
          <el-table-column prop="permission" label="权限" width="140" />
          <el-table-column label="动作" width="160">
            <template #default="{ row }">
              <span v-if="row.open">打开 {{ row.open }}</span>
              <span v-else>{{ (row.commands || []).join(', ') }}</span>
            </template>
          </el-table-column>
          <el-table-column label="NBT / 发放" width="130">
            <template #default="{ row }">
              <span v-if="Object.keys(row.nbt || {}).length">{{ Object.keys(row.nbt).length }} 个标签</span>
              <el-tag v-if="row.give" size="small" style="margin-left:4px">发放</el-tag>
              <span v-if="!Object.keys(row.nbt || {}).length && !row.give">—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130">
            <template #default="{ $index }">
              <el-button size="small" @click="openItem($index)">编辑</el-button>
              <el-button size="small" type="danger" @click="removeItem($index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
      <el-empty v-else description="请选择或创建一个菜单" />
    </el-col>
  </el-row>

  <el-dialog v-model="createVisible" title="新建菜单" width="380px">
    <el-form label-width="60px">
      <el-form-item label="ID"><el-input v-model="newId" placeholder="英文数字，如 shop" /></el-form-item>
      <el-form-item label="行数"><el-input-number v-model="newSize" :min="9" :max="54" :step="9" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" @click="createMenu">创建</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="itemVisible" :title="itemIndex === null ? '添加菜单项' : '编辑菜单项'" width="560px">
    <el-form label-width="90px">
      <el-row :gutter="10">
        <el-col :span="12"><el-form-item label="槽位"><el-input-number v-model="item.slot" :min="0" :max="53" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="材料"><el-input v-model="item.material" placeholder="COMPASS" /></el-form-item></el-col>
      </el-row>
      <el-form-item label="名称"><el-input v-model="item.name" placeholder="支持 & 颜色代码" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="item.loreText" type="textarea" :rows="2" placeholder="每行一条" /></el-form-item>
      <el-row :gutter="10">
        <el-col :span="12"><el-form-item label="数量"><el-input-number v-model="item.amount" :min="1" :max="64" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="权限"><el-input v-model="item.permission" placeholder="留空所有人可用" /></el-form-item></el-col>
      </el-row>
      <el-form-item label="命令"><el-input v-model="item.commandsText" type="textarea" :rows="3" placeholder="每行一条；console: 前缀为控制台执行" /></el-form-item>
      <el-form-item label="左键命令"><el-input v-model="item.leftCommandsText" type="textarea" :rows="2" placeholder="左键专属命令，每行一条；留空则使用上方命令" /></el-form-item>
      <el-form-item label="右键命令"><el-input v-model="item.rightCommandsText" type="textarea" :rows="2" placeholder="右键专属命令，每行一条；留空则使用上方命令" /></el-form-item>
      <el-form-item label="点击音效">
        <el-row :gutter="8" style="width:100%">
          <el-col :span="12"><el-input v-model="item.sound" placeholder="如 UI_BUTTON_CLICK" /></el-col>
          <el-col :span="6"><el-input-number v-model="item.soundVolume" :min="0" :max="5" :step="0.1" style="width:100%" /></el-col>
          <el-col :span="6"><el-input-number v-model="item.soundPitch" :min="0.1" :max="2" :step="0.1" style="width:100%" /></el-col>
        </el-row>
      </el-form-item>
      <el-row :gutter="10">
        <el-col :span="12"><el-form-item label="发光"><el-switch v-model="item.glow" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="模型数据"><el-input-number v-model="item.customModelData" :min="0" :max="2147483647" style="width:100%" /></el-form-item></el-col>
      </el-row>
      <el-form-item label="头颅玩家"><el-input v-model="item.skullOwner" placeholder="仅 material 为 PLAYER_HEAD 时生效" /></el-form-item>
      <el-form-item label="NBT 标签">
        <el-input v-model="item.nbtText" type="textarea" :rows="2" placeholder="每行一条 key=value，如 menu_item=shop_key；键可写 namespace:key" />
      </el-form-item>
      <el-form-item label="点击发放">
        <el-switch v-model="item.give" />
        <span style="margin-left:10px;color:#909399">点击时把该物品（含 NBT）发给玩家</span>
      </el-form-item>
      <el-row :gutter="10">
        <el-col :span="12"><el-form-item label="打开子菜单"><el-input v-model="item.open" placeholder="菜单 id" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="点击后关闭"><el-switch v-model="item.close" /></el-form-item></el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="itemVisible = false">取消</el-button>
      <el-button type="primary" @click="saveItem">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'

const menus = ref([])
const activeId = ref('')
const current = ref(null)
const createVisible = ref(false)
const newId = ref('')
const newSize = ref(27)
const itemVisible = ref(false)
const itemIndex = ref(null)
const item = reactive({
  slot: 0, material: 'STONE', name: '', loreText: '', amount: 1, permission: '',
  commandsText: '', leftCommandsText: '', rightCommandsText: '',
  nbtText: '', give: false,
  sound: '', soundVolume: 1, soundPitch: 1,
  glow: false, customModelData: 0, skullOwner: '',
  open: '', close: false
})

onMounted(load)

async function load(keep) {
  const d = await api.get('/api/menus')
  menus.value = d.menus || []
  if (keep && menus.value.find(m => m.id === activeId.value)) select(activeId.value)
  else if (menus.value.length) select(menus.value[0].id)
  else current.value = null
}

async function select(id) {
  activeId.value = id
  const d = await api.get('/api/menus/' + id)
  current.value = d
  current.value.items = (current.value.items || []).map(it => ({
    ...it, lore: it.lore || [], commands: it.commands || [],
    leftCommands: it.leftCommands || [], rightCommands: it.rightCommands || [],
    nbt: it.nbt || {}, give: !!it.give,
    sound: it.sound || '', soundVolume: it.soundVolume ?? 1, soundPitch: it.soundPitch ?? 1,
    glow: !!it.glow, customModelData: it.customModelData > 0 ? it.customModelData : 0,
    skullOwner: it.skullOwner || ''
  }))
  current.value.permission = d.permission || ''
  current.value.openSound = d.openSound || ''
  current.value.bindCommand = d.bindCommand || ''
  current.value.bindAliasesText = (d.bindAliases || []).join(', ')
  const bi = d.bindItem || {}
  current.value.bindItem = {
    material: bi.material || '',
    name: bi.name || '',
    amount: bi.amount || 1,
    loreText: (bi.lore || []).join('\n'),
    nbtText: mapToLines(bi.nbt || {})
  }
}

async function createMenu() {
  if (!newId.value) { ElMessage.warning('请填写 ID'); return }
  await api.post('/api/menus', { id: newId.value, size: newSize.value })
  ElMessage.success('已创建')
  createVisible.value = false
  activeId.value = newId.value
  newId.value = ''
  load(true)
}

async function saveMenu() {
  const cur = current.value
  const payload = {
    title: cur.title,
    size: cur.size,
    permission: cur.permission || '',
    openSound: cur.openSound || '',
    items: cur.items,
    bindCommand: cur.bindCommand || '',
    bindAliases: splitAliases(cur.bindAliasesText),
    bindItem: {
      material: cur.bindItem.material || '',
      name: cur.bindItem.name || '',
      amount: cur.bindItem.amount || 1,
      lore: (cur.bindItem.loreText || '').split('\n').map(s => s.trim()).filter(Boolean),
      nbt: linesToMap(cur.bindItem.nbtText)
    }
  }
  await api.put('/api/menus/' + cur.id, payload)
  ElMessage.success('已保存')
  load(true)
}

async function removeMenu() {
  await ElMessageBox.confirm('确定删除菜单 ' + current.value.id + '？', '提示', { type: 'warning' })
  await api.delete('/api/menus/' + current.value.id)
  ElMessage.success('已删除')
  current.value = null
  load()
}

function openItem(index) {
  itemIndex.value = index
  if (index === null) {
    Object.assign(item, {
      slot: 0, material: 'STONE', name: '', loreText: '', amount: 1, permission: '',
      commandsText: '', leftCommandsText: '', rightCommandsText: '',
      nbtText: '', give: false,
      sound: '', soundVolume: 1, soundPitch: 1,
      glow: false, customModelData: 0, skullOwner: '',
      open: '', close: false
    })
  } else {
    const it = current.value.items[index]
    Object.assign(item, {
      slot: it.slot, material: it.material, name: it.name,
      loreText: (it.lore || []).join('\n'), amount: it.amount || 1,
      permission: it.permission || '',
      commandsText: (it.commands || []).join('\n'),
      leftCommandsText: (it.leftCommands || []).join('\n'),
      rightCommandsText: (it.rightCommands || []).join('\n'),
      nbtText: mapToLines(it.nbt || {}), give: !!it.give,
      sound: it.sound || '', soundVolume: it.soundVolume ?? 1, soundPitch: it.soundPitch ?? 1,
      glow: !!it.glow, customModelData: it.customModelData > 0 ? it.customModelData : 0,
      skullOwner: it.skullOwner || '',
      open: it.open || '', close: !!it.close
    })
  }
  itemVisible.value = true
}

function saveItem() {
  const lines = (text) => String(text || '').split('\n').map(s => s.trim()).filter(Boolean)
  const data = {
    slot: item.slot, material: item.material, name: item.name,
    lore: lines(item.loreText),
    amount: item.amount, permission: item.permission,
    commands: lines(item.commandsText),
    leftCommands: lines(item.leftCommandsText),
    rightCommands: lines(item.rightCommandsText),
    nbt: linesToMap(item.nbtText), give: item.give,
    sound: item.sound || '', soundVolume: item.soundVolume, soundPitch: item.soundPitch,
    glow: item.glow, customModelData: item.customModelData || 0, skullOwner: item.skullOwner || '',
    open: item.open, close: item.close
  }
  if (itemIndex.value === null) current.value.items.push(data)
  else current.value.items.splice(itemIndex.value, 1, data)
  itemVisible.value = false
}

function removeItem(index) {
  current.value.items.splice(index, 1)
}

function splitAliases(text) {
  return String(text || '').split(/[,，\s]+/).map(s => s.trim()).filter(Boolean)
}

function mapToLines(obj) {
  return Object.entries(obj || {}).map(([k, v]) => k + '=' + v).join('\n')
}

function linesToMap(text) {
  const out = {}
  for (const line of String(text || '').split('\n')) {
    const s = line.trim()
    if (!s) continue
    const i = s.indexOf('=')
    if (i <= 0) continue
    out[s.slice(0, i).trim()] = s.slice(i + 1).trim()
  }
  return out
}
</script>
