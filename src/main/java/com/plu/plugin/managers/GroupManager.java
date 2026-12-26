package com.plu.plugin.managers;

import com.plu.plugin.Main;
import com.plu.plugin.storage.DatabaseManager;
import com.plu.plugin.util.Values;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 内置权限组系统：分组、组权限、父子组继承、玩家分组，并把组权限注入 Bukkit 权限体系。
 * 不依赖 LuckPerms 或任何外部权限插件。
 *
 * 权限解析规则：玩家所属分组按权重从高到低依次生效，同一分组内子组优先于父组，
 * 同一节点先出现者生效（"-" 前缀表示否定），因此高权重分组可以覆盖低权重分组的节点。
 */
public class GroupManager {

    public static class Group {
        public final String name;
        public volatile String prefix;
        public volatile int weight;
        /** 父组名（小写），null 表示不继承任何分组。 */
        public volatile String parent;
        /** CopyOnWriteArraySet：保留添加顺序（决定同级节点的否定优先级），且可在 Web 线程安全遍历。 */
        public final Set<String> permissions = new CopyOnWriteArraySet<>();
        /** 分组级数值限制（键见 LIMIT_DEFS），未设置的键回退父组 / 权限节点 / 配置默认值。 */
        public final Map<String, Integer> limits = new ConcurrentHashMap<>();

        public Group(String name) { this.name = name; }
    }

    public static final String DEFAULT_GROUP = "default";

    private final Main plugin;
    private final DatabaseManager db;
    private final File file;
    private FileConfiguration data;

    private final Map<String, Group> groups = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> playerGroups = new ConcurrentHashMap<>();
    /** 玩家级限制覆盖：优先于分组限制。 */
    private final Map<UUID, Map<String, Integer>> playerLimits = new ConcurrentHashMap<>();
    private final Map<UUID, PermissionAttachment> attachments = new ConcurrentHashMap<>();

    public GroupManager(Main plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
        this.file = new File(plugin.getDataFolder(), "groups.yml");
    }

    // ---------------- 生命周期 ----------------

    public void load() {
        // 先读入临时快照，读取失败时保留内存中已有的分组，避免把玩家权限清空
        Map<String, Group> loadedGroups = new LinkedHashMap<>();
        Map<UUID, Set<String>> loadedPlayers = new LinkedHashMap<>();
        Map<UUID, Map<String, Integer>> loadedPlayerLimits = new LinkedHashMap<>();
        FileConfiguration loadedData = null;
        boolean success = true;

        if (db.isEnabled()) {
            try {
                for (Object[] r : db.query("SELECT name,prefix,weight,permissions,parent,limits FROM " + db.getPrefix() + "groups")) {
                    Group g = new Group(String.valueOf(r[0]).toLowerCase(Locale.ROOT));
                    g.prefix = r[1] == null ? "" : (String) r[1];
                    g.weight = Values.asInt(r[2], 0);
                    g.permissions.addAll(splitPermissions((String) r[3]));
                    g.parent = normalizeGroupName(r[4] == null ? null : String.valueOf(r[4]));
                    parseLimits((String) r[5], g.limits);
                    loadedGroups.put(g.name, g);
                }
                for (Object[] r : db.query("SELECT uuid,group_name FROM " + db.getPrefix() + "player_groups")) {
                    try {
                        UUID uuid = UUID.fromString((String) r[0]);
                        loadedPlayers.computeIfAbsent(uuid, k -> new LinkedHashSet<>())
                                .add(String.valueOf(r[1]).toLowerCase(Locale.ROOT));
                    } catch (IllegalArgumentException ignored) {}
                }
                for (Object[] r : db.query("SELECT uuid,limit_key,value FROM " + db.getPrefix() + "player_limits")) {
                    try {
                        UUID uuid = UUID.fromString((String) r[0]);
                        loadedPlayerLimits.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                                .put(String.valueOf(r[1]), Values.asInt(r[2], 0));
                    } catch (IllegalArgumentException ignored) {}
                }
            } catch (Exception e) {
                success = false;
                plugin.getLogger().warning("Failed to load groups from database: " + e.getMessage());
            }
        } else if (file.exists()) {
            try {
                FileConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                ConfigurationSection gs = yaml.getConfigurationSection("groups");
                if (gs != null) {
                    for (String key : gs.getKeys(false)) {
                        Group g = new Group(key.toLowerCase(Locale.ROOT));
                        g.prefix = gs.getString(key + ".prefix", "");
                        g.weight = gs.getInt(key + ".weight", 0);
                        g.parent = normalizeGroupName(gs.getString(key + ".parent"));
                        g.permissions.addAll(gs.getStringList(key + ".permissions"));
                        ConfigurationSection ls = gs.getConfigurationSection(key + ".limits");
                        if (ls != null) {
                            for (String lk : ls.getKeys(false)) g.limits.put(lk, ls.getInt(lk));
                        }
                        loadedGroups.put(g.name, g);
                    }
                }
                ConfigurationSection ps = yaml.getConfigurationSection("players");
                if (ps != null) {
                    for (String key : ps.getKeys(false)) {
                        try {
                            UUID uuid = UUID.fromString(key);
                            Set<String> set = new LinkedHashSet<>();
                            for (String n : ps.getStringList(key)) {
                                String name = normalizeGroupName(n);
                                if (name != null) set.add(name);
                            }
                            if (!set.isEmpty()) loadedPlayers.put(uuid, set);
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
                ConfigurationSection pl = yaml.getConfigurationSection("player-limits");
                if (pl != null) {
                    for (String key : pl.getKeys(false)) {
                        try {
                            UUID uuid = UUID.fromString(key);
                            ConfigurationSection ls = pl.getConfigurationSection(key);
                            if (ls == null) continue;
                            Map<String, Integer> m = new ConcurrentHashMap<>();
                            for (String lk : ls.getKeys(false)) m.put(lk, ls.getInt(lk));
                            if (!m.isEmpty()) loadedPlayerLimits.put(uuid, m);
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
                loadedData = yaml;
            } catch (Exception e) {
                success = false;
                plugin.getLogger().warning("Failed to read groups.yml: " + e.getMessage());
            }
        }

        if (!success) {
            plugin.getLogger().warning("Keeping previously loaded groups in memory (storage read failed).");
            return;
        }

        // 读取成功后再替换内存数据，并摘掉在线玩家身上的旧权限
        if (Bukkit.isPrimaryThread()) {
            for (Player player : Bukkit.getOnlinePlayers()) clear(player);
        }
        attachments.clear();
        groups.clear();
        playerGroups.clear();
        playerLimits.clear();
        data = loadedData;
        groups.putAll(loadedGroups);
        for (Map.Entry<UUID, Set<String>> e : loadedPlayers.entrySet()) {
            memberSet(e.getKey()).addAll(e.getValue());
        }
        playerLimits.putAll(loadedPlayerLimits);

        // 保证默认组存在
        if (!groups.containsKey(DEFAULT_GROUP)) {
            Group def = new Group(DEFAULT_GROUP);
            def.prefix = "";
            def.weight = 0;
            groups.put(DEFAULT_GROUP, def);
            persistGroup(def);
        }

        // 继承关系指向不存在的分组时清理
        boolean changed = false;
        for (Group g : groups.values()) {
            if (g.parent != null && !groups.containsKey(g.parent)) {
                g.parent = null;
                persistGroup(g);
                changed = true;
            }
        }
        if (changed) plugin.getLogger().info("Cleared invalid group parents (target group missing).");

        applyOnline();
    }

    public synchronized void flush() {
        if (db.isEnabled() || data == null) return;
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save groups.yml: " + e.getMessage());
        }
    }

    // ---------------- 分组操作 ----------------

    public Collection<Group> getAll() {
        List<Group> list = new ArrayList<>(groups.values());
        list.sort(Comparator.comparingInt((Group g) -> -g.weight).thenComparing(g -> g.name));
        return list;
    }

    public Group get(String name) {
        return name == null ? null : groups.get(name.trim().toLowerCase(Locale.ROOT));
    }

    public boolean exists(String name) {
        return get(name) != null;
    }

    /** 创建分组；名称非法或已存在返回 null。 */
    public Group create(String name, String prefix, int weight) {
        return create(name, prefix, weight, null);
    }

    /** 创建分组并指定父组；名称非法（含保留名 none / -）、已存在或父组不存在返回 null。 */
    public Group create(String name, String prefix, int weight, String parentName) {
        if (name == null) return null;
        String key = name.trim().toLowerCase(Locale.ROOT);
        // "none" / "-" 在父组参数里有特殊含义，不能作为分组名，否则成员查询与继承解析会不一致
        if (key.isEmpty() || key.equals("none") || key.equals("-")
                || !key.matches("[a-z0-9_\\-]{1,32}")) return null;
        if (groups.containsKey(key)) return null;
        String parent = normalizeGroupName(parentName);
        if (parent != null && !groups.containsKey(parent)) return null;

        Group g = new Group(key);
        g.prefix = prefix == null ? "" : prefix;
        g.weight = weight;
        g.parent = parent;
        groups.put(key, g);
        persistGroup(g);
        refreshAffected(key);
        return g;
    }

    public boolean delete(String name) {
        String key = name == null ? null : name.trim().toLowerCase(Locale.ROOT);
        if (key == null || key.equals(DEFAULT_GROUP) || !groups.containsKey(key)) return false;
        groups.remove(key);

        // 解除所有玩家的该分组
        List<UUID> affected = new ArrayList<>();
        for (Map.Entry<UUID, Set<String>> e : playerGroups.entrySet()) {
            if (e.getValue().remove(key)) affected.add(e.getKey());
        }
        // 继承该分组的子组改为不继承
        for (Group g : groups.values()) {
            if (key.equals(g.parent)) {
                g.parent = null;
                persistGroup(g);
            }
        }
        if (db.isEnabled()) {
            try {
                db.update("DELETE FROM " + db.getPrefix() + "groups WHERE name=?", key);
                db.update("DELETE FROM " + db.getPrefix() + "player_groups WHERE group_name=?", key);
            } catch (Exception ignored) {}
        } else {
            saveYaml();
        }
        for (UUID uuid : affected) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) applyTo(p);
        }
        applyOnline();
        return true;
    }

    public boolean setPrefix(String name, String prefix) {
        Group g = get(name);
        if (g == null) return false;
        g.prefix = prefix == null ? "" : prefix;
        persistGroup(g);
        applyOnline();
        return true;
    }

    public boolean setWeight(String name, int weight) {
        Group g = get(name);
        if (g == null) return false;
        g.weight = weight;
        persistGroup(g);
        applyOnline();
        return true;
    }

    // ---------------- 父子组继承 ----------------

    public String getParent(String name) {
        Group g = get(name);
        return g == null ? null : g.parent;
    }

    /** 直接子组名称（按权重降序）。 */
    public List<String> getChildren(String name) {
        String key = normalizeGroupName(name);
        List<Group> list = new ArrayList<>();
        if (key == null) return new ArrayList<>();
        for (Group g : groups.values()) {
            if (key.equals(g.parent)) list.add(g);
        }
        list.sort(Comparator.comparingInt((Group g) -> -g.weight).thenComparing(g -> g.name));
        List<String> names = new ArrayList<>();
        for (Group g : list) names.add(g.name);
        return names;
    }

    /** 从当前分组向上的继承链（不含自身）。 */
    public List<String> getInheritanceChain(String name) {
        List<String> chain = new ArrayList<>();
        Group g = get(name);
        Set<String> seen = new HashSet<>();
        while (g != null && g.parent != null && seen.add(g.name)) {
            g = groups.get(g.parent);
            if (g == null) break;
            chain.add(g.name);
        }
        return chain;
    }

    /** 设置父组；parentName 为 null / 空 / "none" 时清除继承，形成循环继承时返回 false。 */
    public boolean setParent(String name, String parentName) {
        Group g = get(name);
        if (g == null) return false;
        String parent = normalizeGroupName(parentName);
        if (parent != null) {
            if (parent.equals(g.name)) return false;
            Group pg = groups.get(parent);
            if (pg == null) return false;
            // 循环检测：沿目标父组的继承链向上，若回到自己则拒绝
            Set<String> seen = new HashSet<>();
            seen.add(pg.name);
            String cur = pg.parent;
            while (cur != null && seen.add(cur)) {
                if (cur.equals(g.name)) return false;
                Group next = groups.get(cur);
                cur = next == null ? null : next.parent;
            }
        }
        g.parent = parent;
        persistGroup(g);
        refreshAffected(g.name);
        return true;
    }

    // ---------------- 权限节点 ----------------

    /** 单个权限节点的最大长度。 */
    public static final int MAX_PERMISSION_LENGTH = 100;

    /**
     * 校验权限节点格式：允许可选的 "-" 否定前缀，字符集为字母、数字、下划线、连字符、点与通配符 *。
     * 返回 null 表示合法，否则返回中文错误说明。
     */
    public static String validatePermission(String permission) {
        if (permission == null || permission.trim().isEmpty()) return "权限节点不能为空。";
        String perm = permission.trim();
        if (perm.length() > MAX_PERMISSION_LENGTH) {
            return "权限节点过长（最多 " + MAX_PERMISSION_LENGTH + " 个字符）。";
        }
        String node = perm.startsWith("-") ? perm.substring(1).trim() : perm;
        if (node.isEmpty()) return "权限节点不能为空。";
        if (node.equals("*")) return null;
        if (!node.matches("[a-zA-Z0-9_.*\\-]+")) {
            return "权限节点只能包含字母、数字、下划线、连字符、点和通配符 *。";
        }
        if (node.startsWith(".") || node.endsWith(".") || node.contains("..")) {
            return "点分隔符不能出现在开头、结尾或连续出现。";
        }
        return null;
    }

    /** 节点是否已在服务端注册（未知节点仍可保存，仅用于提示）。 */
    public boolean isRegisteredPermission(String permission) {
        if (permission == null) return false;
        String node = permission.trim();
        if (node.startsWith("-")) node = node.substring(1).trim();
        if (node.isEmpty()) return false;
        try {
            return Bukkit.getPluginManager().getPermission(node) != null;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean addPermission(String groupName, String permission) {
        Group g = get(groupName);
        if (g == null || permission == null) return false;
        if (validatePermission(permission) != null) return false;
        String perm = permission.trim();
        if (!g.permissions.add(perm)) return false;
        persistGroup(g);
        refreshAffected(g.name);
        return true;
    }

    public boolean removePermission(String groupName, String permission) {
        Group g = get(groupName);
        if (g == null || permission == null) return false;
        if (!g.permissions.remove(permission.trim())) return false;
        persistGroup(g);
        refreshAffected(g.name);
        return true;
    }

    // ---------------- 分组数值限制 ----------------

    /** 限制项定义：key 用于存储与 API，page 表示在哪个后台页面编辑。 */
    public record LimitDef(String key, String zhName, String enName, int min, int max, String page) {}

    private static final List<LimitDef> LIMIT_DEFS = List.of(
            new LimitDef("homes", "家园数量", "Home count", 0, 1000, "players"),
            new LimitDef("claims", "领地数量", "Claim count", 0, 1000, "claims"),
            new LimitDef("claim-radius", "领地半径", "Claim radius", 1, 64, "claims"),
            new LimitDef("nickname-length", "昵称长度", "Nickname length", 1, 32, "nicknames"),
            new LimitDef("market-listings", "市场挂单数", "Market listings", 0, 100, "market"));

    public List<LimitDef> getLimitDefs() { return LIMIT_DEFS; }

    public LimitDef limitDef(String key) {
        if (key == null) return null;
        for (LimitDef d : LIMIT_DEFS) if (d.key().equals(key)) return d;
        return null;
    }

    /** 该限制项的配置默认值（分组与权限节点都未设置时生效）。 */
    public int defaultLimit(String key) {
        if (key == null) return 0;
        return switch (key) {
            case "homes" -> plugin.getConfig().getInt("home.default-limit", 5);
            case "claims" -> plugin.getConfig().getInt("claims.max-per-player", 2);
            case "claim-radius" -> plugin.getConfig().getInt("claims.max-radius", 16);
            case "nickname-length" -> plugin.getConfig().getInt("nickname.max-length", 16);
            case "market-listings" -> plugin.getConfig().getInt("market.max-items-per-player", 10);
            default -> 0;
        };
    }

    /** 设置 / 清除某分组的限制；value 为 null 表示清除（回退继承与默认值）。 */
    public boolean setLimit(String groupName, String key, Integer value) {
        Group g = get(groupName);
        LimitDef def = limitDef(key);
        if (g == null || def == null) return false;
        if (value == null) {
            if (g.limits.remove(key) == null) return false;
        } else {
            int v = Math.max(def.min(), Math.min(def.max(), value));
            Integer old = g.limits.put(key, v);
            if (old != null && old == v) return false;
        }
        persistGroup(g);
        refreshAffected(g.name);
        return true;
    }

    /** 玩家生效的限制值：玩家覆盖 → 自身分组 → 父组 → 下一分组…，都没有返回 null。 */
    public Integer getLimit(UUID uuid, String key) {
        if (uuid == null || key == null) return null;
        Map<String, Integer> overrides = playerLimits.get(uuid);
        if (overrides != null) {
            Integer v = overrides.get(key);
            if (v != null) return v;
        }
        for (Group g : orderedGroups(uuid)) {
            Integer v = findGroupLimit(g, key);
            if (v != null) return v;
        }
        return null;
    }

    /** 设置 / 清除玩家级限制覆盖；value 为 null 表示清除。 */
    public boolean setPlayerLimit(UUID uuid, String key, Integer value) {
        LimitDef def = limitDef(key);
        if (uuid == null || def == null) return false;
        Map<String, Integer> map = playerLimits.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
        if (value == null) {
            if (map.remove(key) == null) return false;
            if (map.isEmpty()) playerLimits.remove(uuid);
        } else {
            int v = Math.max(def.min(), Math.min(def.max(), value));
            Integer old = map.put(key, v);
            if (old != null && old == v) return false;
        }
        persistPlayerLimit(uuid, key);
        return true;
    }

    /** 玩家自身的限制覆盖（不含分组），用于后台展示。 */
    public Map<String, Integer> getPlayerLimitOverrides(UUID uuid) {
        Map<String, Integer> m = uuid == null ? null : playerLimits.get(uuid);
        return m == null ? Map.of() : new java.util.LinkedHashMap<>(m);
    }

    /** 某分组生效的限制值（自身 → 父组），未设置返回 null。 */
    public Integer getGroupLimit(String groupName, String key) {
        Group g = get(groupName);
        if (g == null || key == null) return null;
        return findGroupLimit(g, key);
    }

    /** 玩家限制值的来源：player / 分组名 / null（表示未设置，走配置默认值）。 */
    public String getLimitSource(UUID uuid, String key) {
        if (uuid == null || key == null) return null;
        Map<String, Integer> overrides = playerLimits.get(uuid);
        if (overrides != null && overrides.get(key) != null) return "player";
        for (Group g : orderedGroups(uuid)) {
            if (g.limits.get(key) != null) return g.name;
            Set<String> seen = new java.util.HashSet<>();
            String parent = g.parent;
            while (parent != null && seen.add(parent)) {
                Group pg = groups.get(parent);
                if (pg == null) break;
                if (pg.limits.get(key) != null) return pg.name;
                parent = pg.parent;
            }
        }
        return null;
    }

    private Integer findGroupLimit(Group g, String key) {
        Integer v = g.limits.get(key);
        if (v != null) return v;
        Set<String> seen = new java.util.HashSet<>();
        String parent = g.parent;
        while (parent != null && seen.add(parent)) {
            Group pg = groups.get(parent);
            if (pg == null) break;
            v = pg.limits.get(key);
            if (v != null) return v;
            parent = pg.parent;
        }
        return null;
    }

    /** 分组自身的限制（不含继承），用于后台展示。 */
    public Map<String, Integer> getOwnLimits(String groupName) {
        Group g = get(groupName);
        return g == null ? Map.of() : new java.util.LinkedHashMap<>(g.limits);
    }

    static String limitsCsv(Map<String, Integer> limits) {
        if (limits == null || limits.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : limits.entrySet()) {
            if (e.getValue() == null) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    static void parseLimits(String csv, Map<String, Integer> out) {
        if (csv == null || csv.trim().isEmpty()) return;
        for (String part : csv.split(",")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String k = part.substring(0, eq).trim();
            try {
                out.put(k, Integer.parseInt(part.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {}
        }
    }

    // ---------------- 玩家分组 ----------------

    public boolean addPlayer(UUID uuid, String groupName) {
        Group g = get(groupName);
        if (uuid == null || g == null) return false;
        if (!memberSet(uuid).add(g.name)) return false;
        persistPlayerGroups(uuid);
        Player p = Bukkit.getPlayer(uuid);
        if (p != null) applyTo(p);
        return true;
    }

    public boolean removePlayer(UUID uuid, String groupName) {
        Group g = get(groupName);
        if (uuid == null || g == null) return false;
        Set<String> set = playerGroups.get(uuid);
        if (set == null || !set.remove(g.name)) return false;
        if (set.isEmpty()) playerGroups.remove(uuid);
        persistPlayerGroups(uuid);
        Player p = Bukkit.getPlayer(uuid);
        if (p != null) applyTo(p);
        return true;
    }

    /** 玩家显式所属分组（按权重降序）。 */
    public List<String> getGroups(UUID uuid) {
        Set<String> set = playerGroups.get(uuid);
        if (set == null || set.isEmpty()) return new ArrayList<>(List.of(DEFAULT_GROUP));
        List<Group> list = new ArrayList<>();
        for (String name : set) {
            Group g = groups.get(name);
            if (g != null) list.add(g);
        }
        if (list.isEmpty()) return new ArrayList<>(List.of(DEFAULT_GROUP));
        list.sort(Comparator.comparingInt((Group g) -> -g.weight).thenComparing(g -> g.name));
        List<String> names = new ArrayList<>();
        for (Group g : list) names.add(g.name);
        return names;
    }

    /** 主分组 = 权重最高的分组，无分组时为 default。 */
    public String getPrimaryGroup(UUID uuid) {
        List<String> list = getGroups(uuid);
        return list.isEmpty() ? DEFAULT_GROUP : list.get(0);
    }

    /** 分组前缀：自身为空时向上查找父组前缀。 */
    public String getPrefix(UUID uuid) {
        Group g = get(getPrimaryGroup(uuid));
        Set<String> seen = new HashSet<>();
        while (g != null && seen.add(g.name)) {
            if (g.prefix != null && !g.prefix.isEmpty()) return g.prefix;
            g = g.parent == null ? null : groups.get(g.parent);
        }
        return "";
    }

    /** 玩家通过分组（含继承）获得的全部权限，"-" 前缀表示否定节点。 */
    public Set<String> effectivePermissions(UUID uuid) {
        Map<String, Boolean> resolved = new LinkedHashMap<>();
        for (Group g : orderedGroups(uuid)) {
            collectPermissions(g, resolved, new HashSet<>());
        }
        Set<String> out = new LinkedHashSet<>();
        for (Map.Entry<String, Boolean> e : resolved.entrySet()) {
            out.add(e.getValue() ? e.getKey() : "-" + e.getKey());
        }
        return out;
    }

    /**
     * 生效顺序：玩家分组按权重从高到低，每个分组自身节点优先于其父组。
     * 先出现的节点会被保留，从而实现"高权重覆盖低权重、子组覆盖父组"。
     */
    private List<Group> orderedGroups(UUID uuid) {
        Set<String> names = new LinkedHashSet<>();
        Set<String> set = playerGroups.get(uuid);
        if (set != null) names.addAll(set);
        names.add(DEFAULT_GROUP);

        List<Group> roots = new ArrayList<>();
        for (String name : names) {
            Group g = groups.get(name);
            if (g != null) roots.add(g);
        }
        roots.sort(Comparator.comparingInt((Group g) -> -g.weight).thenComparing(g -> g.name));

        List<Group> ordered = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        for (Group g : roots) appendChain(g, ordered, visited);
        return ordered;
    }

    private void appendChain(Group g, List<Group> out, Set<String> visited) {
        Group cur = g;
        int guard = 0;
        while (cur != null && visited.add(cur.name) && guard++ < 64) {
            out.add(cur);
            cur = cur.parent == null ? null : groups.get(cur.parent);
        }
    }

    private void collectPermissions(Group g, Map<String, Boolean> resolved, Set<String> visited) {
        if (g == null || !visited.add(g.name)) return;
        for (String raw : g.permissions) {
            if (raw == null) continue;
            String perm = raw.trim();
            if (perm.isEmpty()) continue;
            boolean deny = perm.startsWith("-");
            String node = deny ? perm.substring(1).trim() : perm;
            if (node.isEmpty()) continue;
            resolved.putIfAbsent(node, !deny);
        }
        if (g.parent != null) collectPermissions(groups.get(g.parent), resolved, visited);
    }

    /** 把分组权限注入玩家（覆盖上一次注入），非主线程调用时自动切回主线程。 */
    public void applyTo(Player player) {
        if (player == null || !player.isOnline()) return;
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> applyTo(player));
            return;
        }
        clear(player);
        Set<String> perms = effectivePermissions(player.getUniqueId());
        if (perms.isEmpty()) return;
        try {
            PermissionAttachment attachment = player.addAttachment(plugin);
            for (String raw : perms) {
                String perm = raw.trim();
                if (perm.isEmpty()) continue;
                if (perm.startsWith("-")) {
                    attachment.setPermission(perm.substring(1), false);
                } else {
                    attachment.setPermission(perm, true);
                }
            }
            attachments.put(player.getUniqueId(), attachment);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to apply permissions for " + player.getName() + ": " + e.getMessage());
        }
    }

    public void clear(Player player) {
        if (player == null) return;
        PermissionAttachment old = attachments.remove(player.getUniqueId());
        if (old == null) return;
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> removeAttachment(player, old));
            return;
        }
        removeAttachment(player, old);
    }

    private void removeAttachment(Player player, PermissionAttachment attachment) {
        try {
            player.removeAttachment(attachment);
        } catch (Exception ignored) {}
    }

    /** 重新应用在线玩家权限（重载配置 / 分组结构变化后调用）。 */
    public void applyOnline() {
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, this::applyOnline);
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) applyTo(player);
    }

    private void refreshMembers(String groupName) {
        for (Map.Entry<UUID, Set<String>> e : playerGroups.entrySet()) {
            if (!e.getValue().contains(groupName)) continue;
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) applyTo(p);
        }
    }

    /** 组权限变化会影响直接成员以及所有继承该组的子组成员。 */
    private void refreshAffected(String groupName) {
        Set<String> affected = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(groupName);
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            if (!affected.add(cur)) continue;
            for (Group g : groups.values()) {
                if (cur.equals(g.parent)) queue.add(g.name);
            }
        }
        for (String name : affected) refreshMembers(name);
    }

    // ---------------- 成员查询 ----------------

    /** 显式属于该分组的玩家 UUID 列表（按名称排序）。 */
    public List<UUID> getMembers(String groupName) {
        String key = normalizeGroupName(groupName);
        List<UUID> out = new ArrayList<>();
        if (key == null) return out;
        for (Map.Entry<UUID, Set<String>> e : playerGroups.entrySet()) {
            if (e.getValue().contains(key)) out.add(e.getKey());
        }
        out.sort(Comparator.comparing(this::displayName, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    /** 玩家显示名：在线玩家 > 已知真实名 > Bukkit 离线缓存 > UUID 前 8 位。 */
    public String displayName(UUID uuid) {
        if (uuid == null) return "";
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) return online.getName();
        String known = plugin.getNicknameManager() == null ? null : plugin.getNicknameManager().knownName(uuid);
        if (known != null && !known.isEmpty()) return known;
        try {
            String cached = Bukkit.getOfflinePlayer(uuid).getName();
            if (cached != null && !cached.isEmpty()) return cached;
        } catch (Exception ignored) {}
        return uuid.toString().substring(0, 8);
    }

    // ---------------- 持久化 ----------------

    private void persistGroup(Group g) {
        if (db.isEnabled()) {
            try {
                db.update("INSERT INTO " + db.getPrefix()
                                + "groups (name,prefix,weight,permissions,parent,limits) VALUES (?,?,?,?,?,?) "
                                + "ON DUPLICATE KEY UPDATE prefix=VALUES(prefix),weight=VALUES(weight),"
                                + "permissions=VALUES(permissions),parent=VALUES(parent),limits=VALUES(limits)",
                        g.name, g.prefix, g.weight, String.join(",", g.permissions), g.parent,
                        limitsCsv(g.limits));
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to save group: " + e.getMessage());
            }
            return;
        }
        saveYaml();
    }

    private void persistPlayerGroups(UUID uuid) {
        if (db.isEnabled()) {
            try {
                db.update("DELETE FROM " + db.getPrefix() + "player_groups WHERE uuid=?", uuid.toString());
                Set<String> set = playerGroups.get(uuid);
                if (set != null) {
                    for (String name : set) {
                        db.update("INSERT INTO " + db.getPrefix() + "player_groups (uuid,group_name) VALUES (?,?)",
                                uuid.toString(), name);
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to save player groups: " + e.getMessage());
            }
            return;
        }
        saveYaml();
    }

    private void persistPlayerLimit(UUID uuid, String key) {
        Map<String, Integer> map = playerLimits.get(uuid);
        Integer value = map == null ? null : map.get(key);
        if (db.isEnabled()) {
            try {
                if (value == null) {
                    db.update("DELETE FROM " + db.getPrefix() + "player_limits WHERE uuid=? AND limit_key=?",
                            uuid.toString(), key);
                } else {
                    db.update("INSERT INTO " + db.getPrefix() + "player_limits (uuid,limit_key,value) VALUES (?,?,?) "
                                    + "ON DUPLICATE KEY UPDATE value=VALUES(value)",
                            uuid.toString(), key, value);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to save player limit: " + e.getMessage());
            }
            return;
        }
        saveYaml();
    }

    /** 用内存中的完整快照重写文件：避免并发保存时写出"正在重建"的半成品。 */
    private synchronized void saveYaml() {
        if (db.isEnabled()) return;
        YamlConfiguration cfg = new YamlConfiguration();
        for (Group g : groups.values()) {
            String base = "groups." + g.name + ".";
            cfg.set(base + "prefix", g.prefix);
            cfg.set(base + "weight", g.weight);
            cfg.set(base + "parent", g.parent);
            cfg.set(base + "permissions", new ArrayList<>(g.permissions));
            for (Map.Entry<String, Integer> l : g.limits.entrySet()) {
                cfg.set(base + "limits." + l.getKey(), l.getValue());
            }
        }
        for (Map.Entry<UUID, Set<String>> e : playerGroups.entrySet()) {
            cfg.set("players." + e.getKey(), new ArrayList<>(e.getValue()));
        }
        for (Map.Entry<UUID, Map<String, Integer>> e : playerLimits.entrySet()) {
            for (Map.Entry<String, Integer> l : e.getValue().entrySet()) {
                cfg.set("player-limits." + e.getKey() + "." + l.getKey(), l.getValue());
            }
        }
        try {
            cfg.save(file);
            data = cfg;
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save groups.yml: " + e.getMessage());
        }
    }

    private List<String> splitPermissions(String csv) {
        if (csv == null || csv.trim().isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (String s : csv.split(",")) {
            String v = s.trim();
            if (!v.isEmpty()) out.add(v);
        }
        return out;
    }

    private Set<String> memberSet(UUID uuid) {
        return playerGroups.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet());
    }

    /** 规范化分组名（允许传入 "none"/"-"/空 表示无父组）。 */
    private static String normalizeGroupName(Object raw) {
        if (raw == null) return null;
        String name = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty() || name.equals("none") || name.equals("-")) return null;
        return name;
    }

    public int groupCount() {
        return groups.size();
    }

    /** 某分组的成员数量（用于后台展示，只统计显式成员）。 */
    public int memberCount(String groupName) {
        String key = normalizeGroupName(groupName);
        if (key == null) return 0;
        int count = 0;
        for (Set<String> set : playerGroups.values()) {
            if (set.contains(key)) count++;
        }
        return count;
    }
}
