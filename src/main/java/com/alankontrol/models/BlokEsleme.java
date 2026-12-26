package com.alankontrol.models;

import org.bukkit.Material;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;

import java.util.BitSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Blok ↔ eşya eşlemesi.
 *
 * Bazı bloklar yerleştirilince farklı bir Material olur (TORCH → WALL_TORCH, REDSTONE → REDSTONE_WIRE,
 * WHEAT_SEEDS → WHEAT). Yönetici listeye meşale eklediğinde duvardaki meşale de kapsansın diye
 * hem liste hem sorgu "kanonik" (elde tutulan) karşılığa çevrilir.
 *
 * Tablolar bir kez hesaplanır; sorgular dizi/bit okumasıdır. İsimle aranır, böylece
 * eski sürümlerde bulunmayan bloklar sorun çıkarmaz.
 */
public final class BlokEsleme {

    private static final String[][] OZEL = {
            {"REDSTONE_WIRE", "REDSTONE"}, {"TRIPWIRE", "STRING"},
            {"WHEAT", "WHEAT_SEEDS"}, {"CARROTS", "CARROT"}, {"POTATOES", "POTATO"},
            {"BEETROOTS", "BEETROOT_SEEDS"}, {"COCOA", "COCOA_BEANS"},
            {"MELON_STEM", "MELON_SEEDS"}, {"ATTACHED_MELON_STEM", "MELON_SEEDS"},
            {"PUMPKIN_STEM", "PUMPKIN_SEEDS"}, {"ATTACHED_PUMPKIN_STEM", "PUMPKIN_SEEDS"},
            {"TORCHFLOWER_CROP", "TORCHFLOWER_SEEDS"}, {"PITCHER_CROP", "PITCHER_POD"},
            {"SWEET_BERRY_BUSH", "SWEET_BERRIES"},
            {"CAVE_VINES", "GLOW_BERRIES"}, {"CAVE_VINES_PLANT", "GLOW_BERRIES"},
            {"KELP_PLANT", "KELP"}, {"BAMBOO_SAPLING", "BAMBOO"}, {"TALL_SEAGRASS", "SEAGRASS"},
            {"WEEPING_VINES_PLANT", "WEEPING_VINES"}, {"TWISTING_VINES_PLANT", "TWISTING_VINES"},
            {"BIG_DRIPLEAF_STEM", "BIG_DRIPLEAF"},
            {"WATER", "WATER_BUCKET"}, {"LAVA", "LAVA_BUCKET"}, {"POWDER_SNOW", "POWDER_SNOW_BUCKET"},
            {"PISTON_HEAD", "PISTON"}, {"SOUL_FIRE", "FIRE"},
            {"WATER_CAULDRON", "CAULDRON"}, {"LAVA_CAULDRON", "CAULDRON"}, {"POWDER_SNOW_CAULDRON", "CAULDRON"},
    };

    /** Blok olmayan ama dünyaya yerleştirilebilen eşyalar (varlık olarak doğarlar). */
    private static final String[] VARLIK_ESYALARI = {
            "ITEM_FRAME", "GLOW_ITEM_FRAME", "PAINTING", "ARMOR_STAND", "END_CRYSTAL",
            "MINECART", "CHEST_MINECART", "FURNACE_MINECART", "HOPPER_MINECART", "TNT_MINECART", "OAK_BOAT"
    };

    private static final Material[] KANONIK = new Material[Material.values().length];
    private static final BitSet EKLENEBILIR = new BitSet();
    private static final Map<EntityType, Optional<Material>> VARLIKLAR = new EnumMap<>(EntityType.class);

    static {
        Map<String, String> ozel = new HashMap<>();
        for (String[] cift : OZEL) ozel.put(cift[0], cift[1]);

        for (Material m : Material.values()) {
            Material hedef = Material.getMaterial(karsilikAdi(m.name(), ozel));
            KANONIK[m.ordinal()] = hedef == null ? m : hedef;
        }
        for (Material m : Material.values()) {
            if (m.name().startsWith("LEGACY_")) continue;
            if (m.isBlock() && !m.isAir()) EKLENEBILIR.set(kanonik(m).ordinal());
        }
        for (String ad : VARLIK_ESYALARI) {
            Material m = Material.getMaterial(ad);
            if (m != null) EKLENEBILIR.set(m.ordinal());
        }
    }

    private BlokEsleme() {}

    private static String karsilikAdi(String ad, Map<String, String> ozel) {
        String sabit = ozel.get(ad);
        if (sabit != null) return sabit;
        if (ad.startsWith("LEGACY_")) return ad;
        if (ad.endsWith("CANDLE_CAKE")) return "CAKE";
        if (ad.startsWith("POTTED_")) return "FLOWER_POT";
        if (ad.equals("WALL_TORCH")) return "TORCH";
        // Teknenin ağaç türü eski sürümlerde varlık adından anlaşılmaz; hepsi tek tür sayılır
        if (ad.endsWith("_BOAT") || ad.endsWith("_RAFT")) return "OAK_BOAT";
        // Yalnızca duvara asılan türler; COBBLESTONE_WALL gibi gerçek duvarlar etkilenmez.
        for (String son : new String[]{"_TORCH", "_SIGN", "_HANGING_SIGN", "_BANNER", "_HEAD", "_SKULL", "_FAN"}) {
            if (ad.endsWith("_WALL" + son)) {
                return ad.substring(0, ad.length() - ("_WALL" + son).length()) + son;
            }
        }
        return ad;
    }

    /** Bloğun elde tutulan karşılığı; yoksa kendisi. */
    public static Material kanonik(Material m) {
        return KANONIK[m.ordinal()];
    }

    /** Varlığın eşya karşılığı (ITEM_FRAME, ARMOR_STAND...); yoksa null. */
    public static Material varlikEsyasi(Entity varlik) {
        return VARLIKLAR.computeIfAbsent(varlik.getType(), tur -> {
            if (varlik instanceof Boat) return Optional.ofNullable(Material.getMaterial("OAK_BOAT"));
            String ad = tur.name();
            // 1.20.5 öncesi varlık adları eşya adlarından farklıydı
            if (ad.equals("ENDER_CRYSTAL")) ad = "END_CRYSTAL";
            else if (ad.startsWith("MINECART_")) ad = ad.substring("MINECART_".length()) + "_MINECART";
            return Optional.ofNullable(Material.getMaterial(ad));
        }).orElse(null);
    }

    /** Bu eşya/blok izin listesine eklenebilir mi? */
    public static boolean eklenebilir(Material m) {
        return EKLENEBILIR.get(kanonik(m).ordinal());
    }

    /** Sağ tıklanınca gerçekten bir şey yapan blok mu? */
    public static boolean etkilesimli(Material m) {
        return Etkilesim.BLOKLAR.get(m.ordinal());
    }

    /** Sunucu hazır olduktan sonra, ilk kullanımda hesaplanır. */
    private static final class Etkilesim {
        static final BitSet BLOKLAR = new BitSet();

        static {
            for (Material m : Material.values()) {
                String ad = m.name();
                if (ad.startsWith("LEGACY_") || !m.isBlock()) continue;
                // Bukkit bunları "etkileşimli" sayar ama sağ tık işe yaramaz;
                // engellersek üzerlerine izinli blok bile konulamaz.
                if (ad.endsWith("_STAIRS") || ad.endsWith("_FENCE") || ad.endsWith("REDSTONE_ORE")) continue;
                if (m.isInteractable()) BLOKLAR.set(m.ordinal());
            }
        }
    }
}
