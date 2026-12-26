package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 45 öğelik sayfalar + alt satırda gezinme düğmeleri. */
abstract class SayfaliMenu<T> extends Menu {

    private static final int SAYFA_BOYU = 45;

    /** Alt menünün "Geri" düğmesinin açacağı menü; null ise düğme gösterilmez. */
    private final Menu onceki;
    private int sayfa;

    SayfaliMenu(AlanKontrol plugin, Player oyuncu, String baslik, Menu onceki) {
        super(plugin, oyuncu, 6, baslik);
        this.onceki = onceki;
    }

    abstract List<T> ogeler();
    abstract ItemStack gorunum(T oge);
    abstract void secildi(T oge, ClickType tur);

    /** Alt satırdaki ek düğmeler (slot 47–51). */
    void altSatir() {}

    @Override
    protected final void ciz() {
        List<T> hepsi = ogeler();
        int sonSayfa = Math.max(0, (hepsi.size() - 1) / SAYFA_BOYU);
        sayfa = Math.min(sayfa, sonSayfa);

        int bas = sayfa * SAYFA_BOYU;
        for (int i = bas; i < Math.min(hepsi.size(), bas + SAYFA_BOYU); i++) {
            T oge = hepsi.get(i);
            koy(i - bas, gorunum(oge), tur -> {
                secildi(oge, tur);
            });
        }

        if (onceki != null) koy(45, esya(Material.ARROW, "&eGeri"), t -> onceki.ac());
        if (sayfa > 0) koy(46, esya(Material.PAPER, "&eÖnceki sayfa"), t -> sayfayaGit(-1));
        if (sayfa < sonSayfa) koy(53, esya(Material.PAPER, "&eSonraki sayfa",
                "&7Sayfa " + (sayfa + 1) + "/" + (sonSayfa + 1)), t -> sayfayaGit(1));
        altSatir();
    }

    private void sayfayaGit(int fark) {
        sayfa += fark;
        yenile();
    }
}
