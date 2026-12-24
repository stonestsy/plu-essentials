package com.plu.plugin.managers;

import com.plu.plugin.util.Lang;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.UUID;

/** Simple utility for colored messages shared across the plugin. */
public final class Msg {

    private Msg() {}

    public static String color(String s) {
        if (s == null) return "";
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    public static void send(CommandSender sender, String message) {
        sender.sendMessage(color(Lang.translate(message)));
    }

    public static void sendPrefixed(CommandSender sender, String prefix, String message) {
        sender.sendMessage(color(Lang.translate(prefix + message)));
    }

    public static void broadcast(String message) {
        Bukkit.broadcastMessage(color(Lang.translate(message)));
    }

    public static String name(UUID uuid) {
        return Bukkit.getOfflinePlayer(uuid).getName();
    }
}
