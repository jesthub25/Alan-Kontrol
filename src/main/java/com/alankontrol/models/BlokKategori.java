package com.alankontrol.models;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/** Tek tıkla eklenebilen hazır blok grupları. */
public enum BlokKategori {

    TAHTA("tahta", "Tahtalar", Material.OAK_PLANKS, ad -> ad.endsWith("_PLANKS")),
    KUTUK("kutuk", "Kütükler", Material.OAK_LOG,
            ad -> ad.endsWith("_LOG") || ad.endsWith("_WOOD") || ad.endsWith("_HYPHAE")
                    || (ad.endsWith("_STEM") && !ad.equals("MUSHROOM_STEM"))),
    YAPRAK("yaprak", "Yapraklar", Material.OAK_LEAVES, ad -> ad.endsWith("_LEAVES")),
    TOPRAK("toprak", "Toprak ve Kum", Material.DIRT, listede("DIRT", "GRASS_BLOCK", "COARSE_DIRT", "ROOTED_DIRT",
            "PODZOL", "MYCELIUM", "MUD", "CLAY", "SAND", "RED_SAND", "GRAVEL", "SOUL_SAND", "SOUL_SOIL")),
    TAS("tas", "Taşlar", Material.STONE, listede("STONE", "COBBLESTONE", "MOSSY_COBBLESTONE", "SMOOTH_STONE",
            "STONE_BRICKS", "ANDESITE", "DIORITE", "GRANITE", "DEEPSLATE", "COBBLED_DEEPSLATE", "TUFF", "CALCITE",
            "SANDSTONE", "RED_SANDSTONE", "BLACKSTONE", "BASALT", "NETHERRACK", "END_STONE")),
    CEVHER("cevher", "Cevherler", Material.DIAMOND_ORE, ad -> ad.endsWith("_ORE") || ad.equals("ANCIENT_DEBRIS")),
    YUN("yun", "Yünler", Material.WHITE_WOOL, ad -> ad.endsWith("_WOOL")),
    CAM("cam", "Camlar", Material.GLASS, ad -> ad.endsWith("GLASS") || ad.endsWith("GLASS_PANE")),
    BETON("beton", "Betonlar", Material.WHITE_CONCRETE,
            ad -> ad.endsWith("_CONCRETE") || ad.endsWith("_CONCRETE_POWDER")),
    EKIN("ekin", "Ekinler", Material.WHEAT_SEEDS, listede("WHEAT_SEEDS", "CARROT", "POTATO", "BEETROOT_SEEDS",
            "MELON_SEEDS", "PUMPKIN_SEEDS", "MELON", "PUMPKIN", "NETHER_WART", "SUGAR_CANE", "CACTUS", "BAMBOO",
            "COCOA_BEANS", "SWEET_BERRIES", "TORCHFLOWER_SEEDS", "PITCHER_POD")),
    KAPI("kapi", "Kapılar", Material.OAK_DOOR,
            ad -> ad.endsWith("_DOOR") || ad.endsWith("_TRAPDOOR") || ad.endsWith("_FENCE_GATE")),
    DUGME("dugme", "Düğme ve Şalterler", Material.LEVER,
            ad -> ad.endsWith("_BUTTON") || ad.equals("LEVER") || ad.endsWith("_PRESSURE_PLATE")),
    SANDIK("sandik", "Sandıklar", Material.CHEST,
            ad -> ad.endsWith("SHULKER_BOX") || ad.equals("CHEST") || ad.equals("TRAPPED_CHEST")
                    || ad.equals("BARREL") || ad.equals("ENDER_CHEST")),
    CALISMA("calisma", "Çalışma Blokları", Material.CRAFTING_TABLE, listede("CRAFTING_TABLE", "FURNACE",
            "BLAST_FURNACE", "SMOKER", "ANVIL", "CHIPPED_ANVIL", "DAMAGED_ANVIL", "ENCHANTING_TABLE", "GRINDSTONE",
            "SMITHING_TABLE", "STONECUTTER", "LOOM", "CARTOGRAPHY_TABLE", "BREWING_STAND"));

    private final String konfig;
    private final String baslik;
    private final Material ikon;
    private final Predicate<String> filtre;
    private Set<Material> bloklar;

    BlokKategori(String konfig, String baslik, Material ikon, Predicate<String> filtre) {
        this.konfig = konfig;
        this.baslik = baslik;
        this.ikon = ikon;
        this.filtre = filtre;
    }

    private static Predicate<String> listede(String... adlar) {
        return new HashSet<>(Arrays.asList(adlar))::contains;
    }

    public String getKonfig() { return konfig; }
    public String getBaslik() { return baslik; }
    public Material getIkon() { return ikon; }

    /** Sunucu sürümünde bulunan, bu gruba ait bloklar. */
    public Set<Material> getBloklar() {
        if (bloklar == null) {
            EnumSet<Material> set = EnumSet.noneOf(Material.class);
            for (Material m : Material.values()) {
                if (!m.name().startsWith("LEGACY_") && BlokEsleme.kanonik(m) == m
                        && BlokEsleme.eklenebilir(m) && filtre.test(m.name())) {
                    set.add(m);
                }
            }
            bloklar = Collections.unmodifiableSet(set);
        }
        return bloklar;
    }

    public static BlokKategori fromKonfig(String ad) {
        for (BlokKategori k : values()) {
            if (k.konfig.equalsIgnoreCase(ad)) return k;
        }
        return null;
    }
}
