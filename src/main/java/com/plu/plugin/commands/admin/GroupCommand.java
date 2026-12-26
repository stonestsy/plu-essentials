package com.plu.plugin.commands.admin;

import com.plu.plugin.Main;
import com.plu.plugin.managers.GroupManager;
import com.plu.plugin.managers.Msg;
import com.plu.plugin.util.Lang;
import com.plu.plugin.util.PlayerResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** 内置权限组管理命令。 */
public class GroupCommand implements CommandExecutor, TabCompleter {

    private final Main plugin;

    public GroupCommand(Main plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        String sub = args[0].toLowerCase();
        GroupManager gm = plugin.getGroupManager();

        switch (sub) {
            case "list" -> list(sender, gm);
            case "info" -> info(sender, gm, args);
            case "members" -> members(sender, gm, args);
            case "create" -> create(sender, gm, args);
            case "delete" -> delete(sender, gm, args);
            case "prefix" -> prefix(sender, gm, args);
            case "weight" -> weight(sender, gm, args);
            case "parent" -> parent(sender, gm, args);
            case "perm" -> perm(sender, gm, args);
            case "perms" -> perms(sender, gm, args);
            case "limit" -> limit(sender, gm, args);
            case "add" -> addPlayer(sender, gm, args);
            case "remove" -> removePlayer(sender, gm, args);
            case "check" -> check(sender, gm, args);
            default -> {
                Msg.send(sender, plugin.getPrefix() + "&c未知子命令，输入 &e/group &c查看帮助。");
            }
        }
        return true;
    }

    private boolean requireAdmin(CommandSender sender) {
        if (!sender.hasPermission("plu.group.admin")) {
            Msg.send(sender, plugin.getPrefix() + "&c你没有管理权限组的权限。");
            return false;
        }
        return true;
    }

    private void list(CommandSender sender, GroupManager gm) {
        Msg.send(sender, plugin.getPrefix() + "&e权限组 (" + gm.groupCount() + "):");
        for (GroupManager.Group g : gm.getAll()) {
            String parent = g.parent == null
                    ? Lang.pick("&8无", "&8none")
                    : "&f" + g.parent;
            Msg.send(sender, "  &f" + g.name + " &7- 权重 &e" + g.weight
                    + " &7| 前缀 " + (g.prefix == null || g.prefix.isEmpty() ? "&8无" : "&f" + g.prefix)
                    + " &7| 父组 " + parent
                    + " &7| 权限节点 &e" + g.permissions.size());
        }
    }

    private void info(CommandSender sender, GroupManager gm, String[] args) {
        if (args.length < 2) { Msg.send(sender, plugin.getPrefix() + "&c用法: /group info <组名>"); return; }
        GroupManager.Group g = gm.get(args[1]);
        if (g == null) { Msg.send(sender, plugin.getPrefix() + "&c分组不存在。"); return; }
        Msg.send(sender, plugin.getPrefix() + "&e分组: &f" + g.name);
        Msg.send(sender, "  &7权重: &f" + g.weight);
        Msg.send(sender, "  &7前缀: &f" + (g.prefix == null || g.prefix.isEmpty() ? "无" : g.prefix));
        Msg.send(sender, "  &7父组: " + (g.parent == null
                ? Lang.pick("&8无", "&8none")
                : "&f" + g.parent));
        List<String> chain = gm.getInheritanceChain(g.name);
        if (!chain.isEmpty()) {
            Msg.send(sender, "  &7继承链: &f" + String.join(" &7→ &f", chain));
        }
        List<String> children = gm.getChildren(g.name);
        if (!children.isEmpty()) {
            Msg.send(sender, "  &7子组: &f" + String.join("&7, &f", children));
        }
        Msg.send(sender, "  &7成员: &e" + gm.memberCount(g.name));
        if (g.permissions.isEmpty()) {
            Msg.send(sender, "  &7权限节点: &8无");
        } else {
            Msg.send(sender, "  &7权限节点 (&e" + g.permissions.size() + "&7):");
            for (String perm : g.permissions) {
                Msg.send(sender, "    &f- " + perm);
            }
        }
    }

    private void members(CommandSender sender, GroupManager gm, String[] args) {
        if (args.length < 2) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group members <组名>");
            return;
        }
        GroupManager.Group g = gm.get(args[1]);
        if (g == null) { Msg.send(sender, plugin.getPrefix() + "&c分组不存在。"); return; }
        List<UUID> members = gm.getMembers(g.name);
        Msg.send(sender, plugin.getPrefix() + Lang.pick(
                "&e" + g.name + " &7成员 (&e" + members.size() + "&7):",
                "&e" + g.name + " &7members (&e" + members.size() + "&7):"));
        if (members.isEmpty()) {
            Msg.send(sender, Lang.pick("  &8该分组暂无显式成员。", "  &8This group has no explicit members."));
            return;
        }
        for (UUID uuid : members) {
            boolean online = Bukkit.getPlayer(uuid) != null;
            Msg.send(sender, "  &f" + gm.displayName(uuid)
                    + (online ? Lang.pick(" &a[在线]", " &a[online]") : Lang.pick(" &8[离线]", " &8[offline]")));
        }
        Msg.send(sender, Lang.pick("  &8未显式加入任何分组的玩家属于 default 组。",
                "  &8Players not in any explicit group belong to default."));
    }

    private void create(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group create <组名> [前缀] [权重] [父组]");
            return;
        }
        String prefix = args.length > 2 ? args[2] : "";
        int weight = 0;
        if (args.length > 3) {
            try { weight = Integer.parseInt(args[3]); }
            catch (Exception e) { Msg.send(sender, plugin.getPrefix() + "&c权重必须是整数。"); return; }
        }
        String parent = args.length > 4 ? args[4] : null;
        // none / - 与 /group parent 的清除语义保持一致
        if (parent != null && (parent.equalsIgnoreCase("none") || parent.equals("-"))) parent = null;
        if (parent != null && gm.get(parent) == null) {
            Msg.send(sender, plugin.getPrefix() + "&c父组不存在。");
            return;
        }
        GroupManager.Group g = gm.create(args[1], prefix, weight, parent);
        if (g == null) {
            Msg.send(sender, plugin.getPrefix()
                    + "&c创建失败：名称非法（仅限 a-z 0-9 _ -，最长 32，none / - 为保留名）或已存在。");
            return;
        }
        audit(sender, "创建分组", g.name, "prefix=" + prefix + " weight=" + weight
                + " parent=" + (parent == null ? "-" : parent));
        Msg.send(sender, plugin.getPrefix() + "&a已创建分组 &e" + g.name);
    }

    private void delete(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) { Msg.send(sender, plugin.getPrefix() + "&c用法: /group delete <组名>"); return; }
        if (!gm.delete(args[1])) {
            Msg.send(sender, plugin.getPrefix() + "&c删除失败：分组不存在，或试图删除 default。");
            return;
        }
        audit(sender, "删除分组", args[1].toLowerCase(), "");
        Msg.send(sender, plugin.getPrefix() + "&a已删除分组 &e" + args[1].toLowerCase());
    }

    private void prefix(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group prefix <组名> [前缀，留空清除]");
            return;
        }
        String prefix = args.length > 2
                ? String.join(" ", Arrays.copyOfRange(args, 2, args.length))
                : "";
        if (!gm.setPrefix(args[1], prefix)) {
            Msg.send(sender, plugin.getPrefix() + "&c分组不存在。");
            return;
        }
        Msg.send(sender, plugin.getPrefix() + "&a已设置 &e" + args[1].toLowerCase() + " &a的前缀。");
    }

    private void weight(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 3) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group weight <组名> <权重>");
            return;
        }
        int weight;
        try { weight = Integer.parseInt(args[2]); }
        catch (Exception e) { Msg.send(sender, plugin.getPrefix() + "&c权重必须是整数。"); return; }
        if (!gm.setWeight(args[1], weight)) {
            Msg.send(sender, plugin.getPrefix() + "&c分组不存在。");
            return;
        }
        Msg.send(sender, plugin.getPrefix() + "&a已将 &e" + args[1].toLowerCase() + " &a的权重设为 &e" + weight);
    }

    private void parent(CommandSender sender, GroupManager gm, String[] args) {
        if (args.length < 2) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group parent <组名> [父组|none]");
            return;
        }
        GroupManager.Group g = gm.get(args[1]);
        if (g == null) { Msg.send(sender, plugin.getPrefix() + "&c分组不存在。"); return; }
        if (args.length < 3) {
            Msg.send(sender, plugin.getPrefix() + Lang.pick(
                    "&e" + g.name + " &7的父组: " + (g.parent == null ? "&8无" : "&f" + g.parent),
                    "&e" + g.name + " &7parent: " + (g.parent == null ? "&8none" : "&f" + g.parent)));
            List<String> children = gm.getChildren(g.name);
            if (!children.isEmpty()) {
                Msg.send(sender, "  &7子组: &f" + String.join("&7, &f", children));
            }
            return;
        }
        if (!requireAdmin(sender)) return;
        if (!gm.setParent(args[1], args[2])) {
            Msg.send(sender, plugin.getPrefix() + Lang.pick(
                    "&c设置失败：父组不存在，或会形成循环继承。",
                    "&cFailed: parent does not exist or would create a cycle."));
            return;
        }
        String parentName = gm.getParent(args[1]);
        Msg.send(sender, plugin.getPrefix() + Lang.pick(
                parentName == null
                        ? "&a已清除 &e" + g.name + " &a的父组。"
                        : "&a已设置 &e" + g.name + " &a的父组为 &e" + parentName,
                parentName == null
                        ? "&aCleared the parent of &e" + g.name
                        : "&aSet parent of &e" + g.name + " &ato &e" + parentName));
    }

    private void perm(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 4) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group perm <组名> <add|remove> <权限节点>");
            return;
        }
        String group = args[1];
        String action = args[2].toLowerCase();
        String perm = args[3];
        boolean add = action.equals("add");
        // 仅新增时校验格式；删除允许清理旧数据里的非法 / 未注册节点
        if (add) {
            String invalid = GroupManager.validatePermission(perm);
            if (invalid != null) {
                Msg.send(sender, plugin.getPrefix() + "&c" + invalid);
                return;
            }
        }
        boolean ok;
        switch (action) {
            case "add" -> ok = gm.addPermission(group, perm);
            case "remove", "del" -> ok = gm.removePermission(group, perm);
            default -> {
                Msg.send(sender, plugin.getPrefix() + "&c动作只能是 add 或 remove。");
                return;
            }
        }
        if (!ok) {
            Msg.send(sender, plugin.getPrefix() + "&c操作失败：分组不存在，或节点无变化。");
            return;
        }
        audit(sender, add ? "添加权限" : "移除权限", group.toLowerCase(), perm);
        Msg.send(sender, Lang.pick(
                plugin.getPrefix() + (add ? "&a已为 " : "&c已从 ") + "&e" + group.toLowerCase()
                        + " &7" + (add ? "添加" : "移除") + " &f" + perm,
                plugin.getPrefix() + (add ? "&aAdded permission &f" + perm + " &ato group &e"
                        : "&cRemoved permission &f" + perm + " &cfrom group &e") + group.toLowerCase()));
        // 已注册节点之外仅提示，不阻止保存
        if (add && !gm.isRegisteredPermission(perm)) {
            Msg.send(sender, Lang.pick(
                    "&e提示: 该节点未在服务端注册，通常不会生效（已保存）。",
                    "&eWarning: this node is not registered on the server and likely has no effect (saved anyway)."));
        }
    }

    /** /group limit <组名> [<键> <值|none>] —— 查看或设置分组限制。 */
    private void limit(CommandSender sender, GroupManager gm, String[] args) {
        if (args.length < 2) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group limit <组名> [<键> <值|none>]");
            return;
        }
        GroupManager.Group g = gm.get(args[1]);
        if (g == null) { Msg.send(sender, plugin.getPrefix() + "&c分组不存在。"); return; }
        if (args.length >= 4) {
            if (!requireAdmin(sender)) return;
            String key = args[2].toLowerCase(Locale.ROOT);
            GroupManager.LimitDef def = gm.limitDef(key);
            if (def == null) {
                Msg.send(sender, plugin.getPrefix() + "&c未知限制键，可用: &f" + String.join(", ", limitKeys(gm)));
                return;
            }
            Integer value = null;
            if (!args[3].equalsIgnoreCase("none") && !args[3].equals("-")) {
                try {
                    value = Integer.parseInt(args[3]);
                } catch (NumberFormatException e) {
                    Msg.send(sender, plugin.getPrefix() + "&c值必须是整数，或 none 表示清除。");
                    return;
                }
            }
            if (value != null && (value < def.min() || value > def.max())) {
                Msg.send(sender, plugin.getPrefix() + "&c范围: " + def.min() + "-" + def.max());
                return;
            }
            gm.setLimit(g.name, key, value);
            audit(sender, "设置分组限制", g.name, key + "=" + (value == null ? "none" : value));
            Msg.send(sender, Lang.pick(
                    plugin.getPrefix() + "&a已设置 &e" + g.name + " &7" + key + " = &f"
                            + (value == null ? "继承" : String.valueOf(value)),
                    plugin.getPrefix() + "&aSet &e" + g.name + " &7" + key + " = &f"
                            + (value == null ? "inherit" : String.valueOf(value))));
            return;
        }
        Msg.send(sender, plugin.getPrefix() + Lang.pick(
                "&e" + g.name + " &7限制:", "&e" + g.name + " &7limits:"));
        for (GroupManager.LimitDef d : gm.getLimitDefs()) {
            Integer eff = gm.getGroupLimit(g.name, d.key());
            boolean own = gm.getOwnLimits(g.name).get(d.key()) != null;
            String shown = eff == null
                    ? Lang.pick("默认 ", "default ") + gm.defaultLimit(d.key())
                    : String.valueOf(eff);
            String src = own ? Lang.pick("&7(本组)", "&7(own)")
                    : (eff != null ? Lang.pick("&7(继承)", "&7(inherited)") : "");
            Msg.send(sender, "  &7" + Lang.pick(d.zhName(), d.enName()) + " &f" + shown + " " + src);
        }
    }

    private List<String> limitKeys(GroupManager gm) {
        List<String> keys = new ArrayList<>();
        for (GroupManager.LimitDef d : gm.getLimitDefs()) keys.add(d.key());
        return keys;
    }

    /** 列出分组的直接权限节点与继承来源节点。 */
    private void perms(CommandSender sender, GroupManager gm, String[] args) {
        if (args.length < 2) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group perms <组名>");
            return;
        }
        GroupManager.Group g = gm.get(args[1]);
        if (g == null) { Msg.send(sender, plugin.getPrefix() + "&c分组不存在。"); return; }
        List<String> chain = gm.getInheritanceChain(g.name);
        int total = g.permissions.size();
        for (String name : chain) {
            GroupManager.Group pg = gm.get(name);
            if (pg != null) total += pg.permissions.size();
        }
        Msg.send(sender, plugin.getPrefix() + Lang.pick(
                "&e" + g.name + " &7权限节点 (共 &e" + total + "&7):",
                "&e" + g.name + " &7permission nodes (total &e" + total + "&7):"));
        sendNodeList(sender, Lang.pick("直接", "Direct"), g);
        for (String name : chain) {
            GroupManager.Group pg = gm.get(name);
            if (pg != null) sendNodeList(sender, Lang.pick("继承自 ", "Inherited from ") + name, pg);
        }
        if (total == 0) {
            Msg.send(sender, Lang.pick("  &8该分组及其父组没有任何权限节点。",
                    "  &8This group and its parents have no permission nodes."));
        }
    }

    private void sendNodeList(CommandSender sender, String label, GroupManager.Group g) {
        if (g.permissions.isEmpty()) {
            Msg.send(sender, "  &7" + label + ": " + Lang.pick("&8无", "&8none"));
            return;
        }
        Msg.send(sender, "  &7" + label + " (&e" + g.permissions.size() + "&7):");
        for (String perm : g.permissions) {
            Msg.send(sender, "    &f- " + perm);
        }
    }

    private void addPlayer(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 3) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group add <玩家> <组名>");
            return;
        }
        OfflinePlayer op = PlayerResolver.byName(args[1]);
        if (op == null) { Msg.send(sender, plugin.getPrefix() + "&c找不到该玩家。"); return; }
        if (!gm.addPlayer(op.getUniqueId(), args[2])) {
            Msg.send(sender, plugin.getPrefix() + "&c添加失败：分组不存在，或玩家已在该组。");
            return;
        }
        audit(sender, "添加成员", args[2].toLowerCase(), args[1]);
        Msg.send(sender, Lang.pick(
                plugin.getPrefix() + "&a已将 &e" + args[1] + " &a加入分组 &e" + args[2].toLowerCase(),
                plugin.getPrefix() + "&aAdded &e" + args[1] + " &ato group &e" + args[2].toLowerCase()));
    }

    private void removePlayer(CommandSender sender, GroupManager gm, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 3) {
            Msg.send(sender, plugin.getPrefix() + "&c用法: /group remove <玩家> <组名>");
            return;
        }
        OfflinePlayer op = PlayerResolver.byName(args[1]);
        if (op == null) { Msg.send(sender, plugin.getPrefix() + "&c找不到该玩家。"); return; }
        if (!gm.removePlayer(op.getUniqueId(), args[2])) {
            Msg.send(sender, plugin.getPrefix() + "&c移除失败：分组不存在，或玩家不在该组。");
            return;
        }
        audit(sender, "移除成员", args[2].toLowerCase(), args[1]);
        Msg.send(sender, Lang.pick(
                plugin.getPrefix() + "&a已将 &e" + args[1] + " &a从分组 &e" + args[2].toLowerCase() + " &a移除",
                plugin.getPrefix() + "&aRemoved &e" + args[1] + " &afrom group &e" + args[2].toLowerCase()));
    }

    private void check(CommandSender sender, GroupManager gm, String[] args) {
        if (args.length < 2) {
            if (!(sender instanceof Player p)) {
                Msg.send(sender, plugin.getPrefix() + "&c用法: /group check <玩家>");
                return;
            }
            printPlayer(sender, gm, p.getUniqueId(), p.getName());
            return;
        }
        OfflinePlayer op = PlayerResolver.byName(args[1]);
        if (op == null) { Msg.send(sender, plugin.getPrefix() + "&c找不到该玩家。"); return; }
        printPlayer(sender, gm, op.getUniqueId(), args[1]);
    }

    private void printPlayer(CommandSender sender, GroupManager gm, UUID uuid, String name) {
        List<String> list = gm.getGroups(uuid);
        Msg.send(sender, plugin.getPrefix() + "&e" + name + " &7的分组: &f" + String.join("&7, &f", list));
        String primary = gm.getPrimaryGroup(uuid);
        Msg.send(sender, "  &7主分组: &f" + primary
                + " &7| 前缀: " + (gm.getPrefix(uuid).isEmpty() ? "&8无" : "&f" + gm.getPrefix(uuid)));
        List<String> chain = gm.getInheritanceChain(primary);
        if (!chain.isEmpty()) {
            Msg.send(sender, "  &7继承链: &f" + String.join(" &7→ &f", chain));
        }
        int count = gm.effectivePermissions(uuid).size();
        Msg.send(sender, "  &7生效权限节点: &e" + count);
        StringBuilder limits = new StringBuilder();
        for (GroupManager.LimitDef d : gm.getLimitDefs()) {
            Integer v = gm.getLimit(uuid, d.key());
            if (limits.length() > 0) limits.append(" &7| &f");
            limits.append(Lang.pick(d.zhName(), d.enName())).append(" &e")
                    .append(v == null ? Lang.pick("默认", "default") : String.valueOf(v));
        }
        if (limits.length() > 0) Msg.send(sender, "  &7限制: &f" + limits);
        if (Bukkit.getPlayer(uuid) == null) {
            Msg.send(sender, "  &8（玩家离线，权限将在下次登录时应用）");
        }
    }

    /** 记录一次管理操作到审计日志。 */
    private void audit(CommandSender sender, String action, String target, String detail) {
        if (plugin.getAuditManager() != null) {
            plugin.getAuditManager().log(sender.getName(), action, target, detail);
        }
    }

    private void help(CommandSender sender) {
        Msg.send(sender, plugin.getPrefix() + "&6内置权限组");
        Msg.send(sender, "  &e/group list &7- 查看所有分组");
        Msg.send(sender, "  &e/group info <组名> &7- 查看分组详情与权限");
        Msg.send(sender, "  &e/group members <组名> &7- 查看分组成员");
        Msg.send(sender, "  &e/group perms <组名> &7- 查看直接与继承的权限节点");
        Msg.send(sender, "  &e/group limit <组名> [<键> <值|none>] &7- 查看/设置分组限制");
        Msg.send(sender, "  &e/group check [玩家] &7- 查看玩家分组与生效权限数");
        if (sender.hasPermission("plu.group.admin")) {
            Msg.send(sender, "  &e/group create <组名> [前缀] [权重] [父组] &7- 创建");
            Msg.send(sender, "  &e/group delete <组名> &7- 删除");
            Msg.send(sender, "  &e/group prefix <组名> [前缀] &7- 设置前缀");
            Msg.send(sender, "  &e/group weight <组名> <权重> &7- 设置权重（决定主分组）");
            Msg.send(sender, "  &e/group parent <组名> [父组|none] &7- 设置/查看父组继承");
            Msg.send(sender, "  &e/group perm <组名> <add|remove> <权限节点> &7- 增删权限");
            Msg.send(sender, "  &e/group add <玩家> <组名> &7- 玩家入组");
            Msg.send(sender, "  &e/group remove <玩家> <组名> &7- 玩家离组");
        }
    }

    // ---------------- Tab 补全 ----------------

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        GroupManager gm = plugin.getGroupManager();
        if (args.length == 1) {
            return filter(List.of("list", "info", "members", "check", "perms", "limit",
                    "create", "delete", "prefix", "weight", "parent", "perm", "add", "remove"), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "info", "members", "delete", "prefix", "weight", "parent", "perm", "perms", "limit" ->
                        filter(groupNames(gm), args[1]);
                case "add", "remove", "check" -> filter(onlineNames(), args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if (sub.equals("perm")) return filter(List.of("add", "remove"), args[2]);
            if (sub.equals("limit")) return filter(limitKeys(gm), args[2]);
            if (sub.equals("parent")) {
                List<String> names = groupNames(gm);
                names.remove(args[1].toLowerCase(Locale.ROOT));
                names.add("none");
                return filter(names, args[2]);
            }
            if (sub.equals("add") || sub.equals("remove")) return filter(groupNames(gm), args[2]);
        }
        if (args.length == 4 && sub.equals("perm")) {
            return filter(permissionNodes(), args[3]);
        }
        if (args.length == 4 && sub.equals("limit")) {
            return filter(List.of("none"), args[3]);
        }
        return List.of();
    }

    private List<String> groupNames(GroupManager gm) {
        List<String> names = new ArrayList<>();
        for (GroupManager.Group g : gm.getAll()) names.add(g.name);
        Collections.sort(names);
        return names;
    }

    private List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        Collections.sort(names);
        return names;
    }

    private List<String> permissionNodes() {
        List<String> names = new ArrayList<>();
        try {
            for (org.bukkit.permissions.Permission p : plugin.getDescription().getPermissions()) {
                names.add(p.getName());
            }
        } catch (Exception ignored) {}
        Collections.sort(names);
        return names;
    }

    private List<String> filter(List<String> options, String prefix) {
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(p)) out.add(option);
        }
        return out;
    }
}
