package com.alankontrol;

import com.alankontrol.commands.AlanCommand;
import com.alankontrol.expansion.AlanExpansion;
import com.alankontrol.gui.MenuYoneticisi;
import com.alankontrol.listeners.AlanListener;
import com.alankontrol.listeners.CevreListener;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.util.Mesajlar;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * AlanKontrol — ana plugin sınıfı.
 *
 * Zorunlu: WorldEdit veya FAWE. İsteğe bağlı: LuckPerms, PlaceholderAPI.
 */
public class AlanKontrol extends JavaPlugin {

    private AlanManager alanManager;
    private Mesajlar mesajlar;
    private MenuYoneticisi menuler;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        mesajlar = new Mesajlar(this);
        alanManager = new AlanManager(this);
        menuler = new MenuYoneticisi(this);

        AlanCommand cmd = new AlanCommand(this);
        getCommand("alan").setExecutor(cmd);
        getCommand("alan").setTabCompleter(cmd);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new AlanListener(this), this);
        pm.registerEvents(new CevreListener(alanManager), this);
        pm.registerEvents(menuler, this);

        if (pm.getPlugin("PlaceholderAPI") != null) {
            new AlanExpansion(this).register();
        } else {
            getLogger().info("PlaceholderAPI bulunamadı, placeholder'lar devre dışı.");
        }

        getLogger().info("AlanKontrol v" + getDescription().getVersion() + " aktif! ("
                + alanManager.getAlanSayisi() + " alan yüklendi)");
    }

    @Override
    public void onDisable() {
        if (menuler != null) menuler.hepsiniKapat();
        if (alanManager != null) alanManager.kapat();
    }

    public AlanManager getAlanManager() { return alanManager; }
    public Mesajlar getMesajlar()       { return mesajlar; }
    public MenuYoneticisi getMenuler()  { return menuler; }

    /** Config + alanlar.yml yenile. */
    public void reload() {
        reloadConfig();
        alanManager.reload();
    }
}
