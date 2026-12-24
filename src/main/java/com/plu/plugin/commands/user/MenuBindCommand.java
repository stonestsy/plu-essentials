package com.plu.plugin.commands.user;

import com.plu.plugin.Main;
import com.plu.plugin.managers.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** 由菜单绑定生成的短命令（如 /shop），输入即可打开对应菜单。 */
public class MenuBindCommand extends Command {

    private final Main plugin;
    private final String menuId;

    public MenuBindCommand(Main plugin, String name, String menuId) {
        super(name);
        this.plugin = plugin;
        this.menuId = menuId;
        setDescription("打开菜单 " + menuId);
        setUsage("/" + name);
    }

    public String getMenuId() {
        return menuId;
    }

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!plugin.getMenuManager().isEnabled()) {
            Msg.send(sender, plugin.getPrefix() + "&c自定义菜单已关闭。");
            return true;
        }
        if (!(sender instanceof Player player)) {
            Msg.send(sender, plugin.getPrefix() + "&c该命令只能由玩家使用。");
            return true;
        }
        if (!player.hasPermission("plu.menu")) {
            Msg.send(sender, plugin.getPrefix() + "&c你没有权限。");
            return true;
        }
        if (!plugin.getMenuManager().open(player, menuId)) {
            Msg.send(sender, plugin.getPrefix() + "&c菜单不存在或无权打开: " + menuId);
        }
        return true;
    }
}
