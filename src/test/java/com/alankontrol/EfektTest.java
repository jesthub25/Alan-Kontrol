package com.alankontrol;

import com.alankontrol.gui.AlanMenu;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.Alan;
import com.alankontrol.models.Alan.Nokta;
import com.alankontrol.models.AlanEfekt;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Alan efektleri ve eski klasörün üzerine güncelleme. */
class EfektTest {

    private static final PotionEffectType HIZ = PotionEffectType.SPEED;

    private ServerMock server;
    private AlanKontrol plugin;
    private AlanManager manager;
    private World world;
    private PlayerMock ali;
    private Alan spawn;
    private Locale eskiDil;

    @BeforeEach
    void hazirla() {
        eskiDil = Locale.getDefault();
        server = MockBukkit.mock();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        plugin = MockBukkit.load(AlanKontrol.class);
        manager = plugin.getAlanManager();
        world = server.addSimpleWorld("world");
        ali = server.addPlayer("Ali");
        ali.setLocation(yer(50));
        spawn = new Alan("Spawn", "world", new Nokta(0, 0, 0), new Nokta(20, 100, 20));
        manager.alanOlustur(spawn);
        manager.efektAyarla(spawn, "speed", 2);
    }

    @AfterEach
    void bitir() {
        MockBukkit.unmock();
        Locale.setDefault(eskiDil);
    }

    private Location yer(double x) { return new Location(world, x, 50, 5); }

    private void yuru(double x) {
        Location from = ali.getLocation();
        ali.setLocation(yer(x));
        server.getPluginManager().callEvent(new PlayerMoveEvent(ali, from, yer(x)));
    }

    private void bekle(int tick) { server.getScheduler().performTicks(tick); }

    /** @return -1 efekt yok, yoksa seviye */
    private int seviye(PotionEffectType tur) {
        PotionEffect e = ali.getPotionEffect(tur);
        return e == null ? -1 : e.getAmplifier() + 1;
    }

    private NamespacedKey isaret() { return new NamespacedKey(plugin, "efektler"); }

    // ───────── Giriş / çıkış ─────────

    @Test
    void girinceVerilirCikincaGider() {
        yuru(21.5);
        assertEquals(-1, seviye(HIZ));
        yuru(20.5);
        assertEquals(2, seviye(HIZ), "aynı anda verilmeli");
        bekle(1200);
        assertEquals(2, seviye(HIZ), "alanda kaldıkça bitmemeli");
        yuru(21.5);
        assertEquals(-1, seviye(HIZ), "aynı anda alınmalı");
        assertFalse(ali.getPersistentDataContainer().has(isaret(), PersistentDataType.STRING));
    }

    @Test
    void iptalEdilenHareketEfektVermez() {
        manager.kuralAyarla(spawn, com.alankontrol.models.AlanYetki.GIR, spawn
                .getKural(com.alankontrol.models.AlanYetki.GIR).durumIle(com.alankontrol.models.YetkiDurumu.IZINVERME));
        server.getPluginManager().callEvent(new PlayerMoveEvent(ali, yer(21.5), yer(20.5)));
        bekle(20);
        assertEquals(-1, seviye(HIZ));
    }

    @Test
    void isinlanmaVeDigerGecisler() {
        server.getPluginManager().callEvent(new PlayerTeleportEvent(ali, ali.getLocation(), yer(5)));
        ali.setLocation(yer(5));
        bekle(1);
        assertEquals(2, seviye(HIZ));
        ali.setLocation(yer(50)); // hiç olay tetiklemeyen geçiş
        bekle(10);
        assertEquals(-1, seviye(HIZ));
    }

    @Test
    void ayarDegisinceVeAlanSilinince() {
        yuru(5);
        manager.efektAyarla(spawn, "speed", 5);
        manager.efektAyarla(spawn, "night_vision", 1);
        bekle(10);
        assertEquals(5, seviye(HIZ));
        assertEquals(1, seviye(PotionEffectType.NIGHT_VISION));
        manager.efektAyarla(spawn, "speed", 1);
        bekle(10);
        assertEquals(1, seviye(HIZ), "seviye düşürülebilmeli");
        manager.alanSil(spawn);
        bekle(10);
        assertTrue(ali.getActivePotionEffects().isEmpty());
    }

    @Test
    void icIceAlanlardaOncelik() {
        Alan arsa = new Alan("arsa", "world", new Nokta(4, 0, 4), new Nokta(8, 100, 8));
        manager.alanOlustur(arsa);
        manager.efektAyarla(arsa, "speed", 1);
        yuru(5);
        assertEquals(2, seviye(HIZ), "eşit öncelikte yüksek seviye");
        manager.oncelikAyarla(arsa, 1);
        bekle(10);
        assertEquals(1, seviye(HIZ), "öncelikli alanın seviyesi");
        yuru(12);
        assertEquals(2, seviye(HIZ));
    }

    // ───────── Oyuncunun kendi iksirleri ─────────

    @Test
    void zayifIksirCikistaKalanSuresiyleGeriGelir() {
        ali.addPotionEffect(new PotionEffect(HIZ, 1000, 0));
        yuru(5);
        assertEquals(2, seviye(HIZ));
        bekle(300);
        yuru(50);
        assertEquals(1, seviye(HIZ));
        int kalan = ali.getPotionEffect(HIZ).getDuration();
        assertTrue(kalan > 650 && kalan <= 710, "kalan süre: " + kalan);
    }

    @Test
    void suresiDolanIksirGeriGelmez() {
        ali.addPotionEffect(new PotionEffect(HIZ, 100, 0));
        yuru(5);
        bekle(200);
        yuru(50);
        assertEquals(-1, seviye(HIZ));
    }

    @Test
    void gucluIksireDokunulmaz() {
        ali.addPotionEffect(new PotionEffect(HIZ, 600, 3));
        yuru(5);
        assertEquals(4, seviye(HIZ));
        yuru(50);
        assertEquals(4, seviye(HIZ));
        assertTrue(ali.getPotionEffect(HIZ).getDuration() <= 600);
    }

    @Test
    void alandaIcilenZayifIksirCikistaVerilir() {
        yuru(5);
        PotionEffect icilen = new PotionEffect(HIZ, 1000, 0);
        server.getPluginManager().callEvent(new EntityPotionEffectEvent(ali, ali.getPotionEffect(HIZ), icilen,
                EntityPotionEffectEvent.Cause.POTION_DRINK, EntityPotionEffectEvent.Action.CHANGED, false));
        yuru(50);
        assertEquals(1, seviye(HIZ));
    }

    @Test
    void alandaIcilenGucluIksirCikistaKalirBizimkiKalmaz() {
        yuru(5);
        ali.removePotionEffect(HIZ);
        ali.addPotionEffect(new PotionEffect(HIZ, 200, 3));
        yuru(50);
        assertEquals(4, seviye(HIZ));
        bekle(250);
        assertEquals(-1, seviye(HIZ), "süresiz efekt altta gizli kalmamalı");
    }

    @Test
    void sutIcinceGeriGelir() {
        yuru(5);
        PotionEffect eski = ali.getPotionEffect(HIZ);
        server.getPluginManager().callEvent(new EntityPotionEffectEvent(ali, eski, null,
                EntityPotionEffectEvent.Cause.MILK, EntityPotionEffectEvent.Action.CLEARED, true));
        ali.removePotionEffect(HIZ);
        bekle(10);
        assertEquals(2, seviye(HIZ));
    }

    /** 1.20.2+ emilim kalpleri bitince efekti kaldırır; sürekli yenilenirse oyuncu ölümsüz olurdu. */
    @Test
    void tukenenEfektAlanaTekrarGirinceVerilir() {
        yuru(5);
        PotionEffect eski = ali.getPotionEffect(HIZ);
        server.getPluginManager().callEvent(new EntityPotionEffectEvent(ali, eski, null,
                EntityPotionEffectEvent.Cause.EXPIRATION, EntityPotionEffectEvent.Action.REMOVED, true));
        ali.removePotionEffect(HIZ);
        bekle(40);
        assertEquals(-1, seviye(HIZ));
        yuru(50);
        yuru(5);
        assertEquals(2, seviye(HIZ));
    }

    // ───────── Oyundan çıkma, ölme, kapanma, çökme ─────────

    @Test
    void oyundanCikincaAlinir() {
        yuru(5);
        server.getPluginManager().callEvent(new PlayerQuitEvent(ali, "",
                PlayerQuitEvent.QuitReason.DISCONNECTED));
        assertEquals(-1, seviye(HIZ));
    }

    @Test
    void oluncegiderDogunca() {
        ali.addPotionEffect(new PotionEffect(HIZ, 5000, 0));
        yuru(5);
        ali.setHealth(0);
        assertEquals(-1, seviye(HIZ), "ölünce kendi iksiri de geri gelmez");
        ali.setLocation(yer(50));
        ali.respawn();
        ali.setLocation(yer(50));
        bekle(20);
        assertEquals(-1, seviye(HIZ));
        yuru(5);
        assertEquals(2, seviye(HIZ));
    }

    @Test
    void eklentiKapaninca() {
        yuru(5);
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(-1, seviye(HIZ));
    }

    @Test
    void cokmedenKalanEfektGiristeTemizlenir() {
        ali.addPotionEffect(new PotionEffect(HIZ, PotionEffect.INFINITE_DURATION, 1));
        ali.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 500, 0));
        ali.getPersistentDataContainer().set(isaret(), PersistentDataType.STRING, "speed:1,bozuk,strength:x");
        server.getPluginManager().callEvent(new PlayerJoinEvent(ali, ""));
        assertEquals(-1, seviye(HIZ));
        assertEquals(1, seviye(PotionEffectType.STRENGTH), "oyuncunun kendi iksiri durmalı");
        assertFalse(ali.getPersistentDataContainer().has(isaret(), PersistentDataType.STRING));
    }

    // ───────── Efekt listesi, kayıt, menü, komut ─────────

    @Test
    void tumEfektlerVerilipAlinabilir() {
        manager.efektleriTemizle(spawn);
        assertTrue(AlanEfekt.adlar().size() >= 30, AlanEfekt.adlar().toString());
        for (String ad : AlanEfekt.adlar()) manager.efektAyarla(spawn, ad, 1);
        yuru(5);
        for (String ad : AlanEfekt.adlar()) assertEquals(1, seviye(AlanEfekt.tur(ad)), ad);
        yuru(50);
        assertTrue(ali.getActivePotionEffects().isEmpty(), ali.getActivePotionEffects().toString());
    }

    @Test
    void efektAdlari() {
        assertEquals("slowness", AlanEfekt.normallestir("SLOW"));
        assertEquals("invisibility", AlanEfekt.normallestir("INVISIBILITY"), "Türkçe dilde ı olmamalı");
        assertEquals("speed", AlanEfekt.normallestir("minecraft:speed"));
        assertNotNull(AlanEfekt.tur("strength"));
        assertNotNull(AlanEfekt.tur("jump_boost"));
        assertNull(AlanEfekt.tur("instant_damage"));
        assertNull(AlanEfekt.tur("instant_health"));
        assertNull(AlanEfekt.tur("bad_omen"));
    }

    @Test
    void kaydedilipGeriOkunur() {
        manager.efektAyarla(spawn, "gelecek_surum_efekti", 3);
        yuru(5);
        plugin.reload();
        Alan yeni = manager.getAlan("spawn");
        assertFalse(yeni == spawn);
        assertEquals(Map.of("speed", 2, "gelecek_surum_efekti", 3), yeni.getEfektler());
        bekle(10);
        assertEquals(2, seviye(HIZ));
        yuru(50);
        assertEquals(-1, seviye(HIZ), "reload sonrasında da alınmalı");
    }

    @Test
    void menudenAyarlanir() {
        manager.efektleriTemizle(spawn);
        ali.setOp(true);
        new AlanMenu(plugin, ali, spawn).ac();
        bekle(1);
        assertEquals(Material.BREWING_STAND, ali.getOpenInventory().getItem(49).getType());
        ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 49);
        bekle(1);
        int slot = AlanEfekt.adlar().indexOf("speed");
        assertEquals(Material.SUGAR, ali.getOpenInventory().getItem(slot).getType());

        tikla(slot, ClickType.LEFT, 1);
        tikla(slot, ClickType.LEFT, 2);
        tikla(slot, ClickType.DOUBLE_CLICK, 2);
        tikla(slot, ClickType.SHIFT_LEFT, 7);
        tikla(slot, ClickType.RIGHT, 6);
        tikla(slot, ClickType.SHIFT_RIGHT, 0);
        tikla(slot, ClickType.RIGHT, 0);
        for (int i = 0; i < 25; i++) ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.SHIFT_LEFT, slot);
        assertEquals(100, spawn.getEfektSeviyesi("speed"));
        tikla(51, ClickType.LEFT, 100);
        tikla(51, ClickType.SHIFT_LEFT, 0);

        ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 45); // geri
        bekle(1);
        assertEquals(Material.BREWING_STAND, ali.getOpenInventory().getItem(49).getType());
    }

    private void tikla(int slot, ClickType tur, int beklenen) {
        assertTrue(ali.simulateInventoryClick(ali.getOpenInventory(), tur, slot).isCancelled());
        assertEquals(beklenen, spawn.getEfektSeviyesi("speed"), tur.name());
    }

    @Test
    void komutla() {
        konsol("alan efekt spawn ekle STRENGTH 3");
        assertEquals(3, spawn.getEfektSeviyesi("strength"));
        konsol("alan efekt spawn ekle INCREASE_DAMAGE");
        assertEquals(1, spawn.getEfektSeviyesi("strength"));
        for (String kotu : new String[]{"0", "-1", "101", "abc", "99999999999"}) {
            konsol("alan efekt spawn ekle strength " + kotu);
            assertEquals(1, spawn.getEfektSeviyesi("strength"), kotu);
        }
        konsol("alan efekt spawn ekle yokboyle");
        konsol("alan efekt spawn ekle instant_damage");
        konsol("alan efekt spawn");
        konsol("alan efekt");
        konsol("alan bilgi spawn");
        assertEquals(2, spawn.getEfektler().size());
        konsol("alan efekt spawn sil strength");
        assertEquals(Map.of("speed", 2), spawn.getEfektler());
        konsol("alan efekt spawn temizle");
        assertTrue(spawn.getEfektler().isEmpty());

        ali.setOp(true);
        assertTrue(server.getCommandTabComplete(ali, "alan efekt spawn ekle sp").contains("speed"));
        ali.setOp(false);
        ali.performCommand("alan efekt spawn ekle speed 5");
        assertTrue(spawn.getEfektler().isEmpty(), "yetkisiz oyuncu ayarlayamaz");
    }

    private void konsol(String komut) { server.dispatchCommand(server.getConsoleSender(), komut); }

    // ───────── Klasörü silmeden güncelleme ─────────

    @Test
    void eskiKlasorleGuncelleme() throws Exception {
        plugin.reload(); // bekleyen kaydı yazar
        Path klasor = plugin.getDataFolder().toPath();
        String eski;
        try (var in = getClass().getResourceAsStream("/config-3.0.0.yml")) {
            eski = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        eski = eski.replace("prefix: '&8[&bAlanKontrol&8] &r'", "prefix: '&4[Benim] ' # özel yorum")
                .replace("cache-suresi: 40", "cache-suresi: 77");
        Files.writeString(klasor.resolve("config.yml"), eski);
        Files.writeString(klasor.resolve("alanlar.yml"), """
                alanlar:
                  Eski:
                    pos1: {world: world, x: 0, y: 0, z: 0}
                    pos2: {world: world, x: 5, y: 100, z: 5}
                    oncelik: 4
                    yetkiler:
                      kir: izinverme
                """);

        plugin.reload();

        String yeni = Files.readString(klasor.resolve("config.yml"));
        assertTrue(yeni.contains("# özel yorum"));
        assertEquals(77, plugin.getConfig().getInt("ayarlar.cache-suresi"));
        assertEquals(eski, Files.readString(klasor.resolve("config.yedek.yml")));
        Alan alan = manager.getAlan("eski");
        assertEquals(4, alan.getOncelik());
        assertTrue(alan.getEfektler().isEmpty());

        ali.setOp(true);
        while (ali.nextMessage() != null) { /* öncekileri at */ }
        ali.performCommand("alan efekt eski ekle speed 2");
        String mesaj = ali.nextMessage();
        assertTrue(mesaj != null && mesaj.contains("[Benim]") && mesaj.contains("Hız"), mesaj);

        plugin.reload();
        assertEquals(yeni, Files.readString(klasor.resolve("config.yml")), "ikinci kez değişmemeli");
        assertEquals(2, manager.getAlan("eski").getEfektSeviyesi("speed"));
    }
}
