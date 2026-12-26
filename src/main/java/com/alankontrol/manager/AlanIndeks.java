package com.alankontrol.manager;

import com.alankontrol.models.Alan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chunk bazlı alan indeksi (değişmez; değişiklikte baştan kurulur).
 *
 * Bir konumdaki alanları bulmak tüm alanları gezmek yerine tek bir hash okumasıdır:
 * sunucuda 5 alan da olsa 5000 alan da olsa maliyet aynıdır. Sorgular bellek ayırmaz.
 */
public final class AlanIndeks {

    private static final Alan[] YOK = new Alan[0];

    /**
     * Bundan fazla chunk kaplayan alanlar chunk tablosuna yazılmaz, dünya genelinde
     * aday sayılır (dev alanların tabloyu şişirmesini önler).
     */
    static final long BUYUK_ALAN_CHUNK = 2_048;

    /** Önce yüksek öncelik; eşitlikte isim sırası (kararlı sonuç için). */
    private static final Comparator<Alan> SIRA =
            Comparator.comparingInt(Alan::getOncelik).reversed().thenComparing(Alan::getAnahtar);

    private final Map<String, Dunya> dunyalar;

    public AlanIndeks(Collection<Alan> alanlar) {
        Map<String, List<Alan>> gruplar = new HashMap<>();
        for (Alan a : alanlar) gruplar.computeIfAbsent(a.getWorld(), k -> new ArrayList<>()).add(a);

        dunyalar = new HashMap<>();
        gruplar.forEach((dunya, liste) -> {
            liste.sort(SIRA);
            dunyalar.put(dunya, new Dunya(liste));
        });
    }

    /**
     * Verilen bloğun chunk'ına değen alanlar, önceliğe göre sıralı.
     * Kesin sınır kontrolü çağırana aittir. Dönen dizi DEĞİŞTİRİLMEMELİDİR.
     */
    public Alan[] adaylar(String dunya, int blokX, int blokZ) {
        Dunya d = dunyalar.get(dunya);
        return d == null ? YOK : d.al(anahtar(blokX >> 4, blokZ >> 4));
    }

    private static long anahtar(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    /** Tek dünya için açık adresli long → Alan[] tablosu (Long boxing yok). */
    private static final class Dunya {
        private final long[] anahtarlar;
        private final Alan[][] degerler;
        private final int maske;
        /** Tabloda kaydı olmayan chunk'ların sonucu: yalnızca dev alanlar (genelde boş). */
        private final Alan[] buyukler;

        Dunya(List<Alan> sirali) {
            List<Alan> buyuk = new ArrayList<>();
            Map<Long, List<Alan>> tablo = new HashMap<>();

            for (Alan a : sirali) {
                if (buyukMu(a)) {
                    buyuk.add(a);
                    continue;
                }
                for (int cx = a.minChunkX(); cx <= a.maxChunkX(); cx++) {
                    for (int cz = a.minChunkZ(); cz <= a.maxChunkZ(); cz++) {
                        tablo.computeIfAbsent(anahtar(cx, cz), k -> new ArrayList<>(2)).add(a);
                    }
                }
            }
            buyukler = buyuk.toArray(YOK);

            int kapasite = Integer.highestOneBit(Math.max(4, tablo.size() * 2 - 1)) << 1;
            anahtarlar = new long[kapasite];
            degerler = new Alan[kapasite][];
            maske = kapasite - 1;

            // Aynı alan kümesine sahip chunk'lar tek diziyi paylaşır.
            Map<List<Alan>, Alan[]> ortak = new HashMap<>();
            tablo.forEach((anahtar, liste) -> {
                Alan[] dizi = ortak.computeIfAbsent(liste, l -> {
                    if (buyuk.isEmpty()) return l.toArray(YOK);
                    List<Alan> hepsi = new ArrayList<>(l);
                    hepsi.addAll(buyuk);
                    hepsi.sort(SIRA);
                    return hepsi.toArray(YOK);
                });
                int i = yuva(anahtar);
                while (degerler[i] != null) i = (i + 1) & maske;
                anahtarlar[i] = anahtar;
                degerler[i] = dizi;
            });
        }

        private static boolean buyukMu(Alan a) {
            long en  = (long) a.maxChunkX() - a.minChunkX() + 1;
            long boy = (long) a.maxChunkZ() - a.minChunkZ() + 1;
            return en > BUYUK_ALAN_CHUNK || boy > BUYUK_ALAN_CHUNK || en * boy > BUYUK_ALAN_CHUNK;
        }

        private int yuva(long anahtar) {
            long h = anahtar * 0x9E3779B97F4A7C15L;
            return (int) (h ^ (h >>> 32)) & maske;
        }

        Alan[] al(long anahtar) {
            int i = yuva(anahtar);
            Alan[] deger;
            while ((deger = degerler[i]) != null) {
                if (anahtarlar[i] == anahtar) return deger;
                i = (i + 1) & maske;
            }
            return buyukler;
        }
    }
}
