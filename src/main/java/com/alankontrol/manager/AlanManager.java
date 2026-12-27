package com.alankontrol.manager;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanKural;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.YetkiDurumu;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * Tüm alan verilerini, yetki kararlarını ve oyuncu sayılarını yönetir.
 *
 * Performans:
 *  - Konum sorgusu {@link AlanIndeks} ile tek hash okuması.
 *  - Hiçbir alanın kısıtlamadığı yetkiler için {@link #aktif} false döner, olay anında biter.
 *  - İzin (LuckPerms) sorgusu yalnızca eylem gerçekten bir kurala takılırsa yapılır.
 *  - Oyuncu sayısı yalnızca placeholder istendiğinde hesaplanır; arka planda görev çalışmaz.
 *  - Dosya kaydı toplu ve asenkrondur.
 */
public final class AlanManager {

    private final AlanKontrol plugin;
    private final AlanDeposu depo;

    private final Map<String, Alan> alanlar = new ConcurrentHashMap<>();
    private volatile AlanIndeks indeks = new AlanIndeks(Collections.emptyList());

    /** Yetki → en az bir alan (veya global varsayılan) bunu kısıtlıyor mu? */
    private final boolean[] aktifYetkiler = new boolean[AlanYetki.values().length];
    /** En az bir alanda efekt seçili mi? */
    private boolean efektVar;
    private final YetkiDurumu[] globalVarsayilan = new YetkiDurumu[AlanYetki.values().length];

    /** Bypass'ını kendisi için kapatmış yöneticiler (kuralları test etmek için). */
    private final Set<UUID> bypassKapali = new HashSet<>();

    private boolean degisti;
    private long surum;
    private BukkitTask kayitGorevi;

    private volatile long sayacOmruMs;
    private volatile Sayac sayac = new Sayac(Collections.emptyMap(), 0L, false);

    private static final class Sayac {
        final Map<String, Integer> sayilar;
        final long zaman;
        final boolean gecerli;

        Sayac(Map<String, Integer> sayilar, long zaman, boolean gecerli) {
            this.sayilar = sayilar;
            this.zaman = zaman;
            this.gecerli = gecerli;
        }
    }

    public AlanManager(AlanKontrol plugin) {
        this.plugin = plugin;
        this.depo = new AlanDeposu(plugin);
        yukle();
    }

    // ═══════════════════════════════════════════════════════
    //  Yükleme / Kaydetme
    // ═══════════════════════════════════════════════════════

    private void ayarlariOku() {
        sayacOmruMs = Math.max(0L, plugin.getConfig().getLong("ayarlar.cache-suresi", 40L)) * 50L;
        for (AlanYetki y : AlanYetki.values()) {
            globalVarsayilan[y.ordinal()] = YetkiDurumu.fromKonfig(
                    plugin.getConfig().getString("ayarlar.varsayilan-yetkiler." + y.getKonfig()));
        }
    }

    private void yukle() {
        ayarlariOku();
        try {
            Map<String, Alan> yeni;
            if (depo.dosyaVarMi()) {
                yeni = depo.yukle();
            } else {
                yeni = depo.eskiConfigdenYukle();
                if (!yeni.isEmpty()) {
                    plugin.getLogger().info(yeni.size() + " alan config.yml'den alanlar.yml'ye taşınıyor.");
                    kaydet();
                }
            }
            alanlar.clear();
            alanlar.putAll(yeni);
        } catch (IOException e) {
            // Bellekteki alanlar korunur; reload sırasında bozuk dosya korumayı düşürmesin.
            plugin.getLogger().log(Level.SEVERE, "Alanlar yüklenemedi!", e);
        }
        indeksiYenile();
    }

    /** Değişikliği işaretler; 1 saniye içindeki tüm değişiklikler tek seferde yazılır. */
    private void kaydet() {
        degisti = true;
        surum++;
        if (kayitGorevi != null) return;
        kayitGorevi = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            kayitGorevi = null;
            String icerik = depo.metneCevir(alanlar.values());
            long yazilan = surum;
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                if (!depo.yaz(icerik, yazilan) || !plugin.isEnabled()) return;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (surum == yazilan) degisti = false;
                });
            });
        }, 20L);
    }

    /** Diske ulaştığı kesinleşmemiş değişiklik varsa hemen yazar. */
    private boolean bekleyeniYaz() {
        if (kayitGorevi != null) {
            kayitGorevi.cancel();
            kayitGorevi = null;
        }
        if (degisti && depo.yaz(depo.metneCevir(alanlar.values()), surum)) degisti = false;
        return !degisti;
    }

    public void reload() {
        if (bekleyeniYaz()) {
            yukle();
        } else {
            // Diskteki eski dosyayı okumak, yazılamayan değişiklikleri silerdi
            plugin.getLogger().severe("Kaydedilmemiş değişiklikler diske yazılamadı, alanlar yeniden okunmadı.");
            ayarlariOku();
            aktifleriYenile();
        }
    }

    public void kapat() {
        bekleyeniYaz();
    }

    /** Alan eklendi/silindi, sınırı veya önceliği değişti. */
    private void indeksiYenile() {
        indeks = new AlanIndeks(alanlar.values());
        sayac = new Sayac(Collections.emptyMap(), 0L, false);
        aktifleriYenile();
        efektleriYenile();
    }

    private void efektleriYenile() {
        efektVar = alanlar.values().stream().anyMatch(a -> !a.getEfektler().isEmpty());
    }

    private void aktifleriYenile() {
        for (AlanYetki y : AlanYetki.values()) {
            boolean aktif = globalVarsayilan[y.ordinal()] == YetkiDurumu.IZINVERME && !alanlar.isEmpty();
            if (!aktif) {
                for (Alan a : alanlar.values()) {
                    if (a.getKural(y).kisitlayiciMi()) {
                        aktif = true;
                        break;
                    }
                }
            }
            aktifYetkiler[y.ordinal()] = aktif;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Alan değişiklikleri (komutlar ve GUI buradan geçer)
    // ═══════════════════════════════════════════════════════

    /** Yeni alana config'deki "yeni-alan-yetkileri" şablonunu uygular ve kaydeder. */
    public void alanOlustur(Alan alan) {
        for (AlanYetki y : AlanYetki.values()) {
            alan.setKural(y, AlanKural.BOS.durumIle(YetkiDurumu.fromKonfig(
                    plugin.getConfig().getString("ayarlar.yeni-alan-yetkileri." + y.getKonfig()))));
        }
        alanlar.put(alan.getAnahtar(), alan);
        indeksiYenile();
        kaydet();
    }

    public void alanSil(Alan alan) {
        alanlar.remove(alan.getAnahtar());
        indeksiYenile();
        kaydet();
    }

    public void sinirAyarla(Alan alan, Alan.Nokta pos1, Alan.Nokta pos2) {
        alan.setPos1(pos1);
        alan.setPos2(pos2);
        indeksiYenile();
        kaydet();
    }

    public void oncelikAyarla(Alan alan, int oncelik) {
        alan.setOncelik(oncelik);
        indeksiYenile();
        kaydet();
    }

    public void kuralAyarla(Alan alan, AlanYetki yetki, AlanKural kural) {
        alan.setKural(yetki, kural);
        aktifleriYenile();
        kaydet();
    }

    /** @param seviye 0 → efekti kaldırır. Alandaki oyunculara yarım saniye içinde yansır. */
    public void efektAyarla(Alan alan, String efekt, int seviye) {
        alan.setEfekt(efekt, seviye);
        efektleriYenile();
        kaydet();
    }

    public void efektleriTemizle(Alan alan) {
        alan.efektleriTemizle();
        efektleriYenile();
        kaydet();
    }

    public boolean uyeEkle(Alan alan, UUID id)       { return kaydetEger(alan.uyeEkle(id)); }
    public boolean uyeSil(Alan alan, UUID id)        { return kaydetEger(alan.uyeSil(id)); }
    public boolean uyeRolEkle(Alan alan, String rol) { return kaydetEger(alan.uyeRolEkle(rol)); }
    public boolean uyeRolSil(Alan alan, String rol)  { return kaydetEger(alan.uyeRolSil(rol)); }

    private boolean kaydetEger(boolean degisiklikOldu) {
        if (degisiklikOldu) kaydet();
        return degisiklikOldu;
    }

    // ═══════════════════════════════════════════════════════
    //  Yetki kararı
    // ═══════════════════════════════════════════════════════

    /** Bu yetkiyi kısıtlayan hiçbir alan yoksa false: olay işlenmeden geçilebilir. */
    public boolean aktif(AlanYetki yetki) {
        return aktifYetkiler[yetki.ordinal()];
    }

    /**
     * Eylemi engelleyen alanı döndürür; serbestse null.
     *
     * @param oyuncu çevre olaylarında null
     * @param tur    ilgili blok/eşya; yoksa null
     */
    public Alan engelleyen(Player oyuncu, Block blok, AlanYetki yetki, Material tur) {
        if (!aktif(yetki)) return null;
        int x = blok.getX(), z = blok.getZ();
        return karar(indeks.adaylar(blok.getWorld().getName(), x, z),
                oyuncu, x, blok.getY(), z, yetki, tur, false, 0, 0, 0);
    }

    public Alan engelleyen(Player oyuncu, Location loc, AlanYetki yetki, Material tur) {
        if (!aktif(yetki)) return null;
        int x = loc.getBlockX(), z = loc.getBlockZ();
        return karar(indeks.adaylar(loc.getWorld().getName(), x, z),
                oyuncu, x, loc.getBlockY(), z, yetki, tur, false, 0, 0, 0);
    }

    /**
     * Yalnızca {@code hedef}'i içerip {@code kaynak}'ı içermeyen alanları değerlendirir:
     * giriş (kaynak=from, hedef=to), çıkış (tersi) ve dışarıdan gelen etkiler için.
     */
    public Alan sinirEngeli(Player oyuncu, Location kaynak, Location hedef, AlanYetki yetki) {
        if (!aktif(yetki) || hedef.getWorld() == null) return null;
        int x = hedef.getBlockX(), z = hedef.getBlockZ();
        Alan[] adaylar = indeks.adaylar(hedef.getWorld().getName(), x, z);
        if (adaylar.length == 0) return null;
        boolean ayniDunya = hedef.getWorld().equals(kaynak.getWorld());
        return karar(adaylar, oyuncu, x, hedef.getBlockY(), z, yetki, null,
                ayniDunya, kaynak.getBlockX(), kaynak.getBlockY(), kaynak.getBlockZ());
    }

    public Alan sinirEngeli(Block kaynak, Block hedef, AlanYetki yetki) {
        if (!aktif(yetki)) return null;
        int x = hedef.getX(), z = hedef.getZ();
        Alan[] adaylar = indeks.adaylar(hedef.getWorld().getName(), x, z);
        if (adaylar.length == 0) return null;
        return karar(adaylar, null, x, hedef.getY(), z, yetki, null,
                true, kaynak.getX(), kaynak.getY(), kaynak.getZ());
    }

    /**
     * Karar sırası (WorldGuard mantığı):
     *  1. En yüksek öncelikli, kuralı olan alan(lar) karar verir.
     *  2. Aynı öncelikte biri bile reddederse sonuç rettir.
     *  3. Hiçbirinin kuralı yoksa global varsayılan geçerlidir.
     *  4. Ret çıkarsa son olarak bypass yetkisine bakılır.
     *
     * @param adaylar önceliğe göre azalan sıralı
     */
    private Alan karar(Alan[] adaylar, Player oyuncu, int x, int y, int z, AlanYetki yetki, Material tur,
                       boolean haricVar, int hx, int hy, int hz) {
        // En sık durum: tek alan ve onun da bu konuda kuralı yok → üyelik sorgusuna gerek yok
        if (adaylar.length == 0 || (adaylar.length == 1 && adaylar[0].getKural(yetki).bosMu()
                && globalVarsayilan[yetki.ordinal()] != YetkiDurumu.IZINVERME)) return null;

        Alan kuralsiz = null;
        boolean izinVar = false;
        int izinOnceligi = 0;

        for (Alan a : adaylar) {
            if (izinVar && a.getOncelik() != izinOnceligi) return null;
            if (!a.icerir(x, y, z)) continue;
            if (haricVar && a.icerir(hx, hy, hz)) continue;

            switch (a.karar(oyuncu, yetki, tur)) {
                case RET:
                    return muafMi(oyuncu) ? null : a;
                case IZIN:
                    izinVar = true;
                    izinOnceligi = a.getOncelik();
                    break;
                default:
                    if (kuralsiz == null) kuralsiz = a;
            }
        }
        if (izinVar || kuralsiz == null) return null;
        if (globalVarsayilan[yetki.ordinal()] != YetkiDurumu.IZINVERME) return null;
        return muafMi(oyuncu) ? null : kuralsiz;
    }

    /** OP, bypass veya admin yetkisi olanlar korumalardan muaftır (/alan bypass ile kapatmadıkça). */
    private boolean muafMi(Player p) {
        if (p == null) return false;
        return (p.isOp() || p.hasPermission("alankontrol.bypass") || p.hasPermission("alankontrol.admin"))
                && !bypassKapali.contains(p.getUniqueId());
    }

    /** @return bypass artık açıksa true */
    public boolean bypassDegistir(Player p) {
        UUID id = p.getUniqueId();
        if (bypassKapali.remove(id)) return true;
        bypassKapali.add(id);
        return false;
    }

    public void oyuncuAyrildi(UUID id) {
        bypassKapali.remove(id);
    }

    // ═══════════════════════════════════════════════════════
    //  Sorgular
    // ═══════════════════════════════════════════════════════

    public Alan getAlan(String isim) {
        return isim == null ? null : alanlar.get(Alan.anahtar(isim));
    }

    public Collection<Alan> getAlanlar() {
        return Collections.unmodifiableCollection(alanlar.values());
    }

    public int getAlanSayisi() {
        return alanlar.size();
    }

    public List<String> getIsimler() {
        return alanlar.values().stream().map(Alan::getIsim).sorted().collect(Collectors.toList());
    }

    /** Konumu kapsayan tüm alanlar, önceliğe göre sıralı. */
    public List<Alan> getAlanlarAtLocation(Location loc) {
        if (loc == null || loc.getWorld() == null) return Collections.emptyList();
        List<Alan> sonuc = new ArrayList<>();
        for (Alan a : indeks.adaylar(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockZ())) {
            if (a.icerir(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ())) sonuc.add(a);
        }
        return sonuc;
    }

    public boolean efektVarMi() {
        return efektVar;
    }

    /**
     * Bu konumda oyuncuya verilmesi gereken efektler (ad → seviye).
     * Aynı efekt iç içe alanlarda varsa önceliği yüksek olanın, öncelik eşitse yüksek seviye geçerlidir.
     */
    public Map<String, Integer> efektler(Location loc) {
        if (!efektVar || loc.getWorld() == null) return Collections.emptyMap();
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        Map<String, Integer> sonuc = Collections.emptyMap();
        Map<String, Integer> oncelikler = null;
        for (Alan a : indeks.adaylar(loc.getWorld().getName(), x, z)) {
            if (a.getEfektler().isEmpty() || !a.icerir(x, y, z)) continue;
            if (oncelikler == null) {
                sonuc = new HashMap<>();
                oncelikler = new HashMap<>();
            }
            for (Map.Entry<String, Integer> e : a.getEfektler().entrySet()) {
                // Adaylar önceliğe göre azalan sıralı: ilk gelen en yüksek önceliklidir
                Integer oncelik = oncelikler.putIfAbsent(e.getKey(), a.getOncelik());
                if (oncelik == null || oncelik == a.getOncelik()) sonuc.merge(e.getKey(), e.getValue(), Math::max);
            }
        }
        return sonuc;
    }

    /** Alandaki oyuncu sayısı; bilinmeyen alan → 0. Sonuç cache-suresi boyunca saklanır. */
    public int getOyuncuSayisi(String isim) {
        if (isim == null) return 0;
        Sayac s = sayac;
        long simdi = System.nanoTime() / 1_000_000L;
        if (!s.gecerli || simdi - s.zaman >= sayacOmruMs) {
            s = new Sayac(oyunculariSay(), simdi, true);
            sayac = s;
        }
        return s.sayilar.getOrDefault(Alan.anahtar(isim), 0);
    }

    /** Alan × oyuncu yerine oyuncu başına tek indeks sorgusu. */
    private Map<String, Integer> oyunculariSay() {
        AlanIndeks ix = indeks;
        Map<String, Integer> sonuc = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Location l = p.getLocation();
            if (l.getWorld() == null) continue;
            int x = l.getBlockX(), y = l.getBlockY(), z = l.getBlockZ();
            for (Alan a : ix.adaylar(l.getWorld().getName(), x, z)) {
                if (a.icerir(x, y, z)) sonuc.merge(a.getAnahtar(), 1, Integer::sum);
            }
        }
        return sonuc;
    }
}
