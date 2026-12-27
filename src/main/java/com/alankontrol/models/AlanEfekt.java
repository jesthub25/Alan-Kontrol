package com.alankontrol.models;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Alanlarda verilebilen iksir efektleri.
 *
 * Bukkit'teki efekt adları sürümler arasında değiştiği için (SLOW → SLOWNESS vb.) her yerde
 * oyunun kendi adı (speed, slowness...) kullanılır; sunucu sürümü yükselse de kayıtlar geçerli kalır.
 */
public final class AlanEfekt {

    public static final int EN_YUKSEK_SEVIYE = 100;

    /** Eski Bukkit adı → oyundaki ad. Listede olmayanların iki adı da aynıdır. */
    private static final Map<String, String> ESKI_ADLAR = new HashMap<>();
    private static final Map<String, String> BASLIKLAR = new HashMap<>();
    private static final Map<String, Material> IKONLAR = new HashMap<>();

    static {
        ESKI_ADLAR.put("slow", "slowness");
        ESKI_ADLAR.put("fast_digging", "haste");
        ESKI_ADLAR.put("slow_digging", "mining_fatigue");
        ESKI_ADLAR.put("increase_damage", "strength");
        ESKI_ADLAR.put("heal", "instant_health");
        ESKI_ADLAR.put("harm", "instant_damage");
        ESKI_ADLAR.put("jump", "jump_boost");
        ESKI_ADLAR.put("confusion", "nausea");
        ESKI_ADLAR.put("damage_resistance", "resistance");

        tanim("speed", "Hız", Material.SUGAR);
        tanim("slowness", "Yavaşlık", Material.SOUL_SAND);
        tanim("haste", "Acele (hızlı kazma)", Material.REDSTONE);
        tanim("mining_fatigue", "Kazma Yorgunluğu", Material.PRISMARINE_SHARD);
        tanim("strength", "Güç", Material.BLAZE_POWDER);
        tanim("jump_boost", "Zıplama", Material.RABBIT_FOOT);
        tanim("nausea", "Mide Bulantısı", Material.PUFFERFISH);
        tanim("regeneration", "Yenilenme", Material.GHAST_TEAR);
        tanim("resistance", "Direnç", Material.IRON_INGOT);
        tanim("fire_resistance", "Ateş Direnci", Material.MAGMA_CREAM);
        tanim("water_breathing", "Su Altında Nefes", Material.NAUTILUS_SHELL);
        tanim("invisibility", "Görünmezlik", Material.GLASS);
        tanim("blindness", "Körlük", Material.INK_SAC);
        tanim("night_vision", "Gece Görüşü", Material.GOLDEN_CARROT);
        tanim("hunger", "Açlık", Material.ROTTEN_FLESH);
        tanim("weakness", "Zayıflık", Material.FERMENTED_SPIDER_EYE);
        tanim("poison", "Zehir", Material.SPIDER_EYE);
        tanim("wither", "Solma (Wither)", Material.WITHER_ROSE);
        tanim("health_boost", "Can Artışı", Material.GOLDEN_APPLE);
        tanim("absorption", "Emilim (sarı kalp)", Material.ENCHANTED_GOLDEN_APPLE);
        tanim("saturation", "Doygunluk", Material.COOKED_BEEF);
        tanim("glowing", "Parlama", Material.GLOWSTONE_DUST);
        tanim("levitation", "Havada Süzülme", Material.SHULKER_SHELL);
        tanim("luck", "Şans", Material.EMERALD);
        tanim("unluck", "Şanssızlık", Material.COAL);
        tanim("slow_falling", "Yavaş Düşüş", Material.PHANTOM_MEMBRANE);
        tanim("conduit_power", "Kanal Gücü", Material.HEART_OF_THE_SEA);
        tanim("dolphins_grace", "Yunus Zarafeti", Material.TROPICAL_FISH);
        tanim("hero_of_the_village", "Köy Kahramanı", Material.BELL);
        tanim("darkness", "Karanlık", Material.BLACK_DYE);
        tanim("wind_charged", "Rüzgâr Yüklü", Material.WHITE_DYE);
        tanim("weaving", "Ağ Örme", Material.COBWEB);
        tanim("oozing", "Sızma (balçık)", Material.SLIME_BALL);
        tanim("infested", "İstila (gümüşçün)", Material.STONE);
    }

    /**
     * Alanda sürekli verilemeyecekler: anlık can/hasar her tick işler (ölümsüzlük veya anında ölüm),
     * uğursuzluk efektleri de köylerde sürekli baskın başlatır.
     */
    private static final Set<String> VERILEMEZ = new HashSet<>(Arrays.asList(
            "instant_health", "instant_damage", "bad_omen", "raid_omen", "trial_omen"));

    /** Sunucu sürümünde bulunan efektler; ilk kullanımda (sunucu açıkken) kurulur. */
    private static final class Turler {
        static final Map<String, PotionEffectType> HEPSI = new TreeMap<>();

        static {
            for (PotionEffectType t : PotionEffectType.values()) {
                if (t == null) continue; // eski sürümlerde dizide boşluk olabilir
                String ad = normallestir(t.getName());
                if (ad.matches("[a-z0-9_]+") && !VERILEMEZ.contains(ad)) HEPSI.put(ad, t);
            }
        }
    }

    private AlanEfekt() {}

    private static void tanim(String ad, String baslik, Material ikon) {
        BASLIKLAR.put(ad, baslik);
        IKONLAR.put(ad, ikon);
    }

    /** "SLOW", "minecraft:slowness", "Slowness" → "slowness" */
    public static String normallestir(String ad) {
        String s = ad.toLowerCase(Locale.ROOT);
        if (s.startsWith("minecraft:")) s = s.substring("minecraft:".length());
        return ESKI_ADLAR.getOrDefault(s, s);
    }

    /** @return bu sunucu sürümünde yoksa veya alanda verilemiyorsa null */
    public static PotionEffectType tur(String ad) {
        return Turler.HEPSI.get(ad);
    }

    public static List<String> adlar() {
        return Collections.unmodifiableList(new ArrayList<>(Turler.HEPSI.keySet()));
    }

    public static String baslik(String ad) {
        return BASLIKLAR.getOrDefault(ad, ad.replace('_', ' '));
    }

    public static Material ikon(String ad) {
        return IKONLAR.getOrDefault(ad, Material.GLASS_BOTTLE);
    }
}
