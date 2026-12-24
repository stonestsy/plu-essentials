package com.plu.plugin.commands.user;

import com.plu.plugin.Main;
import com.plu.plugin.managers.Msg;
import com.plu.plugin.managers.ShortcutManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

/** 由快捷指令生成的动态命令（如 /m、/回城 等已清洗为 ASCII 的名称）。 */
public class ShortcutRunCommand extends Command {

    private final Main plugin;
    private final String shortcutName;

    public String getShortcutName() {
        return shortcutName;
    }

    public ShortcutRunCommand(Main plugin, String label, String shortcutName) {
        super(label);
        this.plugin = plugin;
        this.shortcutName = shortcutName;
        ShortcutManager.Shortcut shortcut = plugin.getShortcutManager().get(shortcutName);
        setPermission(ShortcutManager.effectivePermission(shortcut));
        setDescription(shortcut != null && shortcut.description != null && !shortcut.description.isEmpty()
                ? shortcut.description : "快捷指令");
        setUsage("/" + label);
    }

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!plugin.getShortcutManager().isEnabled()) {
            Msg.send(sender, plugin.getPrefix() + "&c快捷指令功能已关闭。");
            return true;
        }
        ShortcutManager.Shortcut shortcut = plugin.getShortcutManager().get(shortcutName);
        if (shortcut == null) {
            Msg.send(sender, plugin.getPrefix() + "&c快捷指令不存在: " + shortcutName);
            return true;
        }
        if (!testPermission(sender)) return true;
        plugin.getShortcutManager().execute(shortcut, sender, commandLabel);
        return true;
    }
}
