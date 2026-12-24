package com.plu.plugin.util;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 动态注册 / 注销 Bukkit 命令（不依赖 plugin.yml）。 */
public final class DynamicCommandRegistry {

    private DynamicCommandRegistry() {}

    /** 反射获取 CraftServer 的 CommandMap；失败返回 null。 */
    public static CommandMap resolveCommandMap() {
        try {
            Object map = Bukkit.getServer().getClass().getMethod("getCommandMap").invoke(Bukkit.getServer());
            return map instanceof CommandMap cm ? cm : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 注销动态命令。Bukkit 的 Command#unregister 不会清理 knownCommands，
     * 这里额外移除指向该 Command 的映射，避免重载后命令残留或冲突。
     */
    public static void unregister(CommandMap commandMap, Command command) {
        if (commandMap == null || command == null) return;
        try { command.unregister(commandMap); } catch (Exception ignored) {}
        try {
            Field field = findField(commandMap.getClass(), "knownCommands");
            if (field == null) return;
            field.setAccessible(true);
            Object value = field.get(commandMap);
            if (!(value instanceof Map<?, ?> known)) return;
            List<Object> keys = new ArrayList<>();
            for (Map.Entry<?, ?> entry : known.entrySet()) {
                if (entry.getValue() == command) keys.add(entry.getKey());
            }
            for (Object key : keys) {
                try { known.remove(key); } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
    }

    private static Field findField(Class<?> type, String name) {
        while (type != null) {
            try {
                return type.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        return null;
    }
}
