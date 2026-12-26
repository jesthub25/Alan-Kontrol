package com.alankontrol.models;

import org.bukkit.Material;

/**
 * Bir alanda kontrol edilebilen tüm yetki türleri.
 * Her yetki için üç durum geçerlidir: IZINVER, IZINVERME, BOS.
 */
public enum AlanYetki {

    // ── Oyuncu yetkileri (rol ve üye istisnası alabilir) ──
    GIR("gir", "Giriş", "Alana girme", Material.OAK_DOOR, "giris-engellendi", Tur.OYUNCU),
    CIK("cik", "Çıkış", "Alandan çıkma", Material.IRON_DOOR, "cikis-engellendi", Tur.OYUNCU),
    KIR("kir", "Blok Kırma", "Blok kırma", Material.DIAMOND_PICKAXE, "kir-engellendi", Tur.BLOK),
    KOY("koy", "Blok Koyma", "Blok koyma", Material.GRASS_BLOCK, "koy-engellendi", Tur.BLOK),
    INTERACT("interact", "Etkileşim", "Sandık, kapı, düğme vb. kullanma", Material.CHEST, "interact-engellendi", Tur.BLOK),
    ITEM("item", "Eşya", "Eşya atma ve toplama", Material.HOPPER, "item-engellendi", Tur.OYUNCU),
    HASAR("hasar", "Hasar / PvP", "Hasar verme ve alma", Material.DIAMOND_SWORD, "hasar-engellendi", Tur.OYUNCU),
    KOMUT("komut", "Komut", "Komut kullanma", Material.COMMAND_BLOCK, "komut-engellendi", Tur.OYUNCU),

    // ── Çevre kuralları (oyuncudan bağımsız) ──
    PATLAMA("patlama", "Patlama", "Patlamaların blok kırması", Material.TNT, null, Tur.CEVRE),
    ATES("ates", "Ateş", "Ateşin yayılması ve blok yakması", Material.FLINT_AND_STEEL, null, Tur.CEVRE),
    DIS_ETKI("dis-etki", "Dış Etki", "Dışarıdan piston, sıvı ve mob müdahalesi", Material.PISTON, null, Tur.CEVRE),
    MOB_DOGMA("mob-dogma", "Mob Doğması", "Doğal ve spawner mob doğması", Material.SPAWNER, null, Tur.CEVRE);

    private enum Tur { OYUNCU, BLOK, CEVRE }

    private final String konfig;
    private final String baslik;
    private final String aciklama;
    private final Material ikon;
    private final String mesajAnahtari;
    private final Tur tur;

    AlanYetki(String konfig, String baslik, String aciklama, Material ikon, String mesajAnahtari, Tur tur) {
        this.konfig = konfig;
        this.baslik = baslik;
        this.aciklama = aciklama;
        this.ikon = ikon;
        this.mesajAnahtari = mesajAnahtari;
        this.tur = tur;
    }

    /** Config'deki anahtar adı (küçük harf) */
    public String getKonfig()        { return konfig; }
    public String getBaslik()        { return baslik; }
    public String getAciklama()      { return aciklama; }
    public Material getIkon()        { return ikon; }
    /** Engellendiğinde gönderilecek mesajın anahtarı; çevre kurallarında null. */
    public String getMesajAnahtari() { return mesajAnahtari; }

    /** Bu yetki için blok istisna listesi tanımlanabilir mi? */
    public boolean blokDestekli()    { return tur == Tur.BLOK; }

    /** Oyuncudan bağımsız çevre kuralı mı? (rol/üye istisnası uygulanmaz) */
    public boolean cevresel()        { return tur == Tur.CEVRE; }

    /** Config anahtarından enum döndürür (harf duyarsız); eşleşme yoksa null. */
    public static AlanYetki fromKonfig(String key) {
        if (key == null) return null;
        for (AlanYetki y : values()) {
            if (y.konfig.equalsIgnoreCase(key)) return y;
        }
        return null;
    }

    public static String[] konfigIsimleri() {
        AlanYetki[] vals = values();
        String[] result = new String[vals.length];
        for (int i = 0; i < vals.length; i++) result[i] = vals[i].konfig;
        return result;
    }
}
