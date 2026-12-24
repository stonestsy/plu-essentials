package com.plu.plugin.commands.user;

import com.plu.plugin.Main;
import com.plu.plugin.managers.Msg;
import com.plu.plugin.managers.ShortcutManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/** /shortcut —— 列出可用快捷指令；/shortcut reload 重载 shortcuts.yml。 */
public class ShortcutListCommand implements CommandExecutor {

    private final Main plugin;

    public ShortcutListCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("plu.shortcut.admin")) {
                Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
                return true;
            }
            plugin.getShortcutManager().load();
            Msg.send(sender, plugin.getPrefix() + "&a快捷指令已重载。");
            return true;
        }

        ShortcutManager manager = plugin.getShortcutManager();
        if (!manager.isEnabled()) {
            Msg.send(sender, plugin.getPrefix() + "&c快捷指令功能已关闭。");
            return true;
        }
        var list = manager.all();
        if (list.isEmpty()) {
            Msg.send(sender, plugin.getPrefix() + "&7当前没有可用的快捷指令。");
            return true;
        }
        Msg.send(sender, plugin.getPrefix() + "&6快捷指令:");
        boolean any = false;
        for (ShortcutManager.Shortcut s : list) {
            if (!sender.hasPermission(ShortcutManager.effectivePermission(s))) continue;
            any = true;
            StringBuilder line = new StringBuilder(" &e/").append(s.name);
            if (s.aliases != null && !s.aliases.isEmpty()) {
                line.append(" &8(").append(String.join(", /", s.aliases)).append(")");
            }
            if (s.description != null && !s.description.isEmpty()) {
                line.append(" &7- ").append(s.description);
            }
            Msg.send(sender, line.toString());
        }
        if (!any) {
            Msg.send(sender, plugin.getPrefix() + "&7当前没有你可用权限的快捷指令。");
        }
        return true;
    }
}
