package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanEfekt;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Alana girenlere verilecek efektler ve seviyeleri. */
public final class EfektMenu extends SayfaliMenu<String> {

    private final Alan alan;

    public EfektMenu(AlanKontrol plugin, Player oyuncu, Alan alan) {
        super(plugin, oyuncu, "&8Alan efektleri", new AlanMenu(plugin, oyuncu, alan));
        this.alan = alan;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    @Override
    List<String> ogeler() {
        // Bu sürümde olmayan kayıtlı efektler de görünsün ki kaldırılabilsin
        Set<String> hepsi = new LinkedHashSet<>(AlanEfekt.adlar());
        hepsi.addAll(alan.getEfektler().keySet());
        return new ArrayList<>(hepsi);
    }

    @Override
    ItemStack gorunum(String efekt) {
        int seviye = alan.getEfektSeviyesi(efekt);
        ItemStack ikon = new ItemStack(AlanEfekt.ikon(efekt), Math.max(1, Math.min(64, seviye)));
        if (AlanEfekt.tur(efekt) == null) {
            return esya(ikon, "&c" + AlanEfekt.baslik(efekt),
                    Arrays.asList("&7Bu sunucu sürümünde kullanılamıyor.", "", "&eShift + sağ tık: &7kaldır"));
        }
        if (seviye == 0) {
            return esya(ikon, "&7○ " + AlanEfekt.baslik(efekt),
                    Arrays.asList("&8" + efekt, "", "&eEklemek için sol tık"));
        }
        return esya(ikon, "&a✔ " + AlanEfekt.baslik(efekt) + " &f" + seviye, Arrays.asList(
                "&8" + efekt,
                "&7Güç: &fseviye " + seviye,
                "",
                "&eSol tık: &7+1", "&eSağ tık: &7-1",
                "&eShift + sol tık: &7+5", "&eShift + sağ tık: &7kaldır"));
    }

    @Override
    void secildi(String efekt, ClickType tur) {
        int seviye = alan.getEfektSeviyesi(efekt);
        int yeni;
        switch (tur) {
            case LEFT:        yeni = seviye + 1; break;
            case RIGHT:       yeni = seviye - 1; break;
            case SHIFT_LEFT:  yeni = seviye + 5; break;
            case SHIFT_RIGHT: yeni = 0; break;
            default:          return;
        }
        if (yeni > seviye && AlanEfekt.tur(efekt) == null) return;
        plugin.getAlanManager().efektAyarla(alan, efekt, Math.max(0, Math.min(AlanEfekt.EN_YUKSEK_SEVIYE, yeni)));
        yenile();
    }

    @Override
    void altSatir() {
        koy(49, esya(Material.OAK_SIGN, "&eNasıl çalışır?",
                "&7Seçili efektler alana giren &fherkese &7verilir,",
                "&7alandan çıkınca gider.",
                "",
                "&7Oyuncunun kendi iksiri kaybolmaz.",
                "&7İç içe alanlarda önceliği yüksek olanın",
                "&7seviyesi geçerlidir."));
        koy(51, esya(Material.BARRIER, "&cTüm efektleri kaldır", "&7Shift + tık"), tur -> {
            if (!tur.isShiftClick()) return;
            plugin.getAlanManager().efektleriTemizle(alan);
            yenile();
        });
    }
}
