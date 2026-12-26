package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Açık menüleri izler ve tıklamaları yönlendirir. */
public final class MenuYoneticisi implements Listener {

    private final AlanKontrol plugin;
    private final Map<UUID, Menu> aciklar = new HashMap<>();

    public MenuYoneticisi(AlanKontrol plugin) {
        this.plugin = plugin;
    }

    /** Envanter olayının içinden menü açmak güvenli olmadığından bir tick sonra açar. */
    void ac(Menu menu) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player p = menu.getOyuncu();
            if (!p.isOnline() || !menu.gecerli()) return;
            menu.yenile();
            // Önceki menünün kapanma olayı openInventory içinde tetiklenir, kayıt sonra yapılmalı.
            if (p.openInventory(menu.getEnvanter()) != null) aciklar.put(p.getUniqueId(), menu);
        });
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Menu menu = aciklar.get(event.getWhoClicked().getUniqueId());
        if (menu == null) return;
        event.setCancelled(true);

        Player p = menu.getOyuncu();
        if (!p.hasPermission("alankontrol.admin") || !menu.gecerli()) {
            Bukkit.getScheduler().runTask(plugin, p::closeInventory);
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0) return;
        if (slot < menu.getEnvanter().getSize()) {
            menu.tiklandi(slot, event.getClick());
        } else {
            ItemStack esya = event.getCurrentItem();
            if (esya != null && !esya.getType().isAir()) menu.kendiEnvanterineTikladi(esya);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (aciklar.containsKey(event.getWhoClicked().getUniqueId())) event.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        aciklar.remove(event.getPlayer().getUniqueId());
    }

    /** Eklenti kapanırken açık menü kalırsa içindeki eşyalar alınabilir hale gelirdi. */
    public void hepsiniKapat() {
        for (Menu menu : new ArrayList<>(aciklar.values())) menu.getOyuncu().closeInventory();
        aciklar.clear();
    }
}
