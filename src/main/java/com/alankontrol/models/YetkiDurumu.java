package com.alankontrol.models;

/**
 * Bir yetki için olası üç durum.
 */
public enum YetkiDurumu {

    /** Yetki açıkça verilmiş — herkes yapabilir */
    IZINVER("izinver"),

    /** Yetki açıkça reddedilmiş — kimse yapamaz */
    IZINVERME("izinverme"),

    /**
     * Kısıtlama yok — Bukkit/Spigot izin sistemine bırakılır.
     * Bu alanda özel bir zorunluluk uygulanmaz.
     */
    BOS("bos");

    private final String konfig;

    YetkiDurumu(String konfig) {
        this.konfig = konfig;
    }

    public String getKonfig() {
        return konfig;
    }

    /**
     * Config anahtarından enum döndürür.
     * Bilinmeyen değer → BOS (güvenli varsayılan).
     */
    public static YetkiDurumu fromKonfig(String key) {
        if (key == null) return BOS;
        for (YetkiDurumu d : values()) {
            if (d.konfig.equalsIgnoreCase(key)) return d;
        }
        return BOS;
    }
}
