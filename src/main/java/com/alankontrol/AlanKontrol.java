package com.alankontrol;

import com.alankontrol.commands.AlanCommand;
import com.alankontrol.expansion.AlanExpansion;
import com.alankontrol.gui.MenuYoneticisi;
import com.alankontrol.listeners.AlanListener;
import com.alankontrol.listeners.CevreListener;
import com.alankontrol.listeners.EfektYoneticisi;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.util.ConfigGuncelleyici;
import com.alankontrol.util.Mesajlar;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * AlanKontrol — ana plugin sınıfı.
 *
 * Zorunlu: WorldEdit veya FAWE. İsteğe bağlı: LuckPerms, PlaceholderAPI.
 */
public class AlanKontrol extends JavaPlugin {

    private AlanManager alanManager;
    private Mesajlar mesajlar;
    private MenuYoneticisi menuler;
    private EfektYoneticisi efektler;

    @Override
    public void onEnable() {
        configHazirla();

        mesajlar = new Mesajlar(this);
        alanManager = new AlanManager(this);
        menuler = new MenuYoneticisi(this);
        efektler = new EfektYoneticisi(this);

        AlanCommand cmd = new AlanCommand(this);
        getCommand("alan").setExecutor(cmd);
        getCommand("alan").setTabCompleter(cmd);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new AlanListener(this), this);
        pm.registerEvents(new CevreListener(alanManager), this);
        pm.registerEvents(menuler, this);
        pm.registerEvents(efektler, this);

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
        if (efektler != null) efektler.kapat();
        if (alanManager != null) alanManager.kapat();
    }

    public AlanManager getAlanManager() { return alanManager; }
    public Mesajlar getMesajlar()       { return mesajlar; }
    public MenuYoneticisi getMenuler()  { return menuler; }

    /** Config + alanlar.yml yenile. */
    public void reload() {
        configHazirla();
        alanManager.reload();
    }

    /** config.yml yoksa oluşturur, eski sürümden kaldıysa eksik ayarları ekler ve okur. */
    private void configHazirla() {
        saveDefaultConfig();
        try (Reader r = new InputStreamReader(getResource("config.yml"), StandardCharsets.UTF_8);
             BufferedReader okuyucu = new BufferedReader(r)) {
            ConfigGuncelleyici.guncelle(getDataFolder().toPath().resolve("config.yml"),
                    okuyucu.lines().collect(Collectors.joining("\n")), getLogger());
        } catch (IOException e) {
            getLogger().log(Level.WARNING, "Varsayılan config.yml okunamadı.", e);
        }
        reloadConfig();
    }
}
