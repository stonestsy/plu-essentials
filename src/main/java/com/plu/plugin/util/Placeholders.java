package com.plu.plugin.util;

import com.plu.plugin.Main;
import com.plu.plugin.managers.GroupManager;
import com.plu.plugin.managers.Msg;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * 统一占位符（变量）替换，菜单 / 快捷指令 / NPC / 命令告示牌 / TAB 共用。
 * 支持 {player} {nick} {uuid} {world} {x} {y} {z} {health} {max_health} {food}
 * {level} {gamemode} {ping} {balance} {balance_raw} {group} {prefix}
 * {online} {max} {time} {date} {datetime}。
 */
public final class Placeholders {

    private Placeholders() {}

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static String apply(String text, Main plugin, CommandSender sender) {
        if (text == null || text.isEmpty()) return "";
        if (!text.contains("{")) return text;

        Player player = sender instanceof Player p ? p : null;
        String playerName = sender != null ? sender.getName() : "";

        String result = text.replace("{player}", playerName);

        String nick = player != null ? plugin.getNicknameManager().display(player.getUniqueId()) : playerName;
        if (nick == null || nick.isEmpty()) nick = playerName;
        result = result.replace("{nick}", nick);

        if (player != null) {
            result = result.replace("{uuid}", player.getUniqueId().toString());
            result = result.replace("{world}", player.getWorld().getName());
            result = result.replace("{x}", String.valueOf(player.getLocation().getBlockX()));
            result = result.replace("{y}", String.valueOf(player.getLocation().getBlockY()));
            result = result.replace("{z}", String.valueOf(player.getLocation().getBlockZ()));
            result = result.replace("{health}", formatNumber(player.getHealth()));
            AttributeInstance maxAttr = player.getAttribute(Attribute.MAX_HEALTH);
            double maxHealth = maxAttr != null ? maxAttr.getValue() : 20.0;
            result = result.replace("{max_health}", formatNumber(maxHealth));
            result = result.replace("{food}", String.valueOf(player.getFoodLevel()));
            result = result.replace("{level}", String.valueOf(player.getLevel()));
            result = result.replace("{gamemode}", player.getGameMode().name().toLowerCase(Locale.ROOT));
            result = result.replace("{ping}", String.valueOf(player.getPing()));

            boolean economy = plugin.getEconomyManager().available();
            double balance = plugin.getEconomyManager().balance(player.getUniqueId());
            result = result.replace("{balance}", economy ? plugin.getEconomyManager().format(balance) : "N/A");
            result = result.replace("{balance_raw}", economy ? plugin.getEconomyManager().formatNumber(balance) : "0");

            GroupManager groups = plugin.getGroupManager();
            String group = groups.getPrimaryGroup(player.getUniqueId());
            result = result.replace("{group}", group == null ? "" : group);
            String prefix = groups.getPrefix(player.getUniqueId());
            result = result.replace("{prefix}", prefix == null ? "" : Msg.color(prefix));
        } else {
            result = result.replace("{uuid}", "")
                    .replace("{world}", "")
                    .replace("{x}", "").replace("{y}", "").replace("{z}", "")
                    .replace("{health}", "").replace("{max_health}", "")
                    .replace("{food}", "").replace("{level}", "")
                    .replace("{gamemode}", "").replace("{ping}", "")
                    .replace("{balance}", "N/A").replace("{balance_raw}", "0")
                    .replace("{group}", "").replace("{prefix}", "");
        }

        result = result.replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()));
        result = result.replace("{max}", String.valueOf(Bukkit.getMaxPlayers()));

        LocalDateTime now = LocalDateTime.now();
        result = result.replace("{time}", TIME.format(now));
        result = result.replace("{date}", DATE.format(now));
        result = result.replace("{datetime}", DATETIME.format(now));
        return result;
    }

    private static String formatNumber(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
