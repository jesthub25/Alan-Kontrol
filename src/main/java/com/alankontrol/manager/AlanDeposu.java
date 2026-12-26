package com.alankontrol.manager;

import com.alankontrol.AlanKontrol;
import com.alankontrol.models.Alan;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;

/** Alanların alanlar.yml dosyasına yazılması ve okunması. */
final class AlanDeposu {

    private final AlanKontrol plugin;
    private final Path dosya;

    /** Son yazılan sürüm; geç kalan eski bir yazma yenisinin üzerine yazmasın diye. */
    private long yazilanSurum;

    AlanDeposu(AlanKontrol plugin) {
        this.plugin = plugin;
        this.dosya = plugin.getDataFolder().toPath().resolve("alanlar.yml");
    }

    boolean dosyaVarMi() {
        return Files.exists(dosya);
    }

    /** @throws IOException dosya okunamaz veya bozuksa (bozuk dosyanın yedeği alınır) */
    Map<String, Alan> yukle() throws IOException {
        String icerik = new String(Files.readAllBytes(dosya), StandardCharsets.UTF_8);
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(icerik);
        } catch (InvalidConfigurationException e) {
            Path yedek = dosya.resolveSibling("alanlar.bozuk-" + System.currentTimeMillis() + ".yml");
            Files.copy(dosya, yedek);
            throw new IOException("alanlar.yml bozuk, yedeklendi: " + yedek.getFileName(), e);
        }
        return coz(yaml.getConfigurationSection("alanlar"));
    }

    /** v2 sürümlerinde alanlar config.yml içindeydi. */
    Map<String, Alan> eskiConfigdenYukle() {
        return coz(plugin.getConfig().getConfigurationSection("alanlar"));
    }

    private Map<String, Alan> coz(ConfigurationSection sec) {
        Map<String, Alan> sonuc = new LinkedHashMap<>();
        if (sec == null) return sonuc;
        for (String isim : sec.getKeys(false)) {
            ConfigurationSection alanSec = sec.getConfigurationSection(isim);
            if (alanSec == null) continue;
            Alan alan = Alan.yukle(isim, alanSec, plugin.getLogger());
            if (alan != null) sonuc.put(alan.getAnahtar(), alan);
        }
        return sonuc;
    }

    /** Ana thread'de çağrılır; sonucu herhangi bir thread yazabilir. */
    String metneCevir(Collection<Alan> alanlar) {
        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection sec = yaml.createSection("alanlar");
        for (Alan alan : alanlar) alan.kaydet(sec.createSection(alan.getIsim()));
        return yaml.saveToString();
    }

    /** Önce geçici dosyaya yazar: sunucu yazma sırasında çökse bile eski dosya sağlam kalır. */
    synchronized boolean yaz(String icerik, long surum) {
        if (surum < yazilanSurum) return true;
        try {
            Files.createDirectories(dosya.getParent());
            Path gecici = dosya.resolveSibling("alanlar.yml.tmp");
            Files.write(gecici, icerik.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(gecici, dosya, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(gecici, dosya, StandardCopyOption.REPLACE_EXISTING);
            }
            yazilanSurum = surum;
            return true;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "alanlar.yml kaydedilemedi!", e);
            return false;
        }
    }
}
