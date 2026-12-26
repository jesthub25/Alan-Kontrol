package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanKural;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.BlokEsleme;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Bir yetkinin serbest blok listesi. */
public final class BlokMenu extends SayfaliMenu<Material> {

    private final Alan alan;
    private final AlanYetki yetki;

    public BlokMenu(AlanKontrol plugin, Player oyuncu, Alan alan, AlanYetki yetki) {
        super(plugin, oyuncu, "&8" + yetki.getBaslik() + ": serbest bloklar", new AlanMenu(plugin, oyuncu, alan));
        this.alan = alan;
        this.yetki = yetki;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    @Override
    List<Material> ogeler() {
        return new ArrayList<>(alan.getKural(yetki).getBloklar());
    }

    @Override
    ItemStack gorunum(Material blok) {
        // Ateş gibi eşya hali olmayan bloklar envanterde gösterilemez
        if (!blok.isItem()) return esya(Material.PAPER, "&f" + blok.name(), "&cÇıkarmak için tıkla");
        return esya(new ItemStack(blok), null, Arrays.asList("&cÇıkarmak için tıkla"));
    }

    @Override
    void secildi(Material blok, ClickType tur) {
        ayarla(alan.getKural(yetki).blokSil(Collections.singleton(blok)));
    }

    @Override
    protected void kendiEnvanterineTikladi(ItemStack esya) {
        if (!BlokEsleme.eklenebilir(esya.getType())) {
            plugin.getMesajlar().gonder(oyuncu, "blok-gecersiz", "blok", esya.getType().name());
            return;
        }
        ayarla(alan.getKural(yetki).blokEkle(Collections.singleton(esya.getType())));
    }

    private void ayarla(AlanKural kural) {
        plugin.getAlanManager().kuralAyarla(alan, yetki, kural);
        yenile();
    }

    @Override
    void altSatir() {
        koy(48, esya(Material.BOOKSHELF, "&bHazır gruplar",
                "&7Tüm tahtalar, kütükler, cevherler vb.",
                "&7tek tıkla ekle."), t -> new KategoriMenu(plugin, oyuncu, alan, yetki).ac());

        koy(49, esya(Material.OAK_SIGN, "&eNasıl çalışır?",
                "&7Eklemek için &fkendi envanterindeki",
                "&7bloğa tıkla. Çıkarmak için listeden tıkla.",
                "",
                "&7Listede olmayan &cher blok yasaktır&7,",
                "&7tek tek ayarlamana gerek yok."));

        AlanYetki diger = yetki == AlanYetki.KIR ? AlanYetki.KOY : yetki == AlanYetki.KOY ? AlanYetki.KIR : null;
        if (diger != null) {
            koy(50, esya(Material.WRITABLE_BOOK, "&b" + diger.getBaslik() + " için de ekle",
                    "&7Bu listedeki blokları",
                    "&7" + diger.getBaslik() + " listesine de ekler."), t -> {
                Set<Material> bloklar = alan.getKural(yetki).getBloklar();
                plugin.getAlanManager().kuralAyarla(alan, diger, alan.getKural(diger).blokEkle(bloklar));
                plugin.getMesajlar().gonder(oyuncu, "bloklar-kopyalandi",
                        "sayi", String.valueOf(bloklar.size()), "yetki", diger.getBaslik());
            });
        }
        koy(51, esya(Material.BARRIER, "&cListeyi temizle", "&7Shift + tık"), tur -> {
            if (tur.isShiftClick()) ayarla(alan.getKural(yetki).blokSil(alan.getKural(yetki).getBloklar()));
        });
    }
}
