package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Üye oyuncular: önce üyeler, ardından eklenebilecek çevrimiçi oyuncular. */
public final class UyeMenu extends SayfaliMenu<UUID> {

    private final Alan alan;

    public UyeMenu(AlanKontrol plugin, Player oyuncu, Alan alan) {
        super(plugin, oyuncu, "&8Üye oyuncular", new AlanMenu(plugin, oyuncu, alan));
        this.alan = alan;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    @Override
    List<UUID> ogeler() {
        Set<UUID> hepsi = new LinkedHashSet<>(alan.getUyeler());
        for (Player p : Bukkit.getOnlinePlayers()) hepsi.add(p.getUniqueId());
        return new ArrayList<>(hepsi);
    }

    @Override
    ItemStack gorunum(UUID id) {
        boolean uye = alan.getUyeler().contains(id);
        OfflinePlayer p = Bukkit.getOfflinePlayer(id);
        String isim = p.getName() == null ? id.toString() : p.getName();

        ItemStack kafa = new ItemStack(Material.PLAYER_HEAD);
        if (kafa.getItemMeta() instanceof SkullMeta) {
            SkullMeta meta = (SkullMeta) kafa.getItemMeta();
            meta.setOwningPlayer(p);
            kafa.setItemMeta(meta);
        }
        return esya(kafa, (uye ? "&a✔ " : "&7○ ") + isim,
                Arrays.asList(uye ? "&aÜye" : "&7Üye değil", uye ? "&cÇıkarmak için tıkla" : "&eEklemek için tıkla"));
    }

    @Override
    void secildi(UUID id, ClickType tur) {
        if (!plugin.getAlanManager().uyeSil(alan, id)) plugin.getAlanManager().uyeEkle(alan, id);
        yenile();
    }

    @Override
    void altSatir() {
        koy(49, esya(Material.OAK_SIGN, "&eÇevrimdışı oyuncu eklemek için",
                "&f/alan uye " + alan.getIsim() + " ekle <oyuncu>"));
    }
}
