package com.alankontrol.hooks;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import org.bukkit.Bukkit;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * LuckPerms rol listesi (yalnızca GUI ve tab-complete için, isteğe bağlı).
 *
 * Koruma kontrolleri bunu kullanmaz; roller "group.isim" yetkisiyle sorgulanır.
 */
public final class LuckPermsHook {

    private LuckPermsHook() {}

    public static boolean aktif() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    /** Alfabetik rol isimleri; LuckPerms yoksa boş liste. */
    public static List<String> roller() {
        return aktif() ? Api.roller() : Collections.emptyList();
    }

    /** LuckPerms sınıfları yalnızca eklenti kuruluysa yüklensin diye ayrı sınıfta. */
    private static final class Api {
        static List<String> roller() {
            return LuckPermsProvider.get().getGroupManager().getLoadedGroups().stream()
                    .map(Group::getName).sorted().collect(Collectors.toList());
        }
    }
}
