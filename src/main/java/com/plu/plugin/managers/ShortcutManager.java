package com.plu.plugin.managers;

import com.plu.plugin.Main;
import com.plu.plugin.commands.user.ShortcutRunCommand;
import com.plu.plugin.util.DynamicCommandRegistry;
import com.plu.plugin.util.Placeholders;
import com.plu.plugin.util.Values;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 全局自定义快捷指令：shortcuts.yml 中定义短命令，映射到一组玩家 / 控制台命令。
 * 支持别名、权限节点、冷却、占位符 {player} {nick}，并防止循环调用。
 */
public class ShortcutManager {

    public static class Shortcut {
        /** 命令名（同时作为配置 key） */
        public String name;
        public String description = "";
        public List<String> aliases = new ArrayList<>();
        public List<String> commands = new ArrayList<>();
        /** 留空则只需 plu.shortcut 权限 */
        public String permission = "";
        /** 冷却秒数（仅玩家） */
        public int cooldown = 0;
    }

    private final Main plugin;
    private final File file;
    private final Map<String, Shortcut> shortcuts = new LinkedHashMap<>();
    private final Map<String, Command> boundCommands = new ConcurrentHashMap<>();
    /** shortcut name -> (player uuid -> 上次使用时间 ms) */
    private final Map<String, Map<UUID, Long>> cooldowns = new ConcurrentHashMap<>();
    /** 当前线程正在执行的快捷指令链，用于拦截直接的循环调用 */
    private final ThreadLocal<Deque<String>> executing = ThreadLocal.withInitial(ArrayDeque::new);
    /** 每线程每秒执行次数窗口 [窗口起始 ms, 次数]，防止经由其它命令间接形成循环 */
    private final ThreadLocal<long[]> rateWindow = ThreadLocal.withInitial(() -> new long[]{0L, 0L});
    private static final int MAX_DEPTH = 8;
    private static final int MAX_PER_SECOND = 100;

    public ShortcutManager(Main plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shortcuts.yml");
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("shortcuts.enabled", true);
    }

    // ---------------- 加载 / 保存 ----------------

    public synchronized void load() {
        shortcuts.clear();
        cooldowns.clear();
        if (!file.exists()) {
            try {
                plugin.saveResource("shortcuts.yml", false);
            } catch (Exception ignored) {}
        }
        if (file.exists()) {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection root = data.getConfigurationSection("shortcuts");
            if (root != null) {
                for (String key : root.getKeys(false)) {
                    ConfigurationSection sec = root.getConfigurationSection(key);
                    if (sec == null) continue;
                    String name = cleanName(key);
                    if (!validName(name)) {
                        plugin.getLogger().warning("快捷指令名称 /" + key + " 非法（仅允许小写字母、数字、_、-，最长 32 字符），已跳过。");
                        continue;
                    }
                    Shortcut s = new Shortcut();
                    s.name = name;
                    s.description = sec.getString("description", "");
                    s.permission = sec.getString("permission", "");
                    if (s.permission == null) s.permission = "";
                    s.permission = s.permission.trim();
                    s.cooldown = Math.max(0, Values.asInt(sec.get("cooldown"), 0));
                    s.commands = stringList(sec.get("commands"));
                    s.commands.removeIf(c -> c == null || c.isBlank());
                    List<String> aliases = new ArrayList<>();
                    for (String alias : stringList(sec.get("aliases"))) {
                        String clean = cleanName(alias);
                        if (!clean.isEmpty() && !clean.equals(name) && !aliases.contains(clean)) aliases.add(clean);
                    }
                    s.aliases = aliases;
                    if (s.commands.isEmpty()) {
                        plugin.getLogger().warning("快捷指令 /" + name + " 没有配置 commands，已跳过。");
                        continue;
                    }
                    if (shortcuts.containsKey(name)) {
                        plugin.getLogger().warning("快捷指令 /" + name + " 重复，已跳过后者。");
                        continue;
                    }
                    shortcuts.put(name, s);
                }
            }
        }
        refreshCommands();
    }

    public synchronized void save() {
        YamlConfiguration data = new YamlConfiguration();
        for (Shortcut s : shortcuts.values()) {
            String base = "shortcuts." + s.name;
            if (s.description != null && !s.description.isEmpty()) data.set(base + ".description", s.description);
            if (s.permission != null && !s.permission.isEmpty()) data.set(base + ".permission", s.permission);
            data.set(base + ".cooldown", Math.max(0, s.cooldown));
            data.set(base + ".commands", new ArrayList<>(s.commands));
            if (s.aliases != null && !s.aliases.isEmpty()) data.set(base + ".aliases", new ArrayList<>(s.aliases));
        }
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save shortcuts.yml: " + e.getMessage());
        }
    }

    private List<String> stringList(Object raw) {
        List<String> list = new ArrayList<>();
        if (raw instanceof List<?> l) {
            for (Object o : l) if (o != null) list.add(String.valueOf(o).trim());
        } else if (raw instanceof String s && !s.isBlank()) {
            for (String part : s.split("[,\\s]+")) {
                if (!part.isBlank()) list.add(part.trim());
            }
        }
        return list;
    }

    // ---------------- CRUD ----------------

    public synchronized List<Shortcut> all() {
        return new ArrayList<>(shortcuts.values());
    }

    public synchronized Shortcut get(String name) {
        return name == null ? null : shortcuts.get(cleanName(name));
    }

    /** 新增或更新快捷指令；名称非法或没有命令时返回 false。 */
    public synchronized boolean put(Shortcut s) {
        if (s == null) return false;
        String name = cleanName(s.name);
        if (!validName(name)) return false;
        if (s.commands == null) return false;
        s.name = name;
        s.commands.removeIf(c -> c == null || c.isBlank());
        if (s.commands.isEmpty()) return false;
        List<String> aliases = new ArrayList<>();
        if (s.aliases != null) {
            for (String a : s.aliases) {
                String clean = cleanName(a);
                if (!clean.isEmpty() && !clean.equals(name) && !aliases.contains(clean)) aliases.add(clean);
            }
        }
        s.aliases = aliases;
        s.cooldown = Math.max(0, s.cooldown);
        if (s.permission == null) s.permission = "";
        s.permission = s.permission.trim();
        if (s.description == null) s.description = "";
        shortcuts.put(name, s);
        save();
        refreshCommands();
        return true;
    }

    public synchronized boolean remove(String name) {
        String key = cleanName(name);
        if (shortcuts.remove(key) == null) return false;
        cooldowns.remove(key);
        save();
        refreshCommands();
        return true;
    }

    /** 快捷指令生效所需的权限节点；未配置时使用 plu.shortcut。 */
    public static String effectivePermission(Shortcut s) {
        if (s != null && s.permission != null && !s.permission.isBlank()) return s.permission.trim();
        return "plu.shortcut";
    }

    // ---------------- 动态命令注册 ----------------

    public synchronized void refreshCommands() {
        unregisterCommands();
        if (!isEnabled()) return;
        CommandMap commandMap = DynamicCommandRegistry.resolveCommandMap();
        if (commandMap == null) {
            plugin.getLogger().warning("无法获取 CommandMap，快捷指令未注册。");
            return;
        }
        for (Shortcut s : shortcuts.values()) {
            List<String> names = new ArrayList<>();
            names.add(s.name);
            names.addAll(s.aliases);
            for (String raw : names) {
                String name = cleanName(raw);
                if (!validName(name)) {
                    plugin.getLogger().warning("快捷指令 /" + name + " 名称非法，已跳过。");
                    continue;
                }
                if (boundCommands.containsKey(name)) {
                    plugin.getLogger().warning("快捷指令 /" + name + " 重复，已跳过。");
                    continue;
                }
                if (commandMap.getCommand(name) != null) {
                    plugin.getLogger().warning("快捷指令 /" + name + " 与现有命令冲突，已跳过。");
                    continue;
                }
                try {
                    ShortcutRunCommand cmd = new ShortcutRunCommand(plugin, name, s.name);
                    commandMap.register(plugin.getName().toLowerCase(Locale.ROOT), cmd);
                    boundCommands.put(name, cmd);
                    plugin.getLogger().info("快捷指令 /" + name + " -> " + s.name);
                } catch (Exception e) {
                    plugin.getLogger().warning("注册快捷指令 /" + name + " 失败: " + e.getMessage());
                }
            }
        }
    }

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

    // ---------------- 执行 ----------------

    public static String cleanName(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        while (s.startsWith("/")) s = s.substring(1).trim();
        return s.toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        return name != null && name.matches("[a-z0-9_-]{1,32}");
    }

    /** 执行快捷指令映射的命令列表。 */
    public void execute(Shortcut shortcut, CommandSender sender, String label) {
        if (shortcut == null || sender == null) return;
        if (!sender.hasPermission(effectivePermission(shortcut))) {
            Msg.send(sender, plugin.getPrefix() + "&c你没有使用该快捷指令的权限。");
            return;
        }

        // 冷却（仅玩家）
        if (shortcut.cooldown > 0 && sender instanceof Player player) {
            Map<UUID, Long> map = cooldowns.computeIfAbsent(shortcut.name, k -> new ConcurrentHashMap<>());
            long now = System.currentTimeMillis();
            Long last = map.get(player.getUniqueId());
            if (last != null) {
                long remain = shortcut.cooldown * 1000L - (now - last);
                if (remain > 0) {
                    Msg.send(sender, plugin.getPrefix() + "&c该快捷指令冷却中，还需 &e"
                            + ((remain + 999) / 1000) + " &c秒。");
                    return;
                }
            }
            map.put(player.getUniqueId(), now);
        }

        long now = System.currentTimeMillis();
        long[] window = rateWindow.get();
        if (now - window[0] > 1000L) {
            window[0] = now;
            window[1] = 0;
        }
        window[1]++;
        if (window[1] > MAX_PER_SECOND) {
            if (window[1] == MAX_PER_SECOND + 1) {
                plugin.getLogger().warning("快捷指令执行过于频繁，已暂停（可能存在循环调用）");
            }
            return;
        }

        Deque<String> stack = executing.get();
        if (stack.contains(shortcut.name) || stack.size() >= MAX_DEPTH) {
            plugin.getLogger().warning("检测到快捷指令循环或嵌套过深，已停止执行: " + shortcut.name + " " + stack);
            return;
        }
        stack.push(shortcut.name);
        try {
            for (String raw : shortcut.commands) {
                if (raw == null || raw.isBlank()) continue;
                String line = Placeholders.apply(raw.trim(), plugin, sender)
                        .replace("{shortcut}", shortcut.name);
                boolean asConsole = line.regionMatches(true, 0, "console:", 0, 8);
                if (asConsole) line = line.substring(8).trim();
                if (line.startsWith("/")) line = line.substring(1);
                if (line.isEmpty()) continue;
                // 目标本身是快捷指令时直接递归执行，避免 Bukkit 延迟队列绕过循环检测
                String first = line.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
                Command bound = boundCommands.get(first);
                if (bound instanceof ShortcutRunCommand runCommand) {
                    Shortcut target = get(runCommand.getShortcutName());
                    if (target != null) {
                        CommandSender effective = (asConsole || !(sender instanceof Player))
                                ? Bukkit.getConsoleSender() : sender;
                        execute(target, effective, first);
                        continue;
                    }
                }
                try {
                    if (asConsole || !(sender instanceof Player)) {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
                    } else {
                        ((Player) sender).performCommand(line);
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("快捷指令 " + shortcut.name + " 执行失败 (" + line + "): " + e.getMessage());
                }
            }
        } finally {
            stack.pop();
            if (stack.isEmpty()) executing.remove();
        }
    }
}
