package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Alan silme onayı. */
final class SilOnayMenu extends Menu {

    private final Alan alan;

    SilOnayMenu(AlanKontrol plugin, Player oyuncu, Alan alan) {
        super(plugin, oyuncu, 3, "&8Silinsin mi: " + alan.getIsim());
        this.alan = alan;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    @Override
    protected void ciz() {
        koy(11, esya(Material.LIME_CONCRETE, "&aVazgeç"), t -> new AlanMenu(plugin, oyuncu, alan).ac());
        koy(15, esya(Material.RED_CONCRETE, "&cEvet, sil", "&7Bu işlem geri alınamaz."), t -> {
            plugin.getAlanManager().alanSil(alan);
            plugin.getMesajlar().gonder(oyuncu, "alan-silindi", "alan", alan.getIsim());
            new AlanListeMenu(plugin, oyuncu).ac();
        });
    }
}
