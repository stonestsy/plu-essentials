package com.plu.plugin.commands.user;

import com.plu.plugin.Main;
import com.plu.plugin.managers.MenuManager;
import com.plu.plugin.managers.Msg;
import com.plu.plugin.util.Lang;
import com.plu.plugin.util.Values;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** /menu —— 打开自定义菜单。 */
public class MenuCommand implements CommandExecutor {

    private final Main plugin;

    public MenuCommand(Main plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!plugin.getMenuManager().isEnabled()) {
            Msg.send(sender, plugin.getPrefix() + "&c自定义菜单已关闭。");
            return true;
        }

        if (args.length > 0 && (args[0].equalsIgnoreCase("help") || args[0].equals("?"))) {
            help(sender);
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("list")) {
            java.util.List<String> names = new java.util.ArrayList<>();
            for (MenuManager.Menu m : plugin.getMenuManager().all().values()) {
                if (sender instanceof Player p && m.permission != null && !m.permission.isBlank()
                        && !p.hasPermission(m.permission)) continue;
                String labelText = m.bindCommand != null && !m.bindCommand.isBlank()
                        ? m.id + " (/" + m.bindCommand + ")" : m.id;
                names.add(labelText);
            }
            Msg.send(sender, plugin.getPrefix() + "&7菜单: &f" + (names.isEmpty() ? "（无）" : String.join(", ", names)));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("open")) {
            if (!sender.hasPermission("plu.menu.admin")) {
                Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
                return true;
            }
            if (args.length < 2) {
                Msg.send(sender, plugin.getPrefix() + "&7用法: /menu open <菜单id> [玩家]");
                return true;
            }
            Player target;
            if (args.length >= 3) {
                target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    Msg.send(sender, plugin.getPrefix() + "&c玩家不在线: " + args[2]);
                    return true;
                }
            } else if (sender instanceof Player p) {
                target = p;
            } else {
                Msg.send(sender, plugin.getPrefix() + "&7控制台用法: /menu open <菜单id> <玩家>");
                return true;
            }
            if (!plugin.getMenuManager().open(target, args[1])) {
                Msg.send(sender, plugin.getPrefix() + "&c菜单不存在或无权打开: " + args[1]);
            } else if (target != sender) {
                Msg.send(sender, Lang.pick(
                        plugin.getPrefix() + "&a已为 &e" + target.getName() + " &a打开菜单 &e" + args[1],
                        plugin.getPrefix() + "&aOpened menu &e" + args[1] + " &afor &e" + target.getName()));
            }
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("plu.menu.admin")) {
                Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
                return true;
            }
            plugin.getMenuManager().load();
            Msg.send(sender, plugin.getPrefix() + "&a菜单已重载。");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("create")) {
            if (!sender.hasPermission("plu.menu.admin")) {
                Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
                return true;
            }
            if (args.length < 2) {
                Msg.send(sender, plugin.getPrefix() + "&7用法: /menu create <id> [size]");
                return true;
            }
            int size = args.length >= 3 ? Values.asInt(args[2], 27) : 27;
            if (plugin.getMenuManager().create(args[1], MenuManager.normalizeSize(size)) == null) {
                Msg.send(sender, plugin.getPrefix() + "&c菜单已存在或 id 非法。");
                return true;
            }
            Msg.send(sender, plugin.getPrefix() + "&a菜单 &e" + args[1] + " &a已创建，请在 menus.yml 中编辑内容。");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("delete")) {
            if (!sender.hasPermission("plu.menu.admin")) {
                Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
                return true;
            }
            if (args.length < 2 || !plugin.getMenuManager().delete(args[1])) {
                Msg.send(sender, plugin.getPrefix() + "&c菜单不存在。");
                return true;
            }
            Msg.send(sender, plugin.getPrefix() + "&a菜单已删除。");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("item")) {
            if (!sender.hasPermission("plu.menu.admin")) {
                Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
                return true;
            }
            if (args.length < 2) {
                Msg.send(sender, plugin.getPrefix() + "&7用法: /menu item <菜单id> [玩家]");
                return true;
            }
            MenuManager.Menu menu = plugin.getMenuManager().get(args[1]);
            if (menu == null) {
                Msg.send(sender, plugin.getPrefix() + "&c菜单不存在: " + args[1]);
                return true;
            }
            if (menu.bindItem == null || !menu.bindItem.isActive()) {
                Msg.send(sender, plugin.getPrefix() + "&c该菜单未配置绑定物品（需设置 bind.item 的材质或 NBT）。");
                return true;
            }
            Player target;
            if (args.length >= 3) {
                target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    Msg.send(sender, plugin.getPrefix() + "&c玩家不在线: " + args[2]);
                    return true;
                }
            } else if (sender instanceof Player player) {
                target = player;
            } else {
                Msg.send(sender, plugin.getPrefix() + "&7控制台用法: /menu item <菜单id> <玩家>");
                return true;
            }
            ItemStack item = plugin.getMenuManager().buildBindItem(menu, target);
            for (ItemStack leftover : target.getInventory().addItem(item).values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), leftover);
            }
            Msg.send(sender, plugin.getPrefix() + "&a已给予 &e" + target.getName() + " &a菜单绑定物品: &e" + menu.id);
            return true;
        }

        if (!(sender instanceof Player player)) {
            Msg.send(sender, plugin.getPrefix() + "&c该命令只能由玩家使用。");
            return true;
        }

        String id = args.length > 0 ? args[0] : "main";
        if (!plugin.getMenuManager().open(player, id)) {
            Msg.send(sender, plugin.getPrefix() + "&c菜单不存在或无权打开: " + id);
        }
        return true;
    }

    private void help(CommandSender sender) {
        Msg.send(sender, plugin.getPrefix() + "&6菜单命令:");
        Msg.send(sender, " &e/menu [id] &7- 打开菜单（默认 main）");
        Msg.send(sender, " &e/menu list &7- 列出可用菜单");
        Msg.send(sender, " &e/menu reload &7- 重载 menus.yml");
        Msg.send(sender, " &e/menu create <id> [size] &7- 创建菜单");
        Msg.send(sender, " &e/menu delete <id> &7- 删除菜单");
        Msg.send(sender, " &e/menu open <id> [玩家] &7- 为玩家打开菜单");
        Msg.send(sender, " &e/menu item <id> [玩家] &7- 发放菜单绑定物品");
    }
}
