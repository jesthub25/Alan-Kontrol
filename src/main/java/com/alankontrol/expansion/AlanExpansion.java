package com.alankontrol.expansion;

import com.alankontrol.AlanKontrol;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI entegrasyonu.
 *
 * Kullanım: %alankontrol_<alanadi>%
 * Örnek:    %alankontrol_lobi%   → "3"  (lobide 3 oyuncu)
 */
public class AlanExpansion extends PlaceholderExpansion {

    private final AlanKontrol plugin;

    public AlanExpansion(AlanKontrol plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() { return "alankontrol"; }

    @Override
    public @NotNull String getAuthor() { return "Jestron"; }

    @Override
    public @NotNull String getVersion() { return plugin.getDescription().getVersion(); }

    /** /papi reload sonrasında kaybolmaz. */
    @Override
    public boolean persist() { return true; }

    /**
     * %alankontrol_<alanadi>% → o alandaki oyuncu sayısı (String)
     * Bilinmeyen alan → "0"
     */
    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        return String.valueOf(plugin.getAlanManager().getOyuncuSayisi(params));
    }
}
