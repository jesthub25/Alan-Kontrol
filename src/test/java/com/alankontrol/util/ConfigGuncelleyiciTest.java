package com.alankontrol.util;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigGuncelleyiciTest {

    private static final String VARSAYILAN = """
            # başlık
            ayarlar:
              # süre
              sure: 40
              # yeni ayar
              yeni: true
              liste:
                - a
            mesajlar:
              bir: '&aBir: %x%'
              iki: 'İki'
            """;

    private final List<String> eklenen = new ArrayList<>();

    private String birlestir(String mevcut) throws InvalidConfigurationException {
        return ConfigGuncelleyici.birlestir(mevcut, VARSAYILAN, eklenen);
    }

    private static String kaynak(String ad) throws Exception {
        try (var in = ConfigGuncelleyiciTest.class.getResourceAsStream(ad)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void eksikAyarYorumuylaDogruYereEklenir() throws Exception {
        assertEquals("""
                ayarlar:
                    sure: 99   # benim yorumum
                    # yeni ayar
                    yeni: true
                    liste: []

                # sondaki not
                mesajlar:
                  iki: "x: y"
                  ozel: 5
                """.replace("mesajlar:\n", "mesajlar:\n  bir: '&aBir: %x%'\n"), birlestir("""
                ayarlar:
                    sure: 99   # benim yorumum
                    liste: []

                # sondaki not
                mesajlar:
                  iki: "x: y"
                  ozel: 5
                """));
        assertEquals(List.of("ayarlar.yeni", "mesajlar.bir"), eklenen);
    }

    @Test
    void eksikBolumTumuyleEklenir() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(birlestir("mesajlar:\n  bir: a\n  iki: b"));
        assertEquals(40, y.getInt("ayarlar.sure"));
        assertEquals(List.of("a"), y.getStringList("ayarlar.liste"));
        assertEquals("a", y.getString("mesajlar.bir"));
        y.loadFromString(birlestir(""));
        assertEquals("İki", y.getString("mesajlar.iki"));
    }

    @Test
    void eksikYoksaMetinAynenDoner() throws Exception {
        assertEquals(VARSAYILAN, birlestir(VARSAYILAN));
        // Bilerek boş bırakılan mesaj eksik sayılmaz
        String bos = VARSAYILAN.replace("iki: 'İki'", "iki:");
        assertEquals(bos, birlestir(bos));
        assertTrue(eklenen.isEmpty());
    }

    @Test
    void windowsSatirSonuVeAyniGirintiliListe() throws Exception {
        String sonuc = birlestir("ayarlar:\r\n  sure: 1\r\n  liste:\r\n  - x\r\n  - y\r\nmesajlar:\r\n  bir: |\r\n    iki: sahte\r\n    son\r\n");
        assertFalse(sonuc.replace("\r\n", "").contains("\n"));
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(sonuc);
        assertEquals(List.of("x", "y"), y.getStringList("ayarlar.liste"));
        assertTrue(y.getBoolean("ayarlar.yeni"));
        assertEquals("İki", y.getString("mesajlar.iki"));
        assertTrue(y.getString("mesajlar.bir").contains("iki: sahte"));
    }

    @Test
    void bozukVeUtf8OlmayanDosyayaDokunulmaz(@TempDir Path klasor) throws Exception {
        assertThrows(InvalidConfigurationException.class, () -> birlestir("ayarlar: [bozuk\n : :"));
        Path dosya = klasor.resolve("config.yml");
        for (byte[] icerik : new byte[][]{
                "ayarlar: [bozuk\n : :".getBytes(StandardCharsets.UTF_8),
                "mesajlar:\n  bir: 'giriş yasağı'\n".getBytes(Charset.forName("windows-1254"))}) {
            Files.write(dosya, icerik);
            ConfigGuncelleyici.guncelle(dosya, VARSAYILAN, Logger.getAnonymousLogger());
            assertArrayEquals(icerik, Files.readAllBytes(dosya));
            assertFalse(Files.exists(klasor.resolve("config.yedek.yml")));
        }
    }

    /** Gerçek 3.0.0 dosyası; hem elle düzenlenmiş hem de Bukkit'in yeniden yazdığı haliyle. */
    @Test
    void gercekEskiSurumdenGecis() throws Exception {
        String eskiMetin = kaynak("/config-3.0.0.yml"), yeniMetin = kaynak("/config.yml");
        YamlConfiguration eski = new YamlConfiguration(), varsayilan = new YamlConfiguration();
        eski.loadFromString(eskiMetin);
        varsayilan.loadFromString(yeniMetin);
        YamlConfiguration v2 = new YamlConfiguration();
        v2.set("alanlar.Spawn.pos1.world", "world");
        v2.set("ayarlar.cache-suresi", 5);
        v2.set("mesajlar.prefix", "&8[" + "uzun metin: ".repeat(20) + "]");

        for (String metin : new String[]{eskiMetin, eski.saveToString(), v2.saveToString()}) {
            YamlConfiguration once = new YamlConfiguration(), sonra = new YamlConfiguration();
            once.loadFromString(metin);
            sonra.loadFromString(ConfigGuncelleyici.birlestir(metin, yeniMetin, eklenen));
            for (String yol : varsayilan.getKeys(true)) assertTrue(sonra.isSet(yol), yol);
            for (String yol : once.getKeys(true)) {
                if (!once.isConfigurationSection(yol)) assertTrue(Objects.equals(once.get(yol), sonra.get(yol)), yol);
            }
        }
    }
}
