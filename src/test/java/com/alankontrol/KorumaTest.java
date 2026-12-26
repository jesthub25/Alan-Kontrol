package com.alankontrol;

import com.alankontrol.gui.AlanMenu;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.Alan.Nokta;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.BlokEsleme;
import com.alankontrol.models.BlokKategori;
import com.alankontrol.models.YetkiDurumu;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Eklentiyi sahte sunucuda yükleyip gerçek olaylarla dener. */
class KorumaTest {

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
        ali.setOp(false);
        spawn = new Alan("Spawn", "world", new Nokta(0, 0, 0), new Nokta(20, 100, 20));
        manager.alanOlustur(spawn);
    }

    @AfterEach
    void bitir() {
        MockBukkit.unmock();
        Locale.setDefault(eskiDil);
    }

    // ───────── Yardımcılar ─────────

    private boolean engellendi(Event e) {
        server.getPluginManager().callEvent(e);
        return ((Cancellable) e).isCancelled();
    }

    private boolean kirma(Player p, int x, Material m) {
        Block b = world.getBlockAt(x, 50, 5);
        b.setType(m);
        return engellendi(new BlockBreakEvent(b, p));
    }

    private boolean koyma(Player p, int x, Material m) {
        Block b = world.getBlockAt(x, 50, 5);
        b.setType(m);
        return engellendi(new BlockPlaceEvent(b, b.getState(), b.getRelative(BlockFace.DOWN),
                new ItemStack(BlokEsleme.kanonik(m)), p, true, EquipmentSlot.HAND));
    }

    private Location yer(double x) { return new Location(world, x, 50, 5); }

    private boolean yurume(Player p, double from, double to) {
        return engellendi(new PlayerMoveEvent(p, yer(from), yer(to)));
    }

    private void kural(AlanYetki y, YetkiDurumu d) {
        manager.kuralAyarla(spawn, y, spawn.getKural(y).durumIle(d));
    }

    private void rolVer(Player p, String rol) {
        p.addAttachment(plugin, "group." + rol, true);
    }

    // ───────── Blok kuralları ─────────

    @Test
    void yeniAlanUyeOlmayanaKapali() {
        assertTrue(kirma(ali, 5, Material.STONE));
        assertTrue(koyma(ali, 5, Material.STONE));
        assertFalse(kirma(ali, 21, Material.STONE), "alan dışı serbest");
        assertTrue(kirma(ali, 20, Material.STONE), "sınır bloğu alana dahil");
    }

    @Test
    void sadeceTahtaSerbest() {
        ali.performCommand("alan blok Spawn kirkoy ekle #tahta");
        assertTrue(kirma(ali, 5, Material.OAK_PLANKS), "yetkisiz oyuncu kural değiştiremez");

        server.dispatchCommand(server.getConsoleSender(), "alan blok spawn kirkoy ekle #tahta");
        for (Material tahta : BlokKategori.TAHTA.getBloklar()) {
            assertFalse(kirma(ali, 5, tahta), tahta.name());
            assertFalse(koyma(ali, 5, tahta), tahta.name());
        }
        assertTrue(BlokKategori.TAHTA.getBloklar().size() >= 8);
        assertTrue(kirma(ali, 5, Material.STONE));
        assertTrue(koyma(ali, 5, Material.OAK_LOG));
    }

    @Test
    void duvarMesalesiMesaleSayilir() {
        manager.kuralAyarla(spawn, AlanYetki.KOY, spawn.getKural(AlanYetki.KOY).blokEkle(Set.of(Material.TORCH)));
        assertFalse(koyma(ali, 5, Material.WALL_TORCH));
        assertTrue(koyma(ali, 5, Material.SOUL_WALL_TORCH));
        assertEquals(Material.COBBLESTONE_WALL, BlokEsleme.kanonik(Material.COBBLESTONE_WALL));
        assertEquals(Material.OAK_HANGING_SIGN, BlokEsleme.kanonik(Material.OAK_WALL_HANGING_SIGN));
    }

    /** v2 hatası: etkileşim kapalıyken sol tık da iptal ediliyor, hiçbir blok kırılamıyordu. */
    @Test
    void etkilesimYasagiKirmayiVeKoymayiEngellemez() {
        Block tas = world.getBlockAt(5, 50, 5);
        tas.setType(Material.STONE);
        for (Action a : new Action[]{Action.LEFT_CLICK_BLOCK, Action.RIGHT_CLICK_BLOCK}) {
            PlayerInteractEvent e = new PlayerInteractEvent(ali, a, new ItemStack(Material.OAK_PLANKS), tas, BlockFace.UP);
            server.getPluginManager().callEvent(e);
            assertFalse(e.useInteractedBlock() == Event.Result.DENY, a.name());
        }
        Block sandik = world.getBlockAt(6, 50, 5);
        sandik.setType(Material.CHEST);
        PlayerInteractEvent e = new PlayerInteractEvent(ali, Action.RIGHT_CLICK_BLOCK, null, sandik, BlockFace.UP);
        server.getPluginManager().callEvent(e);
        assertEquals(Event.Result.DENY, e.useInteractedBlock());
    }

    // ───────── Giriş / çıkış, roller, üyeler ─────────

    @Test
    void sadeceVipGirebilir() {
        manager.kuralAyarla(spawn, AlanYetki.GIR, spawn.getKural(AlanYetki.GIR).rolEkle("VIP"));
        assertTrue(yurume(ali, -0.5, 0.5));
        assertFalse(yurume(ali, 5, 6.5), "içerideki hareket serbest");
        assertFalse(yurume(ali, 0.5, -0.5), "çıkış serbest");
        assertTrue(engellendi(new PlayerTeleportEvent(ali, yer(-50), yer(5),
                PlayerTeleportEvent.TeleportCause.ENDER_PEARL)), "ender incisi ile giriş");

        rolVer(ali, "vip");
        assertFalse(yurume(ali, -0.5, 0.5));
        assertTrue(kirma(ali, 5, Material.STONE), "giriş rolü kırma izni vermez");
    }

    @Test
    void cikisYasagi() {
        kural(AlanYetki.CIK, YetkiDurumu.IZINVERME);
        assertTrue(yurume(ali, 20.5, 21.5));
        assertFalse(yurume(ali, 21.5, 20.5));
    }

    @Test
    void uyelikRolVeYetkiIle() {
        assertTrue(kirma(ali, 5, Material.STONE));
        manager.uyeEkle(spawn, ali.getUniqueId());
        assertFalse(kirma(ali, 5, Material.STONE));
        manager.uyeSil(spawn, ali.getUniqueId());
        assertTrue(kirma(ali, 5, Material.STONE));

        manager.uyeRolEkle(spawn, "mimar");
        rolVer(ali, "mimar");
        assertFalse(kirma(ali, 5, Material.STONE));

        PlayerMock veli = server.addPlayer("Veli");
        assertTrue(kirma(veli, 5, Material.STONE));
        veli.addAttachment(plugin, "alankontrol.uye.spawn", true);
        assertFalse(kirma(veli, 5, Material.STONE));
    }

    @Test
    void opMuafVeBypassKapatilabilir() {
        ali.setOp(true);
        assertFalse(kirma(ali, 5, Material.STONE));
        ali.performCommand("alan bypass");
        assertTrue(kirma(ali, 5, Material.STONE));
        manager.kuralAyarla(spawn, AlanYetki.KIR, spawn.getKural(AlanYetki.KIR).rolEkle("vip"));
        assertTrue(kirma(ali, 5, Material.STONE), "OP'un her yetkiye sahip olması rol sayılmaz");
        ali.performCommand("alan bypass");
        assertFalse(kirma(ali, 5, Material.STONE));
    }

    // ───────── Öncelik ve global varsayılan ─────────

    @Test
    void yuksekOncelikKararVerir() {
        Alan arsa = new Alan("arsa", "world", new Nokta(4, 0, 4), new Nokta(8, 100, 8));
        manager.alanOlustur(arsa);
        manager.kuralAyarla(arsa, AlanYetki.KIR, arsa.getKural(AlanYetki.KIR).durumIle(YetkiDurumu.IZINVER));
        assertTrue(kirma(ali, 5, Material.STONE), "eşit öncelikte ret kazanır");
        manager.oncelikAyarla(arsa, 1);
        assertFalse(kirma(ali, 5, Material.STONE));
        assertTrue(kirma(ali, 10, Material.STONE), "arsa dışı hâlâ korumalı");
    }

    @Test
    void globalVarsayilanBosAlanaUygulanir() {
        kural(AlanYetki.KIR, YetkiDurumu.BOS);
        assertFalse(kirma(ali, 5, Material.STONE));
        plugin.getConfig().set("ayarlar.varsayilan-yetkiler.kir", "izinverme");
        plugin.saveConfig();
        plugin.reload();
        assertTrue(kirma(ali, 5, Material.STONE));
        assertFalse(kirma(ali, 30, Material.STONE));
    }

    // ───────── Çevre, komut ─────────

    @Test
    void suDisaridanGiremezIceridenAkar() {
        Block dis = world.getBlockAt(21, 50, 5), sinir = world.getBlockAt(20, 50, 5), ic = world.getBlockAt(19, 50, 5);
        assertTrue(engellendi(new BlockFromToEvent(dis, sinir)));
        assertFalse(engellendi(new BlockFromToEvent(sinir, dis)));
        assertFalse(engellendi(new BlockFromToEvent(sinir, ic)));
    }

    @Test
    void pistonVePatlama() {
        Block piston = world.getBlockAt(22, 50, 5), tas = world.getBlockAt(21, 50, 5);
        assertTrue(engellendi(new BlockPistonExtendEvent(piston, List.of(tas), BlockFace.WEST)), "içeri itiyor");
        assertFalse(engellendi(new BlockPistonExtendEvent(piston, List.of(tas), BlockFace.EAST)));

        List<Block> kirilacak = new ArrayList<>(List.of(world.getBlockAt(20, 50, 5), tas));
        server.getPluginManager().callEvent(new BlockExplodeEvent(piston, piston.getState(), kirilacak, 1f,
                ExplosionResult.DESTROY));
        assertEquals(List.of(tas), kirilacak, "yalnızca alandaki blok korunmalı");
    }

    @Test
    void okIleSaldiriDaEngellenir() {
        kural(AlanYetki.HASAR, YetkiDurumu.IZINVERME);
        ali.setLocation(yer(50));
        Zombie zombi = world.spawn(yer(5), Zombie.class);
        Arrow ok = world.spawn(yer(5), Arrow.class);
        assertFalse(engellendi(hasar(ok, zombi)), "sahipsiz ok");
        ok.setShooter(ali);
        assertTrue(engellendi(hasar(ok, zombi)));
        zombi.teleport(yer(40));
        assertFalse(engellendi(hasar(ok, zombi)), "ikisi de alan dışında");
    }

    @SuppressWarnings({"deprecation", "removal"})
    private static EntityDamageByEntityEvent hasar(Entity kaynak, Entity hedef) {
        return new EntityDamageByEntityEvent(kaynak, hedef, EntityDamageEvent.DamageCause.PROJECTILE, 1.0);
    }

    @Test
    void aracIleGirilemez() {
        kural(AlanYetki.GIR, YetkiDurumu.IZINVERME);
        Minecart vagon = world.spawn(yer(0.5), Minecart.class);
        vagon.addPassenger(ali);
        server.getPluginManager().callEvent(new VehicleMoveEvent(vagon, yer(-0.5), yer(0.5)));
        server.getScheduler().performOneTick();
        assertTrue(vagon.getPassengers().isEmpty());
        assertEquals(-0.5, vagon.getLocation().getX());
        assertEquals(-0.5, ali.getLocation().getX());
    }

    @Test
    void komutYasagindaGirisKomutuSerbest() {
        kural(AlanYetki.KOMUT, YetkiDurumu.IZINVERME);
        ali.setLocation(yer(5));
        assertTrue(engellendi(new PlayerCommandPreprocessEvent(ali, "/fly")));
        assertFalse(engellendi(new PlayerCommandPreprocessEvent(ali, "/LOGIN sifre")));
        ali.setLocation(yer(50));
        assertFalse(engellendi(new PlayerCommandPreprocessEvent(ali, "/fly")));
    }

    // ───────── Kayıt ─────────

    @Test
    void ayarlarDosyayaYazilipGeriOkunur() {
        Alan yuklenmemis = new Alan("Uzak", "henuz_yuklenmemis_dunya", new Nokta(1, 2, 3), new Nokta(4, 5, 6));
        manager.alanOlustur(yuklenmemis);
        manager.kuralAyarla(spawn, AlanYetki.KIR, spawn.getKural(AlanYetki.KIR)
                .blokEkle(Set.of(Material.OAK_PLANKS)).rolEkle("mod"));
        manager.uyeEkle(spawn, ali.getUniqueId());
        manager.uyeRolEkle(spawn, "mimar");
        manager.oncelikAyarla(spawn, 7);

        plugin.reload();

        Alan yeni = manager.getAlan("SPAWN");
        assertNotNull(yeni);
        assertFalse(yeni == spawn, "gerçekten diskten okunmalı");
        assertEquals(new Nokta(20, 100, 20), yeni.getPos2());
        assertEquals(7, yeni.getOncelik());
        assertEquals(Set.of(Material.OAK_PLANKS), yeni.getKural(AlanYetki.KIR).getBloklar());
        assertEquals(Set.of("mod"), yeni.getKural(AlanYetki.KIR).getRoller());
        assertEquals(Set.of(ali.getUniqueId()), yeni.getUyeler());
        assertEquals(Set.of("mimar"), yeni.getUyeRolleri());
        assertNotNull(manager.getAlan("uzak"), "dünyası yüklü olmayan alan kaybolmamalı");
    }

    @Test
    void ertelenmisKayitDiskeUlasir() throws Exception {
        Path dosya = plugin.getDataFolder().toPath().resolve("alanlar.yml");
        assertFalse(Files.exists(dosya));
        server.getScheduler().performTicks(25);
        server.getScheduler().waitAsyncTasksFinished();
        assertTrue(Files.readString(dosya).contains("Spawn"));
    }

    @Test
    void bozukDosyaKorumayiDusurmez() throws Exception {
        plugin.reload();
        Path dosya = plugin.getDataFolder().toPath().resolve("alanlar.yml");
        Files.writeString(dosya, "alanlar: [bozuk\n  : :");
        plugin.reload();
        assertEquals(1, manager.getAlanSayisi());
        assertTrue(kirma(ali, 5, Material.STONE));
        try (var dosyalar = Files.list(dosya.getParent())) {
            assertTrue(dosyalar.anyMatch(f -> f.getFileName().toString().startsWith("alanlar.bozuk-")));
        }
    }

    @Test
    void v2AlanlariTasinir() throws Exception {
        plugin.getConfig().set("alanlar.Eski.pos1.world", "world");
        for (String k : new String[]{"x", "y", "z"}) {
            plugin.getConfig().set("alanlar.Eski.pos1." + k, 100.0);
            plugin.getConfig().set("alanlar.Eski.pos2." + k, 110.0);
        }
        plugin.getConfig().set("alanlar.Eski.yetkiler.kir", "izinverme");
        plugin.saveConfig();
        plugin.reload(); // bekleyen kaydı yazar
        Files.delete(plugin.getDataFolder().toPath().resolve("alanlar.yml"));
        plugin.reload();

        Alan eski = manager.getAlan("eski");
        assertNotNull(eski);
        assertEquals(YetkiDurumu.IZINVERME, eski.getKural(AlanYetki.KIR).getDurum());
        assertEquals(YetkiDurumu.BOS, eski.getKural(AlanYetki.KOY).getDurum(), "eski alana yeni şablon uygulanmamalı");
    }

    // ───────── GUI, komut, sayaç ─────────

    @Test
    void guiIleTahtaEklenir() {
        ali.setOp(true);
        new AlanMenu(plugin, ali, spawn).ac();
        server.getScheduler().performOneTick();
        ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.SHIFT_LEFT, 14); // Blok Kırma → bloklar
        server.getScheduler().performOneTick();

        // 54. ham slot gerçek sunucuda envanterin 9. slotudur, MockBukkit ise 0. slotu okur
        ali.getInventory().setItem(9, new ItemStack(Material.OAK_PLANKS, 5));
        ali.getInventory().setItem(0, new ItemStack(Material.OAK_PLANKS, 5));
        assertTrue(ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 54).isCancelled());
        assertEquals(Set.of(Material.OAK_PLANKS), spawn.getKural(AlanYetki.KIR).getBloklar());
        assertEquals(5, ali.getInventory().getItem(9).getAmount(), "eşya harcanmamalı");

        ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 50); // Koyma için de ekle
        assertEquals(Set.of(Material.OAK_PLANKS), spawn.getKural(AlanYetki.KOY).getBloklar());

        ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 0); // listeden çıkar
        assertTrue(spawn.getKural(AlanYetki.KIR).getBloklar().isEmpty());
        assertEquals(YetkiDurumu.IZINVERME, spawn.getKural(AlanYetki.KIR).getDurum());
    }

    @Test
    void guiDurumDongusuListeyiSilmez() {
        ali.setOp(true);
        manager.kuralAyarla(spawn, AlanYetki.KIR, spawn.getKural(AlanYetki.KIR).blokEkle(Set.of(Material.STONE)));
        new AlanMenu(plugin, ali, spawn).ac();
        server.getScheduler().performOneTick();
        for (int i = 0; i < 4; i++) ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 14);
        assertEquals(Set.of(Material.STONE), spawn.getKural(AlanYetki.KIR).getBloklar());
        assertEquals(YetkiDurumu.IZINVERME, spawn.getKural(AlanYetki.KIR).getDurum());
    }

    @Test
    void silinenAlaninAcikMenusuIslemYapmaz() {
        ali.setOp(true);
        new AlanMenu(plugin, ali, spawn).ac();
        server.getScheduler().performOneTick();
        manager.alanSil(spawn);
        assertTrue(ali.simulateInventoryClick(ali.getOpenInventory(), ClickType.LEFT, 14).isCancelled());
        assertNull(manager.getAlan("spawn"));
        assertFalse(kirma(ali, 5, Material.STONE));
    }

    /** Türkçe dilde "LISTE".toLowerCase() → "lıste" olur; komutlar bundan etkilenmemeli. */
    @Test
    void turkceDildeBuyukHarfliKomut() {
        server.dispatchCommand(server.getConsoleSender(), "alan ONCELIK SPAWN 3");
        assertEquals(3, spawn.getOncelik());
    }

    @Test
    void oyuncuSayisi() {
        plugin.getConfig().set("ayarlar.cache-suresi", 0);
        plugin.saveConfig();
        plugin.reload();
        ali.setLocation(yer(20.9));
        assertEquals(1, manager.getOyuncuSayisi("spawn"), "sınır bloğunun üstündeki oyuncu sayılmalı");
        ali.setLocation(yer(21.1));
        assertEquals(0, manager.getOyuncuSayisi("spawn"));
        assertEquals(0, manager.getOyuncuSayisi("yok"));
    }
}
