package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Tüm alanlar. */
public final class AlanListeMenu extends SayfaliMenu<Alan> {

    public AlanListeMenu(AlanKontrol plugin, Player oyuncu) {
        super(plugin, oyuncu, "&8Alanlar", null);
    }

    @Override
    List<Alan> ogeler() {
        return plugin.getAlanManager().getAlanlar().stream()
                .sorted(Comparator.comparing(Alan::getAnahtar)).collect(Collectors.toList());
    }

    @Override
    ItemStack gorunum(Alan alan) {
        return esya(Material.FILLED_MAP, "&b" + alan.getIsim(),
                "&7Dünya: &f" + alan.getWorld(),
                "&7Köşeler: &f" + alan.getPos1() + " &8→ &f" + alan.getPos2(),
                "&7Öncelik: &f" + alan.getOncelik(),
                "&7İçerideki oyuncu: &f" + plugin.getAlanManager().getOyuncuSayisi(alan.getIsim()),
                "",
                "&eDüzenlemek için tıkla");
    }

    @Override
    void secildi(Alan alan, ClickType tur) {
        new AlanMenu(plugin, oyuncu, alan).ac();
    }

    @Override
    void altSatir() {
        if (plugin.getAlanManager().getAlanSayisi() == 0) {
            koy(22, esya(Material.BARRIER, "&cHenüz alan yok",
                    "&7WorldEdit ile seçim yapıp",
                    "&f/alan olustur <isim> &7yazın."));
        }
    }
}
