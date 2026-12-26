package com.alankontrol.listeners;

import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.AlanYetki;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Monster;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakEvent;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Oyuncudan bağımsız çevre kuralları: patlama, ateş, dış etki, mob doğması. */
public final class CevreListener implements Listener {

    private static final Set<SpawnReason> DOGAL =
            EnumSet.of(SpawnReason.NATURAL, SpawnReason.SPAWNER, SpawnReason.JOCKEY, SpawnReason.REINFORCEMENTS);

    private final AlanManager manager;

    public CevreListener(AlanManager manager) {
        this.manager = manager;
    }

    // ── Patlama ──────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        patlamadanKoru(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        patlamadanKoru(event.blockList());
    }

    /** Patlama iptal edilmez; yalnızca korunan bloklar listeden çıkarılır. */
    private void patlamadanKoru(List<Block> bloklar) {
        if (!manager.aktif(AlanYetki.PATLAMA)) return;
        bloklar.removeIf(b -> manager.engelleyen(null, b, AlanYetki.PATLAMA, null) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakEvent event) {
        if (event.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION
                && manager.engelleyen(null, event.getEntity().getLocation(), AlanYetki.PATLAMA, null) != null) {
            event.setCancelled(true);
        }
    }

    // ── Ateş ─────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        if (event.getPlayer() != null) return; // oyuncunun yaktığı ateş KOY yetkisine tabidir
        if (manager.engelleyen(null, event.getBlock(), AlanYetki.ATES, null) != null) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (manager.engelleyen(null, event.getBlock(), AlanYetki.ATES, null) != null) event.setCancelled(true);
    }

    // ── Dış etki ─────────────────────────────────────────

    /** Su/lav yalnızca alanın dışından içine akıyorsa engellenir. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (manager.sinirEngeli(event.getBlock(), event.getToBlock(), AlanYetki.DIS_ETKI) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (pistonEngeli(event.getBlock(), event.getBlocks(), event.getDirection())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (pistonEngeli(event.getBlock(), event.getBlocks(), event.getDirection())) event.setCancelled(true);
    }

    private boolean pistonEngeli(Block piston, List<Block> tasinan, BlockFace yon) {
        if (!manager.aktif(AlanYetki.DIS_ETKI)) return false;
        for (Block b : tasinan) {
            if (manager.sinirEngeli(piston, b, AlanYetki.DIS_ETKI) != null
                    || manager.sinirEngeli(piston, b.getRelative(yon), AlanYetki.DIS_ETKI) != null) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        if (!manager.aktif(AlanYetki.DIS_ETKI)) return;
        BlockData veri = event.getBlock().getBlockData();
        if (!(veri instanceof Directional)) return;
        Block hedef = event.getBlock().getRelative(((Directional) veri).getFacing());
        if (manager.sinirEngeli(event.getBlock(), hedef, AlanYetki.DIS_ETKI) != null) event.setCancelled(true);
    }

    /** Enderman'ın blok çalması, wither/ravager'ın blok kırması vb. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobGrief(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Monster
                && manager.engelleyen(null, event.getBlock(), AlanYetki.DIS_ETKI, null) != null) {
            event.setCancelled(true);
        }
    }

    // ── Mob doğması ──────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!manager.aktif(AlanYetki.MOB_DOGMA) || !DOGAL.contains(event.getSpawnReason())) return;
        if (manager.engelleyen(null, event.getLocation(), AlanYetki.MOB_DOGMA, null) != null) {
            event.setCancelled(true);
        }
    }
}
