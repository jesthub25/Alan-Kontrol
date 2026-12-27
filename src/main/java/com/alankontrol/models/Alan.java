package com.alankontrol.models;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Bir alan: iki köşe (blok koordinatı), öncelik, üyeler ve yetki başına {@link AlanKural}.
 *
 * Dünya yalnızca ismiyle tutulur: dünya henüz yüklenmemişse bile (Multiverse vb.)
 * alan kaybolmaz, dünya yüklenince çalışır.
 *
 * Kurallar ana thread'de değiştirilir. Sınırlar başka thread'den (PlaceholderAPI) okunabilir.
 */
public final class Alan {

    /** Blok koordinatı. */
    public static final class Nokta {
        private final int x, y, z;

        public Nokta(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }

        @Override
        public boolean equals(Object o) {
            return o instanceof Nokta && x == ((Nokta) o).x && y == ((Nokta) o).y && z == ((Nokta) o).z;
        }

        @Override
        public int hashCode() { return (x * 31 + y) * 31 + z; }

        @Override
        public String toString() { return x + " " + y + " " + z; }
    }

    /** Değişmez; tek referansla yayınlandığı için başka thread yarım güncellenmiş sınır göremez. */
    private static final class Sinir {
        final Nokta pos1, pos2;
        final int minX, minY, minZ, maxX, maxY, maxZ;

        Sinir(Nokta a, Nokta b) {
            pos1 = a;
            pos2 = b;
            minX = Math.min(a.x, b.x);
            minY = Math.min(a.y, b.y);
            minZ = Math.min(a.z, b.z);
            maxX = Math.max(a.x, b.x);
            maxY = Math.max(a.y, b.y);
            maxZ = Math.max(a.z, b.z);
        }
    }

    private final String isim;
    private final String anahtar;
    private final String dunya;
    /** Bu yetkiye sahip oyuncular alanın üyesi sayılır. */
    private final String uyeDugumu;

    private volatile Sinir sinir;
    private int oncelik;

    private final AlanKural[] kurallar = new AlanKural[AlanYetki.values().length];
    private final Set<UUID> uyeler = new LinkedHashSet<>();
    private Set<String> uyeRolleri = Collections.emptySet();
    private String[] uyeRolDugumleri = new String[0];
    /** Alana girenlere verilen efektler: ad → seviye (1 = I). */
    private final Map<String, Integer> efektler = new TreeMap<>();

    public Alan(String isim, String dunya, Nokta pos1, Nokta pos2) {
        this.isim = isim;
        this.anahtar = anahtar(isim);
        this.dunya = dunya;
        this.uyeDugumu = "alankontrol.uye." + anahtar;
        this.sinir = new Sinir(pos1, pos2);
        Arrays.fill(kurallar, AlanKural.BOS);
    }

    /** Türkçe sistemlerde "I".toLowerCase() → "ı" olur; anahtarlar için dil bağımsız çevrim şart. */
    public static String anahtar(String isim) {
        return isim.toLowerCase(Locale.ROOT);
    }

    // ───────── Konum ─────────

    /** Dünya kontrolü yapmaz; çağıran aynı dünyadaki alanları seçmiş olmalıdır. */
    public boolean icerir(int x, int y, int z) {
        Sinir s = sinir;
        return x >= s.minX && x <= s.maxX
                && z >= s.minZ && z <= s.maxZ
                && y >= s.minY && y <= s.maxY;
    }

    public boolean icerideMi(Location loc) {
        return loc != null && loc.getWorld() != null && loc.getWorld().getName().equals(dunya)
                && icerir(loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    // ───────── Karar ─────────

    public Karar karar(Player oyuncu, AlanYetki yetki, Material blok) {
        return kurallar[yetki.ordinal()].karar(this, oyuncu, blok);
    }

    /** Oyuncu üye listesinde, üye rollerinden birinde veya alankontrol.uye.<alan> yetkisine sahip mi? */
    public boolean uyeMi(Player oyuncu) {
        if (oyuncu == null) return false;
        return uyeler.contains(oyuncu.getUniqueId())
                || AlanKural.dugumVarMi(oyuncu, uyeRolDugumleri)
                || AlanKural.acikcaVar(oyuncu, uyeDugumu);
    }

    // ───────── Değiştirme (AlanManager üzerinden çağrılmalı) ─────────

    public AlanKural getKural(AlanYetki yetki)             { return kurallar[yetki.ordinal()]; }
    public void setKural(AlanYetki yetki, AlanKural kural) { kurallar[yetki.ordinal()] = kural; }

    public void setPos1(Nokta n) { sinir = new Sinir(n, sinir.pos2); }
    public void setPos2(Nokta n) { sinir = new Sinir(sinir.pos1, n); }
    public void setOncelik(int oncelik) { this.oncelik = oncelik; }

    /** @param seviye 0 → efekti kaldırır */
    public void setEfekt(String efekt, int seviye) {
        if (seviye <= 0) efektler.remove(efekt);
        else efektler.put(efekt, Math.min(seviye, AlanEfekt.EN_YUKSEK_SEVIYE));
    }

    public void efektleriTemizle() { efektler.clear(); }

    public boolean uyeEkle(UUID id) { return uyeler.add(id); }
    public boolean uyeSil(UUID id)  { return uyeler.remove(id); }

    public boolean uyeRolEkle(String rol) {
        Set<String> yeni = new TreeSet<>(uyeRolleri);
        yeni.add(rol.toLowerCase(Locale.ROOT));
        return uyeRolleriniAyarla(yeni);
    }

    public boolean uyeRolSil(String rol) {
        Set<String> yeni = new TreeSet<>(uyeRolleri);
        yeni.remove(rol.toLowerCase(Locale.ROOT));
        return uyeRolleriniAyarla(yeni);
    }

    private boolean uyeRolleriniAyarla(Collection<String> roller) {
        Set<String> yeni = AlanKural.rolleriNormallestir(roller);
        if (yeni.equals(uyeRolleri)) return false;
        uyeRolleri = yeni;
        uyeRolDugumleri = AlanKural.rolDugumleri(yeni);
        return true;
    }

    // ───────── Yükleme / Kayıt ─────────

    /** @return veri eksikse null */
    public static Alan yukle(String isim, ConfigurationSection cfg, Logger log) {
        String dunya = cfg.getString("pos1.world", "");
        if (dunya.isEmpty() || !cfg.isConfigurationSection("pos2")) {
            log.warning("'" + isim + "' alanının konum bilgisi eksik, atlandı.");
            return null;
        }
        Alan alan = new Alan(isim, dunya, noktaOku(cfg, "pos1"), noktaOku(cfg, "pos2"));
        alan.oncelik = cfg.getInt("oncelik", 0);

        for (AlanYetki yetki : AlanYetki.values()) {
            String k = yetki.getKonfig();
            List<Material> bloklar = new ArrayList<>();
            for (String ad : cfg.getStringList("bloklar." + k)) {
                Material m = Material.matchMaterial(ad);
                if (m == null) log.warning("'" + isim + "' alanında bilinmeyen blok atlandı: " + ad);
                else bloklar.add(m);
            }
            alan.setKural(yetki, AlanKural.olustur(
                    YetkiDurumu.fromKonfig(cfg.getString("yetkiler." + k)),
                    bloklar, cfg.getStringList("roller." + k)));
        }

        for (String id : cfg.getStringList("uyeler")) {
            try {
                alan.uyeler.add(UUID.fromString(id));
            } catch (IllegalArgumentException e) {
                log.warning("'" + isim + "' alanında geçersiz üye UUID atlandı: " + id);
            }
        }
        alan.uyeRolleriniAyarla(cfg.getStringList("uye-roller"));

        // Sunucu sürümünde olmayan efektler de tutulur; sürüm yükselince çalışmaya başlar
        ConfigurationSection efektSec = cfg.getConfigurationSection("efektler");
        if (efektSec != null) {
            for (String ad : efektSec.getKeys(false)) {
                int seviye = efektSec.getInt(ad, 0);
                if (seviye <= 0) log.warning("'" + isim + "' alanında geçersiz efekt seviyesi atlandı: " + ad);
                else alan.setEfekt(AlanEfekt.normallestir(ad), seviye);
            }
        }
        return alan;
    }

    private static Nokta noktaOku(ConfigurationSection cfg, String yol) {
        return new Nokta(
                (int) Math.floor(cfg.getDouble(yol + ".x")),
                (int) Math.floor(cfg.getDouble(yol + ".y")),
                (int) Math.floor(cfg.getDouble(yol + ".z")));
    }

    public void kaydet(ConfigurationSection cfg) {
        Sinir s = sinir;
        noktaYaz(cfg, "pos1", s.pos1);
        noktaYaz(cfg, "pos2", s.pos2);
        cfg.set("oncelik", oncelik);

        for (AlanYetki yetki : AlanYetki.values()) {
            AlanKural kural = getKural(yetki);
            String k = yetki.getKonfig();
            if (kural.getDurum() != YetkiDurumu.BOS) cfg.set("yetkiler." + k, kural.getDurum().getKonfig());
            if (!kural.getBloklar().isEmpty()) {
                cfg.set("bloklar." + k, kural.getBloklar().stream().map(Enum::name).collect(Collectors.toList()));
            }
            if (!kural.getRoller().isEmpty()) cfg.set("roller." + k, new ArrayList<>(kural.getRoller()));
        }
        if (!uyeler.isEmpty())     cfg.set("uyeler", uyeler.stream().map(UUID::toString).collect(Collectors.toList()));
        if (!uyeRolleri.isEmpty()) cfg.set("uye-roller", new ArrayList<>(uyeRolleri));
        efektler.forEach((ad, seviye) -> cfg.set("efektler." + ad, seviye));
    }

    private void noktaYaz(ConfigurationSection cfg, String yol, Nokta n) {
        cfg.set(yol + ".world", dunya);
        cfg.set(yol + ".x", n.x);
        cfg.set(yol + ".y", n.y);
        cfg.set(yol + ".z", n.z);
    }

    // ───────── equals / hashCode — isim bazlı ─────────

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Alan && anahtar.equals(((Alan) obj).anahtar);
    }

    @Override
    public int hashCode() { return anahtar.hashCode(); }

    // ───────── Getters ─────────

    public String getIsim()            { return isim; }
    public String getAnahtar()         { return anahtar; }
    public String getWorld()           { return dunya; }
    public int getOncelik()            { return oncelik; }
    public Nokta getPos1()             { return sinir.pos1; }
    public Nokta getPos2()             { return sinir.pos2; }
    public Set<UUID> getUyeler()       { return Collections.unmodifiableSet(uyeler); }
    public Set<String> getUyeRolleri() { return uyeRolleri; }
    public Map<String, Integer> getEfektler() { return Collections.unmodifiableMap(efektler); }
    /** @return efekt seçili değilse 0 */
    public int getEfektSeviyesi(String efekt) { return efektler.getOrDefault(efekt, 0); }

    public int minChunkX() { return sinir.minX >> 4; }
    public int maxChunkX() { return sinir.maxX >> 4; }
    public int minChunkZ() { return sinir.minZ >> 4; }
    public int maxChunkZ() { return sinir.maxZ >> 4; }
}
