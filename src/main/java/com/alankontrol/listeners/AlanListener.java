package com.alankontrol.listeners;

import com.alankontrol.AlanKontrol;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.BlokEsleme;
import com.alankontrol.util.Mesajlar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Oyuncu kaynaklı tüm koruma olayları.
 *
 * Her kontrol önce {@link AlanManager#aktif} ile elenir; hiçbir alan o yetkiyi
 * kısıtlamıyorsa olay bir dizi okumasıyla biter.
 */
public final class AlanListener implements Listener {

    private final AlanKontrol plugin;
    private final AlanManager manager;
    private final Mesajlar mesajlar;

    /** Eklentinin kendi yaptığı ışınlamalar kontrol edilmez (olaylar ana thread'de, eşzamanlı). */
    private boolean kendiIsinlamamiz;

    public AlanListener(AlanKontrol plugin) {
        this.plugin = plugin;
        this.manager = plugin.getAlanManager();
        this.mesajlar = plugin.getMesajlar();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        mesajlar.oyuncuAyrildi(event.getPlayer().getUniqueId());
        manager.oyuncuAyrildi(event.getPlayer().getUniqueId());
    }

    // ═══════════════════════════════════════════════════════
    //  Giriş / Çıkış
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!sinirKuraliVar()) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || ayniBlok(from, to)) return;

        Player player = event.getPlayer();
        Alan giris = manager.sinirEngeli(player, from, to, AlanYetki.GIR);
        if (giris != null) {
            event.setCancelled(true); // sunucu oyuncuyu from'a kendisi geri alır
            if (player.isGliding()) {
                Bukkit.getScheduler().runTask(plugin, () -> elytrayiSok(player, giris));
            }
            engelMesaji(player, AlanYetki.GIR, giris);
            return;
        }
        Alan cikis = manager.sinirEngeli(player, to, from, AlanYetki.CIK);
        if (cikis != null) {
            event.setCancelled(true);
            engelMesaji(player, AlanYetki.CIK, cikis);
        }
    }

    /** Ender incisi, chorus, /tp, /home vb. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        isinlanmaKontrol(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        isinlanmaKontrol(event);
    }

    private void isinlanmaKontrol(PlayerTeleportEvent event) {
        if (kendiIsinlamamiz || event.getTo() == null || !sinirKuraliVar()) return;
        if (!plugin.getConfig().getBoolean("ayarlar.isinlanma-kontrol", true)) return;
        if (sinirGecisiEngelle(event.getPlayer(), event.getFrom(), event.getTo())) event.setCancelled(true);
    }

    /** Tekne, vagon vb. ile giriş: VehicleMoveEvent iptal edilemez, bu yüzden indirip geri alınır. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (!sinirKuraliVar() || ayniBlok(event.getFrom(), event.getTo())) return;
        Vehicle arac = event.getVehicle();
        List<Entity> yolcular = arac.getPassengers();
        if (yolcular.isEmpty()) return;

        for (Entity yolcu : yolcular) {
            if (!(yolcu instanceof Player)) continue;
            Player player = (Player) yolcu;
            if (!sinirGecisiEngelle(player, event.getFrom(), event.getTo())) continue;

            Location geri = event.getFrom().clone();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!arac.isValid()) return;
                arac.eject();
                arac.setVelocity(arac.getVelocity().zero());
                arac.teleport(geri);
                if (!player.isOnline()) return;
                Location hedef = geri.clone();
                hedef.setYaw(player.getLocation().getYaw());
                hedef.setPitch(player.getLocation().getPitch());
                kendiIsinlamamiz = true;
                try {
                    player.teleport(hedef);
                } finally {
                    kendiIsinlamamiz = false;
                }
            });
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (!(event.getEntered() instanceof Player) || !sinirKuraliVar()) return;
        Player player = (Player) event.getEntered();
        if (sinirGecisiEngelle(player, player.getLocation(), event.getVehicle().getLocation())) {
            event.setCancelled(true);
        }
    }

    /** Girişi yasak alanın içinde elytra açılamaz. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleGlide(EntityToggleGlideEvent event) {
        if (!event.isGliding() || !(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();
        if (engelle(player, player.getLocation(), AlanYetki.GIR)) event.setCancelled(true);
    }

    private boolean sinirKuraliVar() {
        return manager.aktif(AlanYetki.GIR) || manager.aktif(AlanYetki.CIK);
    }

    private boolean sinirGecisiEngelle(Player player, Location from, Location to) {
        AlanYetki yetki = AlanYetki.GIR;
        Alan alan = manager.sinirEngeli(player, from, to, yetki);
        if (alan == null) {
            yetki = AlanYetki.CIK;
            alan = manager.sinirEngeli(player, to, from, yetki);
        }
        if (alan == null) return false;
        engelMesaji(player, yetki, alan);
        return true;
    }

    private static boolean ayniBlok(Location a, Location b) {
        return a.getBlockX() == b.getBlockX()
                && a.getBlockZ() == b.getBlockZ()
                && a.getBlockY() == b.getBlockY();
    }

    /** Elytra'yı envantere alır; yer yoksa oyuncunun önüne bırakır. */
    private void elytrayiSok(Player player, Alan alan) {
        if (!player.isOnline()) return;
        player.setGliding(false);

        PlayerInventory inv = player.getInventory();
        ItemStack elytra = inv.getChestplate();
        if (elytra == null || elytra.getType() != Material.ELYTRA) return;

        inv.setChestplate(null);
        Map<Integer, ItemStack> sigmayan = inv.addItem(elytra);
        for (ItemStack kalan : sigmayan.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), kalan);
        }
        mesajlar.gonder(player, sigmayan.isEmpty() ? "elytra-sokudu" : "elytra-sokudu-dolu",
                "alan", alan.getIsim());
    }

    // ═══════════════════════════════════════════════════════
    //  Blok kırma / koyma
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block b = event.getBlock();
        if (engelle(event.getPlayer(), b, AlanYetki.KIR, b.getType())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!manager.aktif(AlanYetki.KOY)) return;
        Player player = event.getPlayer();
        Block b = event.getBlockPlaced();
        if (engelle(player, b, AlanYetki.KOY, b.getType())) {
            event.setCancelled(true);
            return;
        }
        // Yatak, kapı gibi iki blokluk yapıların diğer yarısı alana taşabilir
        if (event instanceof BlockMultiPlaceEvent) {
            for (BlockState s : ((BlockMultiPlaceEvent) event).getReplacedBlockStates()) {
                if (engelle(player, s.getBlock(), AlanYetki.KOY, b.getType())) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Material kova = event.getBucket();
        // Balık/aksolotl kovaları da su döker
        if (kova != Material.LAVA_BUCKET && !kova.name().equals("POWDER_SNOW_BUCKET")) kova = Material.WATER_BUCKET;
        if (engelle(event.getPlayer(), event.getBlock(), AlanYetki.KOY, kova)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Material tur = event.getBlock().getType();
        // Lav ve toz kar dışındaki her şey (suyla dolu bloklar dahil) su sayılır
        if (tur != Material.LAVA && !tur.name().equals("POWDER_SNOW")) tur = Material.WATER;
        if (engelle(event.getPlayer(), event.getBlock(), AlanYetki.KIR, tur)) event.setCancelled(true);
    }

    /** Kemik tozu */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        if (event.getPlayer() == null) return;
        Block b = event.getBlock();
        if (engelle(event.getPlayer(), b, AlanYetki.KOY, b.getType())) event.setCancelled(true);
    }

    /** Zırh askısı, vagon, tekne, end kristali */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPlace(EntityPlaceEvent event) {
        if (event.getPlayer() == null) return;
        if (engelle(event.getPlayer(), event.getEntity().getLocation(), AlanYetki.KOY, BlokEsleme.varlikEsyasi(event.getEntity()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        if (event.getPlayer() == null) return;
        if (engelle(event.getPlayer(), event.getEntity().getLocation(), AlanYetki.KOY, BlokEsleme.varlikEsyasi(event.getEntity()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        Player player = sorumluOyuncu(event.getRemover());
        if (player != null
                && engelle(player, event.getEntity().getLocation(), AlanYetki.KIR, BlokEsleme.varlikEsyasi(event.getEntity()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleDamage(VehicleDamageEvent event) {
        Player player = sorumluOyuncu(event.getAttacker());
        if (player != null
                && engelle(player, event.getVehicle().getLocation(), AlanYetki.KIR, BlokEsleme.varlikEsyasi(event.getVehicle()))) {
            event.setCancelled(true);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Etkileşim
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block b = event.getClickedBlock();
        // Sol tık kırmadır, BlockBreakEvent'te denetlenir. Burada iptal edilirse izinli blok da kırılamaz.
        if (b == null || event.getAction() == Action.LEFT_CLICK_BLOCK) return;
        Player player = event.getPlayer();

        if (event.getAction() == Action.PHYSICAL) {
            Material tur = b.getType();
            boolean ezme = tur == Material.FARMLAND || tur == Material.TURTLE_EGG;
            if (engelle(player, b, ezme ? AlanYetki.KIR : AlanYetki.INTERACT, tur)) event.setCancelled(true);
            return;
        }

        if (!manager.aktif(AlanYetki.INTERACT)) return;
        Material tur = b.getType();
        if (!BlokEsleme.etkilesimli(tur)) return;
        // Eğilip elinde eşyayla tıklayan oyuncu bloğu kullanmaz, üzerine blok koyar (KOY denetler)
        if (player.isSneaking() && eliDolu(player)) return;
        if (engelle(player, b, AlanYetki.INTERACT, tur)) event.setUseInteractedBlock(Event.Result.DENY);
    }

    private static boolean eliDolu(Player player) {
        PlayerInventory inv = player.getInventory();
        return !inv.getItemInMainHand().getType().isAir() || !inv.getItemInOffHand().getType().isAir();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (!manager.aktif(AlanYetki.INTERACT)) return;
        Entity hedef = event.getRightClicked();
        // Oyunculara ve NPC'lere (Citizens vb.) tıklamak serbest: takas, menü, market...
        if (hedef instanceof Player || hedef.hasMetadata("NPC")) return;
        if (engelle(event.getPlayer(), hedef.getLocation(), AlanYetki.INTERACT, BlokEsleme.varlikEsyasi(hedef))) {
            event.setCancelled(true);
        }
    }

    /** Zırh askısı PlayerInteractEntityEvent'e düşmez. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        if (engelle(event.getPlayer(), event.getRightClicked().getLocation(),
                AlanYetki.INTERACT, Material.ARMOR_STAND)) {
            event.setCancelled(true);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Hasar
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Entity hedef = event.getEntity();
        boolean esyaMi = hedef instanceof Hanging || hedef instanceof ArmorStand || hedef instanceof EnderCrystal;
        if (!manager.aktif(esyaMi ? AlanYetki.KIR : AlanYetki.HASAR)) return;

        Player saldiran = sorumluOyuncu(event.getDamager());

        // Çerçeve, tablo, zırh askısı: savaş değil, yapı kırmadır
        if (esyaMi) {
            if (saldiran != null && engelle(saldiran, hedef.getLocation(), AlanYetki.KIR, BlokEsleme.varlikEsyasi(hedef))) {
                event.setCancelled(true);
            }
            return;
        }

        Player kurban = hedef instanceof Player ? (Player) hedef : null;
        if (saldiran == null && kurban == null) return;

        Location konum = hedef.getLocation();
        if (saldiran != null) {
            // Güvenli alanın içinden dışarıya ok atılmasın diye saldıranın konumu da denetlenir
            if (engelle(saldiran, konum, AlanYetki.HASAR)
                    || engelle(saldiran, saldiran.getLocation(), AlanYetki.HASAR)) {
                event.setCancelled(true);
                return;
            }
        }
        if (kurban != null) {
            Alan alan = manager.engelleyen(kurban, konum, AlanYetki.HASAR, null);
            if (alan != null) {
                event.setCancelled(true);
                if (saldiran != null) engelMesaji(saldiran, AlanYetki.HASAR, alan);
            }
        }
    }

    /** Ok, iksir bulutu, TNT ve evcil hayvanların arkasındaki oyuncu; yoksa null. */
    private static Player sorumluOyuncu(Entity kaynak) {
        Object sahip = kaynak;
        if (kaynak instanceof Projectile)           sahip = ((Projectile) kaynak).getShooter();
        else if (kaynak instanceof TNTPrimed)       sahip = ((TNTPrimed) kaynak).getSource();
        else if (kaynak instanceof AreaEffectCloud) sahip = ((AreaEffectCloud) kaynak).getSource();
        else if (kaynak instanceof Tameable)        sahip = ((Tameable) kaynak).getOwner();
        return sahip instanceof Player ? (Player) sahip : null;
    }

    // ═══════════════════════════════════════════════════════
    //  Eşya / Komut
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemDrop(PlayerDropItemEvent event) {
        if (engelle(event.getPlayer(), event.getPlayer().getLocation(), AlanYetki.ITEM)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!manager.aktif(AlanYetki.ITEM) || !(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();
        // Mesaj yok: eşyanın üstünde duran oyuncuda her tick tetiklenir
        if (manager.engelleyen(player, player.getLocation(), AlanYetki.ITEM, null) != null) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!manager.aktif(AlanYetki.KOMUT)) return;
        String komut = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        if (plugin.getConfig().getStringList("ayarlar.izinli-komutlar").contains(komut)) return;
        if (engelle(event.getPlayer(), event.getPlayer().getLocation(), AlanYetki.KOMUT)) event.setCancelled(true);
    }


    // ═══════════════════════════════════════════════════════
    //  Yardımcılar
    // ═══════════════════════════════════════════════════════

    private boolean engelle(Player player, Block blok, AlanYetki yetki, Material tur) {
        Alan alan = manager.engelleyen(player, blok, yetki, tur);
        if (alan == null) return false;
        engelMesaji(player, yetki, alan);
        return true;
    }

    private boolean engelle(Player player, Location konum, AlanYetki yetki, Material tur) {
        Alan alan = manager.engelleyen(player, konum, yetki, tur);
        if (alan == null) return false;
        engelMesaji(player, yetki, alan);
        return true;
    }

    private boolean engelle(Player player, Location konum, AlanYetki yetki) {
        return engelle(player, konum, yetki, null);
    }

    private void engelMesaji(Player player, AlanYetki yetki, Alan alan) {
        mesajlar.engel(player, yetki.getMesajAnahtari(), alan.getIsim());
    }

}
