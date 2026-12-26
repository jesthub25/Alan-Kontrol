package com.alankontrol.models;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Bir alanın tek bir yetki için kuralı: genel durum + serbest bloklar + izinli roller.
 *
 * Değişmez (immutable) nesnedir; değişiklikler yeni nesne üretir.
 *
 * Serbest bloklar bir EnumSet'te tutulur: listede 1 blok da olsa 1000 blok da olsa
 * kontrol tek bir bit okumasıdır. Listede olmayan bloklar için ayrı kayıt tutulmaz,
 * genel durum (IZINVERME) hepsini kapsar.
 */
public final class AlanKural {

    public static final AlanKural BOS =
            new AlanKural(YetkiDurumu.BOS, EnumSet.noneOf(Material.class), Collections.emptySet());

    private final YetkiDurumu durum;
    private final EnumSet<Material> bloklar;
    private final Set<String> roller;
    /** "group.<rol>" düğümleri — her kontrolde string birleştirmemek için hazır tutulur. */
    private final String[] rolDugumleri;

    private AlanKural(YetkiDurumu durum, EnumSet<Material> bloklar, Set<String> roller) {
        this.durum = durum;
        this.bloklar = bloklar;
        this.roller = roller;
        this.rolDugumleri = rolDugumleri(roller);
    }

    /** Dışarıdan gelen verilerle kural oluşturur; bloklar ve roller normalize edilir. */
    public static AlanKural olustur(YetkiDurumu durum, Collection<Material> bloklar, Collection<String> roller) {
        EnumSet<Material> b = EnumSet.noneOf(Material.class);
        for (Material m : bloklar) b.add(BlokEsleme.kanonik(m));
        return new AlanKural(durum, b, rolleriNormallestir(roller));
    }

    // ───────── Karar ─────────

    /**
     * @param oyuncu null ise yalnızca genel durum ve blok listesi dikkate alınır (çevre olayları)
     * @param blok   ilgili blok yoksa null
     */
    Karar karar(Alan alan, Player oyuncu, Material blok) {
        if (durum == YetkiDurumu.IZINVER) return Karar.IZIN;
        if (bosMu()) return alan.uyeMi(oyuncu) ? Karar.IZIN : Karar.YOK;

        if (blok != null && bloklar.contains(BlokEsleme.kanonik(blok))) return Karar.IZIN;
        if (oyuncu != null && (alan.uyeMi(oyuncu) || dugumVarMi(oyuncu, rolDugumleri))) return Karar.IZIN;
        return Karar.RET;
    }

    /** Hiçbir şey ayarlanmamış mı? */
    public boolean bosMu() {
        return durum == YetkiDurumu.BOS && bloklar.isEmpty() && rolDugumleri.length == 0;
    }

    /** Bu kural birilerini engelleyebilir mi? */
    public boolean kisitlayiciMi() {
        return durum != YetkiDurumu.IZINVER && !bosMu();
    }

    // ───────── Kopyalayarak değiştirme ─────────

    public AlanKural durumIle(YetkiDurumu yeni) {
        // "Boş" kısıtlamayı tamamen kaldırmak demektir; listeler kalsaydı kural hâlâ engellerdi.
        if (yeni == YetkiDurumu.BOS) return BOS;
        return new AlanKural(yeni, bloklar, roller);
    }

    /** Blok eklenince genel durum IZINVERME olur: yalnızca listedekiler serbest kalır. */
    public AlanKural blokEkle(Collection<Material> eklenecek) {
        if (eklenecek.isEmpty()) return this;
        EnumSet<Material> yeni = EnumSet.copyOf(bloklar);
        for (Material m : eklenecek) yeni.add(BlokEsleme.kanonik(m));
        return new AlanKural(YetkiDurumu.IZINVERME, yeni, roller);
    }

    public AlanKural blokSil(Collection<Material> silinecek) {
        EnumSet<Material> yeni = EnumSet.copyOf(bloklar);
        for (Material m : silinecek) yeni.remove(BlokEsleme.kanonik(m));
        return new AlanKural(durum, yeni, roller);
    }

    /** Rol eklenince genel durum IZINVERME olur: yalnızca listedeki roller serbest kalır. */
    public AlanKural rolEkle(String rol) {
        Set<String> yeni = new TreeSet<>(roller);
        yeni.add(rol);
        return new AlanKural(YetkiDurumu.IZINVERME, bloklar, rolleriNormallestir(yeni));
    }

    public AlanKural rolSil(String rol) {
        Set<String> yeni = new TreeSet<>(roller);
        yeni.remove(rol.toLowerCase(Locale.ROOT));
        return new AlanKural(durum, bloklar, rolleriNormallestir(yeni));
    }

    // ───────── Getters ─────────

    public YetkiDurumu getDurum()     { return durum; }
    public Set<Material> getBloklar() { return Collections.unmodifiableSet(bloklar); }
    public Set<String> getRoller()    { return roller; }

    // ───────── Rol yardımcıları (Alan üyeliği de kullanır) ─────────

    static Set<String> rolleriNormallestir(Collection<String> roller) {
        Set<String> sonuc = new TreeSet<>();
        for (String r : roller) {
            String temiz = r.trim().toLowerCase(Locale.ROOT);
            if (!temiz.isEmpty()) sonuc.add(temiz);
        }
        return Collections.unmodifiableSet(sonuc);
    }

    static String[] rolDugumleri(Collection<String> roller) {
        return roller.stream().map(rol -> "group." + rol).toArray(String[]::new);
    }

    /**
     * LuckPerms, oyuncunun (miras dahil) her grubu için "group.isim" yetkisini kendi
     * önbelleğinden verir; rol değişince anında güncellenir, bizim önbellek tutmamız gerekmez.
     */
    static boolean dugumVarMi(Player oyuncu, String[] dugumler) {
        for (String d : dugumler) {
            if (acikcaVar(oyuncu, d)) return true;
        }
        return false;
    }

    /** isPermissionSet: OP'ların tanımsız her yetkiye "true" dönmesini rol sanmamak için. */
    static boolean acikcaVar(Player oyuncu, String dugum) {
        return oyuncu.isPermissionSet(dugum) && oyuncu.hasPermission(dugum);
    }
}
