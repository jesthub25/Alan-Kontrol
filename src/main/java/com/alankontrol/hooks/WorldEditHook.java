package com.alankontrol.hooks;

import com.alankontrol.models.Alan;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.BukkitPlayer;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * WorldEdit 7.2 (1.16+) ile 7.3+ / FAWE sürümlerinin ikisiyle de çalışır.
 */
public final class WorldEditHook {

    private static final Logger LOG = Logger.getLogger("AlanKontrol");

    /** WE 7.3+ / FAWE: x(), WE 7.2: getX(). Hangisinin olduğu bir kez belirlenir. */
    private static final Method X = metod("x"), Y = metod("y"), Z = metod("z");

    private WorldEditHook() {}

    private static Method metod(String ad) {
        try {
            return BlockVector3.class.getMethod(ad);
        } catch (NoSuchMethodException e) {
            try {
                return BlockVector3.class.getMethod("get" + ad.toUpperCase(Locale.ROOT));
            } catch (NoSuchMethodException e2) {
                throw new IllegalStateException("Desteklenmeyen WorldEdit sürümü", e2);
            }
        }
    }

    /** Oyuncunun WorldEdit seçiminin [min, max] köşeleri; seçim tam değilse null. */
    public static Alan.Nokta[] getSecim(Player player) {
        try {
            BukkitPlayer wePlayer = BukkitAdapter.adapt(player);
            LocalSession session = WorldEdit.getInstance().getSessionManager().get(wePlayer);
            Region region = session.getSelection(wePlayer.getWorld());
            return new Alan.Nokta[]{nokta(region.getMinimumPoint()), nokta(region.getMaximumPoint())};
        } catch (IncompleteRegionException e) {
            return null;
        } catch (Exception e) {
            LOG.warning("[AlanKontrol] WorldEdit seçim hatası: " + e);
            return null;
        }
    }

    private static Alan.Nokta nokta(BlockVector3 v) throws ReflectiveOperationException {
        return new Alan.Nokta(oku(X, v), oku(Y, v), oku(Z, v));
    }

    private static int oku(Method m, BlockVector3 v) throws ReflectiveOperationException {
        return ((Number) m.invoke(v)).intValue();
    }
}
