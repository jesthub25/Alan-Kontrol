package com.alankontrol.util;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Eklenti güncellenince config.yml'yi silmeye gerek kalmasın diye yeni sürümde eklenen
 * ayarları kullanıcının dosyasına yerleştirir.
 *
 * Dosya metin olarak düzenlenir: kullanıcının değerleri, yorumları ve sıralaması aynen kalır
 * (Bukkit'in saveConfig'i 1.18 öncesinde yorumları siler). Sonuç yazılmadan önce doğrulanır,
 * en ufak uyuşmazlıkta dosyaya dokunulmaz.
 */
public final class ConfigGuncelleyici {

    /** girinti, anahtar (tırnaklı veya tırnaksız), değer */
    private static final Pattern ANAHTAR = Pattern.compile(
            "^( *)(?:'([^']+)'|\"([^\"]+)\"|([^\\s#'\"\\-\\[\\]{}&*!|>%@`][^:#]*?)) *:(?:\\s+(.*))?$");

    private static final class Dugum {
        final int girinti, satir;
        final String ust, deger;
        /** İçeriğin bittiği satır (dahil değil); sondaki boşluk ve yorumlar sayılmaz. */
        int son;

        Dugum(int girinti, int satir, String ust, String deger) {
            this.girinti = girinti;
            this.satir = satir;
            this.ust = ust;
            this.deger = deger;
            this.son = satir + 1;
        }
    }

    private ConfigGuncelleyici() {}

    /** @param varsayilan jar içindeki config.yml */
    public static void guncelle(Path dosya, String varsayilan, Logger log) {
        try {
            String mevcut = StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(Files.readAllBytes(dosya))).toString();
            List<String> eklenen = new ArrayList<>();
            String yeni = birlestir(mevcut, varsayilan, eklenen);
            if (eklenen.isEmpty()) return;

            Files.copy(dosya, dosya.resolveSibling("config.yedek.yml"), StandardCopyOption.REPLACE_EXISTING);
            Dosyalar.guvenliYaz(dosya, yeni);
            log.info("config.yml güncellendi, ayarlarınız korundu. Eklenen: " + String.join(", ", eklenen)
                    + " (eski hali: config.yedek.yml)");
        } catch (InvalidConfigurationException e) {
            log.warning("config.yml'ye yeni ayarlar eklenemedi, dosyaya dokunulmadı: " + e.getMessage());
        } catch (CharacterCodingException e) {
            log.warning("config.yml UTF-8 değil, yeni ayarlar eklenmedi ve dosyaya dokunulmadı. "
                    + "Dosyayı UTF-8 olarak kaydedin.");
        } catch (IOException e) {
            log.log(Level.WARNING, "config.yml güncellenemedi, eski hali kullanılıyor.", e);
        }
    }

    /**
     * Varsayılanda olup mevcutta olmayan ayarları, yorumlarıyla birlikte aynı bölüme ekler.
     *
     * @param eklenen eklenen ayarların yolları buraya yazılır
     * @throws InvalidConfigurationException dosya bozuksa veya sonuç mevcut değerleri koruyamıyorsa
     */
    static String birlestir(String mevcut, String varsayilan, List<String> eklenen)
            throws InvalidConfigurationException {
        YamlConfiguration eski = coz(mevcut);
        String satirSonu = mevcut.contains("\r\n") ? "\r\n" : "\n";
        List<String> satirlar = satirlar(mevcut);
        List<String> kaynak = satirlar(varsayilan);
        Map<String, Dugum> kaynakDugumler = tara(kaynak);

        for (Map.Entry<String, Dugum> e : kaynakDugumler.entrySet()) {
            Map<String, Dugum> dugumler = tara(satirlar);
            Dugum k = e.getValue();
            if (dugumler.containsKey(e.getKey())) continue;
            Dugum ust = dugumler.get(k.ust);
            if (!k.ust.isEmpty() && ust == null) continue; // üst bölüm eklenemedi
            if (ust != null && !ust.deger.isEmpty()) continue; // kullanıcı bölümü tek satırda yazmış

            int yer = eklemeYeri(e.getKey(), k, ust, kaynakDugumler, dugumler);
            int girinti = ust == null ? 0 : cocukGirintisi(k.ust, ust, dugumler);
            satirlar.addAll(yer, blok(kaynak, k, girinti));
            eklenen.add(e.getKey());
        }
        if (eklenen.isEmpty()) return mevcut;

        String sonuc = String.join(satirSonu, satirlar);
        dogrula(eski, coz(sonuc), coz(varsayilan), eklenen);
        return sonuc;
    }

    private static YamlConfiguration coz(String metin) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(metin);
        return yaml;
    }

    private static void dogrula(YamlConfiguration eski, YamlConfiguration yeni, YamlConfiguration varsayilan,
                                List<String> eklenen) throws InvalidConfigurationException {
        for (String yol : eski.getKeys(true)) {
            if (!eski.isConfigurationSection(yol) && !Objects.equals(eski.get(yol), yeni.get(yol))) {
                throw new InvalidConfigurationException("'" + yol + "' değeri korunamıyor");
            }
        }
        for (String yol : eklenen) {
            if (!varsayilan.isConfigurationSection(yol) && !Objects.equals(varsayilan.get(yol), yeni.get(yol))) {
                throw new InvalidConfigurationException("'" + yol + "' eklenemiyor");
            }
        }
    }

    /** Varsayılan dosyada kendinden önce gelen kardeşinin arkası; öyle bir kardeş yoksa bölümün başı. */
    private static int eklemeYeri(String yol, Dugum k, Dugum ust,
                                  Map<String, Dugum> kaynakDugumler, Map<String, Dugum> dugumler) {
        int yer = -1;
        for (Map.Entry<String, Dugum> e : kaynakDugumler.entrySet()) {
            if (e.getKey().equals(yol)) break;
            Dugum d = dugumler.get(e.getKey());
            if (d != null && e.getValue().ust.equals(k.ust)) yer = d.son;
        }
        if (yer >= 0) return yer;
        return ust == null ? 0 : ust.satir + 1;
    }

    private static int cocukGirintisi(String ustYol, Dugum ust, Map<String, Dugum> dugumler) {
        for (Dugum d : dugumler.values()) if (d.ust.equals(ustYol)) return d.girinti;
        return ust.girinti + 2;
    }

    /** Ayarın satırları ve hemen üstündeki yorumlar, istenen girintiyle. */
    private static List<String> blok(List<String> kaynak, Dugum k, int girinti) {
        int bas = k.satir;
        while (bas > 0 && kaynak.get(bas - 1).trim().startsWith("#")) bas--;
        char[] bosluk = new char[girinti];
        Arrays.fill(bosluk, ' ');
        List<String> sonuc = new ArrayList<>();
        for (String s : kaynak.subList(bas, k.son)) {
            int kendi = 0;
            while (kendi < s.length() && kendi < k.girinti && s.charAt(kendi) == ' ') kendi++;
            sonuc.add(s.trim().isEmpty() ? "" : new String(bosluk) + s.substring(kendi));
        }
        return sonuc;
    }

    private static List<String> satirlar(String metin) {
        return new ArrayList<>(Arrays.asList(metin.split("\r?\n", -1)));
    }

    /** Ayar yolu → satır bilgisi. Boş değerli (null) ayarlar da bulunur, Bukkit bunları yok sayar. */
    private static Map<String, Dugum> tara(List<String> satirlar) {
        Map<String, Dugum> sonuc = new LinkedHashMap<>();
        List<String> yolYigini = new ArrayList<>();
        List<Dugum> yigin = new ArrayList<>();
        int metinGirintisi = -1; // "|" veya ">" ile başlayan çok satırlı metnin anahtarı

        for (int i = 0; i < satirlar.size(); i++) {
            String s = satirlar.get(i);
            String kirpik = s.trim();
            if (kirpik.isEmpty()) continue;
            int girinti = s.length() - s.replaceAll("^ +", "").length();
            boolean metinIci = metinGirintisi >= 0 && girinti > metinGirintisi;
            if (!metinIci) {
                metinGirintisi = -1;
                if (kirpik.startsWith("#")) continue;
                Matcher m = ANAHTAR.matcher(s);
                if (m.matches()) {
                    while (!yigin.isEmpty() && yigin.get(yigin.size() - 1).girinti >= girinti) {
                        yigin.remove(yigin.size() - 1);
                        yolYigini.remove(yolYigini.size() - 1);
                    }
                    String ad = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : m.group(4);
                    String deger = m.group(5) == null || m.group(5).startsWith("#") ? "" : m.group(5).trim();
                    String ust = yigin.isEmpty() ? "" : yolYigini.get(yolYigini.size() - 1);
                    String yol = ust.isEmpty() ? ad : ust + "." + ad;
                    Dugum d = new Dugum(girinti, i, ust, deger);
                    sonuc.putIfAbsent(yol, d);
                    yigin.add(d);
                    yolYigini.add(yol);
                    if (deger.startsWith("|") || deger.startsWith(">")) metinGirintisi = girinti;
                }
            }
            for (Dugum d : yigin) d.son = i + 1;
        }
        return sonuc;
    }
}
