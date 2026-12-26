package com.alankontrol.util;

import com.alankontrol.AlanKontrol;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** config.yml'deki mesajların gönderilmesi. */
public final class Mesajlar {

    private static final long ENGEL_ARALIGI_MS = 1500L;

    private final AlanKontrol plugin;
    /** Aynı oyuncuya engel mesajı yağdırmamak için son gönderim zamanı. */
    private final Map<UUID, Long> sonEngel = new HashMap<>();

    public Mesajlar(AlanKontrol plugin) {
        this.plugin = plugin;
    }

    public static String renk(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    /**
     * @param degiskenler sırayla isim, değer: "alan", "lobi" → %alan% yerine lobi
     */
    public void gonder(CommandSender alici, String anahtar, String... degiskenler) {
        String metin = plugin.getConfig().getString("mesajlar." + anahtar, "");
        if (metin == null || metin.isEmpty()) return;
        for (int i = 0; i + 1 < degiskenler.length; i += 2) {
            metin = metin.replace("%" + degiskenler[i] + "%", degiskenler[i + 1]);
        }
        alici.sendMessage(renk(plugin.getConfig().getString("mesajlar.prefix", "") + metin));
    }

    /** Engel mesajı; oyuncu başına 1.5 saniyede en fazla bir kez gönderilir. */
    public void engel(Player oyuncu, String anahtar, String alanIsmi) {
        long simdi = System.currentTimeMillis();
        Long son = sonEngel.get(oyuncu.getUniqueId());
        if (son != null && simdi - son < ENGEL_ARALIGI_MS) return;
        sonEngel.put(oyuncu.getUniqueId(), simdi);
        gonder(oyuncu, anahtar, "alan", alanIsmi);
    }

    public void oyuncuAyrildi(UUID id) {
        sonEngel.remove(id);
    }
}
