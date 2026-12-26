package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanKural;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.BlokKategori;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Hazır blok gruplarını listeye ekleme / listeden çıkarma. */
final class KategoriMenu extends Menu {

    private final Alan alan;
    private final AlanYetki yetki;

    KategoriMenu(AlanKontrol plugin, Player oyuncu, Alan alan, AlanYetki yetki) {
        super(plugin, oyuncu, 3, "&8" + yetki.getBaslik() + ": hazır gruplar");
        this.alan = alan;
        this.yetki = yetki;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    @Override
    protected void ciz() {
        for (BlokKategori k : BlokKategori.values()) {
            boolean ekli = alan.getKural(yetki).getBloklar().containsAll(k.getBloklar());
            koy(k.ordinal(), esya(k.getIkon(), (ekli ? "&a✔ " : "&7○ ") + k.getBaslik(),
                    "&7" + k.getBloklar().size() + " blok",
                    ekli ? "&cÇıkarmak için tıkla" : "&eEklemek için tıkla"), t -> {
                AlanKural kural = alan.getKural(yetki);
                plugin.getAlanManager().kuralAyarla(alan, yetki,
                        ekli ? kural.blokSil(k.getBloklar()) : kural.blokEkle(k.getBloklar()));
                yenile();
            });
        }
        koy(18, esya(Material.ARROW, "&eGeri"), t -> new BlokMenu(plugin, oyuncu, alan, yetki).ac());
    }
}
