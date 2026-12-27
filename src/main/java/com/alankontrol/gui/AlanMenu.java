package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanEfekt;
import com.alankontrol.models.AlanKural;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.YetkiDurumu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Tek bir alanın ana düzenleme ekranı. */
public final class AlanMenu extends Menu {

    /** AlanYetki sırasıyla: ilk 8'i oyuncu yetkileri, son 4'ü çevre kuralları. */
    private static final int[] YETKI_SLOTLARI = {10, 12, 14, 16, 19, 21, 23, 25, 28, 30, 32, 34};

    private final Alan alan;

    public AlanMenu(AlanKontrol plugin, Player oyuncu, Alan alan) {
        super(plugin, oyuncu, 6, "&8Alan: " + alan.getIsim());
        this.alan = alan;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    @Override
    protected void ciz() {
        AlanManager manager = plugin.getAlanManager();

        koy(4, esya(Material.FILLED_MAP, "&b" + alan.getIsim(),
                "&7Dünya: &f" + alan.getWorld(),
                "&7Köşeler: &f" + alan.getPos1() + " &8→ &f" + alan.getPos2(),
                "&7İçerideki oyuncu: &f" + manager.getOyuncuSayisi(alan.getIsim())));

        for (AlanYetki yetki : AlanYetki.values()) {
            koy(YETKI_SLOTLARI[yetki.ordinal()], yetkiEsyasi(yetki), tur -> yetkiTiklandi(yetki, tur));
        }

        koy(45, esya(Material.ARROW, "&eAlan listesi"), t -> new AlanListeMenu(plugin, oyuncu).ac());
        koy(47, esya(Material.PLAYER_HEAD, "&bÜye oyuncular &7(" + alan.getUyeler().size() + ")",
                "&7Üyeler bu alandaki yasaklardan etkilenmez.",
                "", "&eDüzenlemek için tıkla"), t -> new UyeMenu(plugin, oyuncu, alan).ac());
        koy(48, esya(Material.NAME_TAG, "&bÜye roller &7(" + alan.getUyeRolleri().size() + ")",
                "&7Bu LuckPerms rollerindeki herkes",
                "&7alanın üyesi sayılır.",
                "", "&eDüzenlemek için tıkla"), t -> new RolMenu(plugin, oyuncu, alan, null).ac());
        koy(49, efektEsyasi(), t -> new EfektMenu(plugin, oyuncu, alan).ac());
        koy(50, esya(Material.COMPARATOR, "&bÖncelik: &f" + alan.getOncelik(),
                "&7İç içe alanlarda yüksek öncelikli olan karar verir.",
                "", "&eSol tık: &7+1", "&eSağ tık: &7-1"), tur -> {
            manager.oncelikAyarla(alan, alan.getOncelik() + (tur.isRightClick() ? -1 : 1));
            yenile();
        });
        koy(53, esya(Material.LAVA_BUCKET, "&cAlanı sil"), t -> new SilOnayMenu(plugin, oyuncu, alan).ac());
    }

    private ItemStack efektEsyasi() {
        List<String> satirlar = new ArrayList<>();
        satirlar.add("&7Alana girene verilir, çıkınca gider.");
        satirlar.add("");
        if (alan.getEfektler().isEmpty()) satirlar.add("&7Seçili efekt yok");
        alan.getEfektler().forEach((ad, seviye) ->
                satirlar.add("&8• &f" + AlanEfekt.baslik(ad) + " &b" + seviye));
        satirlar.add("");
        satirlar.add("&eDüzenlemek için tıkla");
        return esya(new ItemStack(Material.BREWING_STAND),
                "&bAlan efektleri &7(" + alan.getEfektler().size() + ")", satirlar);
    }

    private ItemStack yetkiEsyasi(AlanYetki yetki) {
        AlanKural kural = alan.getKural(yetki);
        boolean istisnaVar = !kural.getBloklar().isEmpty() || !kural.getRoller().isEmpty();
        List<String> satirlar = new ArrayList<>();
        satirlar.add("&7" + yetki.getAciklama());
        satirlar.add("");

        String isim;
        switch (kural.getDurum()) {
            case IZINVER:
                isim = "&a✔ " + yetki.getBaslik();
                satirlar.add("&aHerkese serbest");
                break;
            case IZINVERME:
                isim = (istisnaVar ? "&e◆ " : "&c✖ ") + yetki.getBaslik();
                satirlar.add(istisnaVar ? "&eYasak, aşağıdakiler hariç" : "&cYasak");
                break;
            default:
                isim = "&7○ " + yetki.getBaslik();
                satirlar.add("&7Ayarlanmamış (global varsayılan)");
        }

        boolean serbest = kural.getDurum() == YetkiDurumu.IZINVER;
        if (!kural.getBloklar().isEmpty()) {
            satirlar.add("&7Serbest blok: &f" + kural.getBloklar().size() + (serbest ? " &8(şu an etkisiz)" : ""));
        }
        if (!kural.getRoller().isEmpty()) {
            satirlar.add("&7İzinli rol: &f" + String.join(", ", kural.getRoller())
                    + (serbest ? " &8(şu an etkisiz)" : ""));
        }
        satirlar.add("");
        satirlar.add("&eSol tık: &7durumu değiştir");
        if (!yetki.cevresel()) satirlar.add("&eSağ tık: &7izinli roller");
        if (yetki.blokDestekli()) satirlar.add("&eShift + tık: &7serbest bloklar");
        return esya(new ItemStack(yetki.getIkon()), isim, satirlar);
    }

    private void yetkiTiklandi(AlanYetki yetki, ClickType tur) {
        if (tur.isShiftClick() && yetki.blokDestekli()) {
            new BlokMenu(plugin, oyuncu, alan, yetki).ac();
        } else if (tur == ClickType.RIGHT && !yetki.cevresel()) {
            new RolMenu(plugin, oyuncu, alan, yetki).ac();
        } else if (tur == ClickType.LEFT) {
            AlanKural kural = alan.getKural(yetki);
            plugin.getAlanManager().kuralAyarla(alan, yetki, kural.durumIle(sonrakiDurum(kural)));
            yenile();
        }
    }

    /** Boş → yasak → serbest → boş. Liste doluysa "boş" atlanır, çünkü listeyi silerdi. */
    private static YetkiDurumu sonrakiDurum(AlanKural kural) {
        switch (kural.getDurum()) {
            case BOS:       return YetkiDurumu.IZINVERME;
            case IZINVERME: return YetkiDurumu.IZINVER;
            default:
                return kural.getBloklar().isEmpty() && kural.getRoller().isEmpty()
                        ? YetkiDurumu.BOS : YetkiDurumu.IZINVERME;
        }
    }
}
