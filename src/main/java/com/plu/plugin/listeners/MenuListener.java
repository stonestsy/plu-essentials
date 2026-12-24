package com.plu.plugin.listeners;

import com.plu.plugin.Main;
import com.plu.plugin.gui.MenuGui;
import com.plu.plugin.managers.MenuManager;
import com.plu.plugin.managers.Msg;
import com.plu.plugin.util.Placeholders;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 自定义菜单点击处理与绑定物品右键打开。 */
public class MenuListener implements Listener {

    private final Main plugin;

    public MenuListener(Main plugin) { this.plugin = plugin; }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuGui gui)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!plugin.getMenuManager().isEnabled()) return;
        // 仅响应左键 / 右键（忽略数字键、丢弃、双击、交换副手等）
        if (!event.getClick().isLeftClick() && !event.getClick().isRightClick()) return;
        if (event.getClickedInventory() == null
                || event.getClickedInventory() != event.getView().getTopInventory()) return;

        MenuManager.Menu menu = plugin.getMenuManager().get(gui.getMenuId());
        if (menu == null) return;
        MenuManager.MenuItem target = null;
        for (MenuManager.MenuItem item : menu.items) {
            if (item.slot == event.getSlot()) { target = item; break; }
        }
        if (target == null) return;
        if (target.permission != null && !target.permission.isEmpty() && !player.hasPermission(target.permission)) {
            Msg.send(player, plugin.getPrefix() + "&c你没有使用该菜单项的权限。");
            return;
        }

        boolean left = event.getClick().isLeftClick();
        boolean right = event.getClick().isRightClick();
        MenuManager.playSound(player, target.sound, target.soundVolume, target.soundPitch);

        if (target.give) {
            ItemStack give = plugin.getMenuManager().buildItem(target, player);
            for (ItemStack leftover : player.getInventory().addItem(give).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }

        List<String> commands = left && target.leftCommands != null && !target.leftCommands.isEmpty()
                ? target.leftCommands
                : right && target.rightCommands != null && !target.rightCommands.isEmpty()
                ? target.rightCommands
                : target.commands;
        for (String raw : commands) {
            if (raw == null || raw.isBlank()) continue;
            String command = Placeholders.apply(raw, plugin, player);
            if (command.startsWith("console:")) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.substring(8).trim());
            } else {
                player.performCommand(command.startsWith("/") ? command.substring(1) : command);
            }
        }

        if (target.close) player.closeInventory();
        if (!target.open.isEmpty()) {
            plugin.getMenuManager().open(player, target.open);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuGui) {
            event.setCancelled(true);
        }
    }

    /** 右键持有绑定 NBT 标签的物品时打开对应菜单（潜行时不触发，方便正常摆放方块）。 */
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!plugin.getMenuManager().isEnabled()) return;
        Player player = event.getPlayer();
        if (player.isSneaking()) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) return;
        MenuManager.Menu menu = plugin.getMenuManager().matchBoundItem(item);
        if (menu == null) return;
        event.setCancelled(true);
        if (!player.hasPermission("plu.menu")) {
            Msg.send(player, plugin.getPrefix() + "&c你没有使用菜单的权限。");
            return;
        }
        if (!plugin.getMenuManager().open(player, menu.id)) {
            Msg.send(player, plugin.getPrefix() + "&c你没有权限打开该菜单。");
        }
    }
}
