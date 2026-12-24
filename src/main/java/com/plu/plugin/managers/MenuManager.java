package com.plu.plugin.managers;

import com.plu.plugin.Main;
import com.plu.plugin.commands.user.MenuBindCommand;
import com.plu.plugin.gui.MenuGui;
import com.plu.plugin.util.DynamicCommandRegistry;
import com.plu.plugin.util.Lang;
import com.plu.plugin.util.Placeholders;
import com.plu.plugin.util.Values;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 自定义菜单：YAML 定义，GUI 展示，点击执行命令 / 打开子菜单 / 发放 NBT 物品。
 * 菜单可绑定短命令（/shop 等）与带特定 NBT 标签的物品（右键打开）。
 */
public class MenuManager {

    public static class MenuItem {
        public int slot;
        public String material = "STONE";
        public String name = "";
        public List<String> lore = new ArrayList<>();
        public int amount = 1;
        public String permission = "";
        public List<String> commands = new ArrayList<>();
        /** 左键专属命令；为空时回退到 commands */
        public List<String> leftCommands = new ArrayList<>();
        /** 右键专属命令；为空时回退到 commands */
        public List<String> rightCommands = new ArrayList<>();
        public String open = "";
        public boolean close = false;
        /** 写入物品的 NBT 标签（PersistentDataContainer 键值，键可写 namespace:key，省略命名空间时为 pluessentials） */
        public Map<String, Object> nbt = new LinkedHashMap<>();
        /** 点击时把该图标物品（含 NBT）发放给玩家 */
        public boolean give = false;
        /** 点击音效（Bukkit 音效名，如 UI_BUTTON_CLICK） */
        public String sound = "";
        public float soundVolume = 1.0f;
        public float soundPitch = 1.0f;
        /** 附魔光效 */
        public boolean glow = false;
        /** 自定义模型数据（<=0 表示不设置） */
        public int customModelData = -1;
        /** 玩家头颅皮肤（material 为 PLAYER_HEAD 时生效） */
        public String skullOwner = "";
    }

    /** 菜单绑定的物品：玩家持有并右键即可打开菜单，也可用 /menu item <id> 获取。 */
    public static class BindItem {
        public String material = "";
        public String name = "";
        public List<String> lore = new ArrayList<>();
        public int amount = 1;
        public Map<String, Object> nbt = new LinkedHashMap<>();

        public boolean isActive() {
            return (material != null && !material.isBlank()) || (nbt != null && !nbt.isEmpty());
        }
    }

    public static class Menu {
        public String id;
        public String title = "&8菜单";
        public int size = 27;
        /** 打开菜单所需权限（留空表示只需 plu.menu） */
        public String permission = "";
        /** 打开菜单时的音效 */
        public String openSound = "";
        public List<MenuItem> items = new ArrayList<>();
        /** 短命令：输入 /<bindCommand> 直接打开本菜单 */
        public String bindCommand = "";
        public List<String> bindAliases = new ArrayList<>();
        /** 绑定物品（匹配材质 + NBT） */
        public BindItem bindItem = new BindItem();
    }

    private final Main plugin;
    private final File file;
    private final Map<String, Menu> menus = new LinkedHashMap<>();
    /** 已注册到 CommandMap 的菜单绑定命令：命令名 -> Command */
    private final Map<String, Command> boundCommands = new LinkedHashMap<>();

    public MenuManager(Main plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "menus.yml");
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("menus.enabled", true);
    }

    public synchronized void load() {
        menus.clear();
        if (!file.exists()) {
            createDefault();
            save();
            refreshCommands();
            return;
        }
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = data.getConfigurationSection("menus");
        if (root == null) {
            refreshCommands();
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) continue;
            Menu menu = new Menu();
            menu.id = id;
            menu.title = section.getString("title", "&8" + id);
            menu.size = Values.asInt(section.get("size"), 27);
            menu.permission = section.getString("permission", "");
            if (menu.permission == null) menu.permission = "";
            menu.permission = menu.permission.trim();
            menu.openSound = section.getString("open-sound", "");
            if (menu.openSound == null) menu.openSound = "";
            menu.openSound = menu.openSound.trim();
            menu.bindCommand = cleanCommand(section.getString("bind.command", ""));
            menu.bindAliases = new ArrayList<>();
            for (String alias : stringList(section.get("bind.aliases"))) {
                String clean = cleanCommand(alias);
                if (!clean.isEmpty()) menu.bindAliases.add(clean);
            }
            ConfigurationSection bindSec = section.getConfigurationSection("bind.item");
            if (bindSec != null) {
                menu.bindItem.material = bindSec.getString("material", "");
                menu.bindItem.name = bindSec.getString("name", "");
                menu.bindItem.lore = stringList(bindSec.get("lore"));
                menu.bindItem.amount = Math.max(1, Math.min(64, Values.asInt(bindSec.get("amount"), 1)));
                menu.bindItem.nbt = objectMap(bindSec.get("nbt"));
            }
            for (Map<?, ?> raw : section.getMapList("items")) {
                MenuItem item = new MenuItem();
                item.slot = Values.asInt(raw.get("slot"), 0);
                item.material = raw.get("material") == null ? "STONE" : String.valueOf(raw.get("material"));
                item.name = raw.get("name") == null ? "" : String.valueOf(raw.get("name"));
                item.amount = Values.asInt(raw.get("amount"), 1);
                item.permission = raw.get("permission") == null ? "" : String.valueOf(raw.get("permission"));
                item.open = raw.get("open") == null ? "" : String.valueOf(raw.get("open"));
                item.close = Values.asBool(raw.get("close"), false);
                item.give = Values.asBool(raw.get("give"), false);
                item.nbt = objectMap(raw.get("nbt"));
                item.lore = stringList(raw.get("lore"));
                item.commands = stringList(raw.get("commands"));
                item.leftCommands = stringList(raw.get("left-commands"));
                item.rightCommands = stringList(raw.get("right-commands"));
                item.sound = raw.get("sound") == null ? "" : String.valueOf(raw.get("sound")).trim();
                item.soundVolume = (float) Math.max(0.0, Math.min(5.0, Values.asDouble(raw.get("sound-volume"), 1.0)));
                item.soundPitch = (float) Math.max(0.1, Math.min(2.0, Values.asDouble(raw.get("sound-pitch"), 1.0)));
                item.glow = Values.asBool(raw.get("glow"), false);
                item.customModelData = Values.asInt(raw.get("custom-model-data"), -1);
                item.skullOwner = raw.get("skull-owner") == null ? "" : String.valueOf(raw.get("skull-owner")).trim();
                menu.items.add(item);
            }
            menus.put(id, menu);
        }
        if (!menus.containsKey("main")) {
            createDefault();
            save();
        }
        refreshCommands();
    }

    private void createDefault() {
        Menu main = new Menu();
        main.id = "main";
        main.title = "&8&l服务器菜单";
        main.size = 27;

        main.items.add(item(11, "COMPASS", "&a传送", List.of("&7点击传送到出生点"), "spawn", ""));
        main.items.add(item(13, "GOLD_INGOT", "&6我的余额", List.of("&7查看金币余额"), "money", ""));
        main.items.add(item(15, "BOOK", "&e服务器规则", List.of("&7阅读服务器规则"), "rules", ""));
        menus.put("main", main);
    }

    private MenuItem item(int slot, String material, String name, List<String> lore, String command, String open) {
        MenuItem item = new MenuItem();
        item.slot = slot;
        item.material = material;
        item.name = name;
        item.lore = new ArrayList<>(lore);
        if (command != null && !command.isEmpty()) item.commands.add(command);
        item.open = open == null ? "" : open;
        return item;
    }

    private List<String> stringList(Object raw) {
        List<String> list = new ArrayList<>();
        if (raw instanceof List<?> l) {
            for (Object o : l) if (o != null) list.add(String.valueOf(o));
        } else if (raw instanceof String s && !s.isBlank()) {
            // 允许别名写成 "shop, st 商店" 这样的字符串
            for (String part : s.split("[,，\\s]+")) {
                if (!part.isBlank()) list.add(part);
            }
        }
        return list;
    }

    private Map<String, Object> objectMap(Object raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw instanceof ConfigurationSection sec) {
            for (String key : sec.getKeys(false)) {
                Object value = sec.get(key);
                if (value != null) out.put(key, value);
            }
        } else if (raw instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) out.put(String.valueOf(e.getKey()), e.getValue());
            }
        }
        return out;
    }

    public synchronized void save() {
        YamlConfiguration data = new YamlConfiguration();
        for (Menu menu : menus.values()) {
            String base = "menus." + menu.id;
            data.set(base + ".title", menu.title);
            data.set(base + ".size", menu.size);
            if (menu.permission != null && !menu.permission.isEmpty()) {
                data.set(base + ".permission", menu.permission);
            }
            if (menu.openSound != null && !menu.openSound.isEmpty()) {
                data.set(base + ".open-sound", menu.openSound);
            }
            if (menu.bindCommand != null && !menu.bindCommand.isEmpty()) {
                data.set(base + ".bind.command", menu.bindCommand);
            }
            if (menu.bindAliases != null && !menu.bindAliases.isEmpty()) {
                data.set(base + ".bind.aliases", menu.bindAliases);
            }
            BindItem bind = menu.bindItem;
            if (bind != null && bind.isActive()) {
                if (bind.material != null && !bind.material.isEmpty()) {
                    data.set(base + ".bind.item.material", bind.material);
                }
                if (bind.name != null && !bind.name.isEmpty()) {
                    data.set(base + ".bind.item.name", bind.name);
                }
                if (bind.lore != null && !bind.lore.isEmpty()) {
                    data.set(base + ".bind.item.lore", bind.lore);
                }
                data.set(base + ".bind.item.amount", Math.max(1, Math.min(64, bind.amount)));
                if (bind.nbt != null && !bind.nbt.isEmpty()) {
                    data.set(base + ".bind.item.nbt", bind.nbt);
                }
            }
            List<Map<String, Object>> items = new ArrayList<>();
            for (MenuItem item : menu.items) {
                Map<String, Object> raw = new LinkedHashMap<>();
                raw.put("slot", item.slot);
                raw.put("material", item.material);
                raw.put("name", item.name);
                raw.put("amount", item.amount);
                if (!item.lore.isEmpty()) raw.put("lore", item.lore);
                if (!item.permission.isEmpty()) raw.put("permission", item.permission);
                if (!item.commands.isEmpty()) raw.put("commands", item.commands);
                if (!item.leftCommands.isEmpty()) raw.put("left-commands", item.leftCommands);
                if (!item.rightCommands.isEmpty()) raw.put("right-commands", item.rightCommands);
                if (!item.open.isEmpty()) raw.put("open", item.open);
                if (item.close) raw.put("close", true);
                if (item.give) raw.put("give", true);
                if (!item.nbt.isEmpty()) raw.put("nbt", item.nbt);
                if (item.sound != null && !item.sound.isEmpty()) {
                    raw.put("sound", item.sound);
                    if (item.soundVolume != 1.0f) raw.put("sound-volume", Math.round(item.soundVolume * 100.0) / 100.0);
                    if (item.soundPitch != 1.0f) raw.put("sound-pitch", Math.round(item.soundPitch * 100.0) / 100.0);
                }
                if (item.glow) raw.put("glow", true);
                if (item.customModelData > 0) raw.put("custom-model-data", item.customModelData);
                if (item.skullOwner != null && !item.skullOwner.isEmpty()) raw.put("skull-owner", item.skullOwner);
                items.add(raw);
            }
            data.set(base + ".items", items);
        }
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save menus.yml: " + e.getMessage());
        }
    }

    public synchronized Menu get(String id) {
        return id == null ? null : menus.get(id);
    }

    public synchronized Map<String, Menu> all() {
        return new LinkedHashMap<>(menus);
    }

    public synchronized Menu create(String id, int size) {
        // id 会用于 YAML 键与 Web 路径，限制为安全字符
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}") || menus.containsKey(id)) return null;
        Menu menu = new Menu();
        menu.id = id;
        menu.title = "&8" + id;
        menu.size = size;
        menus.put(id, menu);
        save();
        return menu;
    }

    public synchronized boolean delete(String id) {
        if (id == null || menus.remove(id) == null) return false;
        save();
        refreshCommands();
        return true;
    }

    public synchronized void put(Menu menu) {
        if (menu == null || menu.id == null || menu.id.isEmpty()) return;
        menus.put(menu.id, menu);
        save();
        refreshCommands();
    }

    // ---------------- 打开 / 物品构建 ----------------

    /** 打开菜单；不存在或没有菜单权限时返回 false。 */
    public synchronized boolean open(Player player, String id) {
        Menu menu = get(id);
        if (menu == null) return false;
        if (menu.permission != null && !menu.permission.isBlank() && !player.hasPermission(menu.permission)) return false;
        int size = normalizeSize(menu.size);
        String title = Lang.translate(Placeholders.apply(menu.title, plugin, player));
        MenuGui gui = new MenuGui(menu.id, title, size);
        for (MenuItem item : menu.items) {
            if (item.slot < 0 || item.slot >= size) continue;
            if (item.permission != null && !item.permission.isEmpty() && !player.hasPermission(item.permission)) continue;
            gui.getInventory().setItem(item.slot, buildItem(item, player));
        }
        player.openInventory(gui.getInventory());
        playSound(player, menu.openSound, 1.0f, 1.0f);
        return true;
    }

    /** 解析并播放音效（支持 UI_BUTTON_CLICK、ui.button.click 或 minecraft:ui.button.click）。 */
    public static void playSound(Player player, String name, float volume, float pitch) {
        if (player == null || name == null || name.isBlank()) return;
        try {
            String keyStr = name.trim().toLowerCase(Locale.ROOT).replace('_', '.');
            NamespacedKey key = NamespacedKey.fromString(keyStr.contains(":") ? keyStr : "minecraft:" + keyStr);
            if (key == null) return;
            Sound sound = Registry.SOUNDS.get(key);
            if (sound == null) return;
            player.playSound(player.getLocation(), sound, Math.max(0f, volume), Math.max(0.1f, pitch));
        } catch (Exception ignored) {}
    }

    /** 构建菜单项对应的物品（图标 / 发放均使用此方法，包含 NBT 标签）。 */
    public ItemStack buildItem(MenuItem item) {
        return buildItem(item, null);
    }

    /** 构建菜单项对应的物品，并用指定玩家展开名称 / 描述中的占位符。 */
    public ItemStack buildItem(MenuItem item, Player player) {
        String name = Placeholders.apply(item.name == null ? "" : item.name, plugin, player);
        List<String> lore = new ArrayList<>();
        if (item.lore != null) {
            for (String line : item.lore) lore.add(Placeholders.apply(line, plugin, player));
        }
        return buildItem(name, lore, item.material, item.amount, item.nbt,
                item.glow, item.customModelData, item.skullOwner);
    }

    /** 构建菜单的绑定物品（右键可打开菜单）。 */
    public ItemStack buildBindItem(Menu menu) {
        return buildBindItem(menu, null);
    }

    /** 构建菜单的绑定物品，并用指定玩家展开名称 / 描述中的占位符。 */
    public ItemStack buildBindItem(Menu menu, Player player) {
        if (menu == null) return null;
        BindItem bind = menu.bindItem;
        String material = bind.material == null || bind.material.isBlank() ? "PAPER" : bind.material;
        String name = bind.name == null || bind.name.isBlank() ? "&e菜单: " + menu.id : bind.name;
        String display = Placeholders.apply(name, plugin, player);
        List<String> lore = new ArrayList<>();
        if (bind.lore != null) {
            for (String line : bind.lore) lore.add(Placeholders.apply(line, plugin, player));
        }
        return buildItem(display, lore, material, bind.amount, bind.nbt);
    }

    /** 构建带显示信息与 NBT 标签的物品。 */
    public ItemStack buildItem(String displayName, List<String> lore, String materialName, int amount, Map<String, Object> nbt) {
        return buildItem(displayName, lore, materialName, amount, nbt, false, -1, "");
    }

    /** 构建带显示信息、NBT 标签与视觉选项的物品。 */
    public ItemStack buildItem(String displayName, List<String> lore, String materialName, int amount,
                               Map<String, Object> nbt, boolean glow, int customModelData, String skullOwner) {
        Material material = Material.matchMaterial(materialName == null || materialName.isBlank() ? "STONE" : materialName);
        if (material == null || !material.isItem()) material = Material.STONE;
        int amt = Math.max(1, Math.min(64, amount));
        ItemStack stack = new ItemStack(material, amt);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (displayName != null && !displayName.isEmpty()) meta.setDisplayName(Msg.color(Lang.translate(displayName)));
            if (lore != null && !lore.isEmpty()) meta.setLore(lore.stream().map(l -> Msg.color(Lang.translate(l))).toList());
            applyNbt(meta, nbt);
            if (glow) meta.setEnchantmentGlintOverride(true);
            if (customModelData > 0) meta.setCustomModelData(customModelData);
            if (meta instanceof SkullMeta skull && skullOwner != null && !skullOwner.isBlank()) {
                try {
                    skull.setOwningPlayer(Bukkit.getOfflinePlayer(skullOwner.trim()));
                } catch (Exception ignored) {}
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** 该物品是否匹配某个菜单的绑定物品；匹配返回对应菜单。 */
    public synchronized Menu matchBoundItem(ItemStack stack) {
        if (!isEnabled() || stack == null || stack.getType().isAir()) return null;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return null;
        for (Menu menu : menus.values()) {
            BindItem bind = menu.bindItem;
            if (bind == null || !bind.isActive()) continue;
            if (bind.material != null && !bind.material.isBlank()) {
                Material expected = Material.matchMaterial(bind.material);
                if (expected == null || expected != stack.getType()) continue;
            }
            if (!matchesNbt(meta, bind.nbt)) continue;
            return menu;
        }
        return null;
    }

    // ---------------- NBT 标签（PersistentDataContainer） ----------------

    /** 把配置的 NBT 标签写入物品。 */
    public void applyNbt(ItemMeta meta, Map<String, Object> nbt) {
        if (meta == null || nbt == null || nbt.isEmpty()) return;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        for (Map.Entry<String, Object> e : nbt.entrySet()) {
            if (e.getValue() == null) continue;
            NamespacedKey key = parseKey(e.getKey());
            if (key == null) {
                plugin.getLogger().warning("菜单 NBT 键无效已跳过: " + e.getKey());
                continue;
            }
            Object value = normalizeValue(e.getValue());
            try {
                if (value instanceof Boolean b) pdc.set(key, PersistentDataType.BOOLEAN, b);
                else if (value instanceof Integer i) pdc.set(key, PersistentDataType.INTEGER, i);
                else if (value instanceof Long l) pdc.set(key, PersistentDataType.LONG, l);
                else if (value instanceof Double d) pdc.set(key, PersistentDataType.DOUBLE, d);
                else if (value instanceof Float f) pdc.set(key, PersistentDataType.FLOAT, f);
                else pdc.set(key, PersistentDataType.STRING, String.valueOf(value));
            } catch (Exception ex) {
                plugin.getLogger().warning("菜单 NBT 写入失败 (" + e.getKey() + "): " + ex.getMessage());
            }
        }
    }

    /** 校验物品是否包含全部指定 NBT 标签（值按类型宽松比较）。 */
    public boolean matchesNbt(ItemMeta meta, Map<String, Object> required) {
        if (required == null || required.isEmpty()) return true;
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        for (Map.Entry<String, Object> e : required.entrySet()) {
            if (e.getValue() == null) continue;
            NamespacedKey key = parseKey(e.getKey());
            if (key == null) return false;
            if (!pdcMatches(pdc, key, normalizeValue(e.getValue()))) return false;
        }
        return true;
    }

    private boolean pdcMatches(PersistentDataContainer pdc, NamespacedKey key, Object expected) {
        Object actual;
        try {
            if (pdc.has(key, PersistentDataType.STRING)) actual = pdc.get(key, PersistentDataType.STRING);
            else if (pdc.has(key, PersistentDataType.INTEGER)) actual = pdc.get(key, PersistentDataType.INTEGER);
            else if (pdc.has(key, PersistentDataType.LONG)) actual = pdc.get(key, PersistentDataType.LONG);
            else if (pdc.has(key, PersistentDataType.DOUBLE)) actual = pdc.get(key, PersistentDataType.DOUBLE);
            else if (pdc.has(key, PersistentDataType.FLOAT)) actual = pdc.get(key, PersistentDataType.FLOAT);
            else if (pdc.has(key, PersistentDataType.BOOLEAN)) actual = pdc.get(key, PersistentDataType.BOOLEAN);
            else if (pdc.has(key, PersistentDataType.BYTE)) actual = pdc.get(key, PersistentDataType.BYTE);
            else return false;
        } catch (Exception ignored) {
            return false;
        }
        return valueEquals(actual, expected);
    }

    private static boolean valueEquals(Object actual, Object expected) {
        if (actual == null || expected == null) return false;
        if (actual instanceof Number a && expected instanceof Number b) {
            return Double.compare(a.doubleValue(), b.doubleValue()) == 0;
        }
        if (actual instanceof Number a) {
            try {
                return Double.compare(a.doubleValue(), Double.parseDouble(String.valueOf(expected).trim())) == 0;
            } catch (Exception e) {
                return false;
            }
        }
        if (expected instanceof Number b) {
            try {
                return Double.compare(Double.parseDouble(String.valueOf(actual).trim()), b.doubleValue()) == 0;
            } catch (Exception e) {
                return false;
            }
        }
        if (actual instanceof Boolean a && expected instanceof Boolean b) return a.equals(b);
        return String.valueOf(actual).equals(String.valueOf(expected));
    }

    /**
     * 宽松归一化配置值：字符串里的 true/false、整数、小数会转换类型，
     * 用引号包裹（如 "007"）则强制保留为字符串。
     */
    public static Object normalizeValue(Object raw) {
        if (raw == null) return null;
        if (raw instanceof Boolean || raw instanceof Integer || raw instanceof Long
                || raw instanceof Double || raw instanceof Float) return raw;
        if (raw instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.rint(d) && Math.abs(d) <= Long.MAX_VALUE) {
                long l = (long) d;
                return (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) ? (int) l : l;
            }
            return d;
        }
        String s = String.valueOf(raw).trim();
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1);
        }
        if (s.equalsIgnoreCase("true")) return Boolean.TRUE;
        if (s.equalsIgnoreCase("false")) return Boolean.FALSE;
        if (s.matches("-?\\d+")) {
            try {
                long l = Long.parseLong(s);
                return (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) ? (int) l : l;
            } catch (NumberFormatException ignored) {}
        }
        if (s.matches("-?\\d+\\.\\d+")) {
            try { return Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        }
        return s;
    }

    private NamespacedKey parseKey(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        try {
            String lower = s.toLowerCase(Locale.ROOT);
            if (lower.contains(":")) return NamespacedKey.fromString(lower);
            return new NamespacedKey(plugin, lower);
        } catch (Exception e) {
            return null;
        }
    }

    /** 清理命令名：去掉前导 / 与空白，转小写。 */
    public static String cleanCommand(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        while (s.startsWith("/")) s = s.substring(1).trim();
        return s.toLowerCase(Locale.ROOT);
    }

    // ---------------- 绑定短命令 ----------------

    /**
     * 重新注册菜单绑定的短命令（如 /shop 打开菜单）。
     * 与现有命令冲突时会跳过并输出警告。
     */
    public synchronized void refreshCommands() {
        unregisterCommands();
        if (!isEnabled()) return;
        CommandMap commandMap = DynamicCommandRegistry.resolveCommandMap();
        if (commandMap == null) {
            plugin.getLogger().warning("无法获取 CommandMap，菜单绑定命令未注册。");
            return;
        }
        for (Menu menu : menus.values()) {
            List<String> names = new ArrayList<>();
            if (menu.bindCommand != null && !menu.bindCommand.isBlank()) names.add(menu.bindCommand);
            if (menu.bindAliases != null) names.addAll(menu.bindAliases);
            for (String raw : names) {
                String name = cleanCommand(raw);
                if (name.isEmpty()) continue;
                if (!name.matches("[a-z0-9_-]{1,32}")) {
                    plugin.getLogger().warning("菜单 " + menu.id + " 的绑定命令 /" + name
                            + " 非法（仅允许小写字母、数字、_、-，最长 32 字符），已跳过。");
                    continue;
                }
                if (boundCommands.containsKey(name)) {
                    plugin.getLogger().warning("菜单绑定命令 /" + name + " 重复，已忽略菜单 " + menu.id + "。");
                    continue;
                }
                if (commandMap.getCommand(name) != null) {
                    plugin.getLogger().warning("菜单 " + menu.id + " 的绑定命令 /" + name + " 与现有命令冲突，已跳过。");
                    continue;
                }
                try {
                    MenuBindCommand command = new MenuBindCommand(plugin, name, menu.id);
                    commandMap.register(plugin.getName().toLowerCase(Locale.ROOT), command);
                    boundCommands.put(name, command);
                    plugin.getLogger().info("菜单绑定命令 /" + name + " -> " + menu.id);
                } catch (Exception e) {
                    plugin.getLogger().warning("注册菜单绑定命令 /" + name + " 失败: " + e.getMessage());
                }
            }
        }
    }

    /** 注销本插件注册的全部菜单绑定命令。 */
    public synchronized void unregisterCommands() {
        if (boundCommands.isEmpty()) return;
        CommandMap commandMap = DynamicCommandRegistry.resolveCommandMap();
        if (commandMap != null) {
            for (Command command : boundCommands.values()) {
                DynamicCommandRegistry.unregister(commandMap, command);
            }
        }
        boundCommands.clear();
    }

    public static int normalizeSize(int size) {
        int s = Math.max(9, Math.min(54, size));
        return (s / 9) * 9;
    }
}
