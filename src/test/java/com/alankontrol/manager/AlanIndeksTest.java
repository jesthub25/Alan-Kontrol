package com.alankontrol.manager;

import com.alankontrol.models.Alan.Nokta;
import com.alankontrol.models.Alan;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlanIndeksTest {

    @BeforeAll static void ac()    { MockBukkit.mock(); }
    @AfterAll  static void kapat() { MockBukkit.unmock(); }

    /** İndeks, tüm alanları tek tek gezmekle birebir aynı sonucu vermeli. */
    @Test
    void kabaKuvvetleAyniSonuc() {
        Random r = new Random(42);
        List<Alan> alanlar = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            int x = r.nextInt(4000) - 2000, z = r.nextInt(4000) - 2000;
            Alan a = new Alan("a" + i, i % 3 == 0 ? "nether" : "world",
                    new Nokta(x, r.nextInt(100), z),
                    new Nokta(x + r.nextInt(200) - 100, 100 + r.nextInt(100), z + r.nextInt(200) - 100));
            a.setOncelik(r.nextInt(3));
            alanlar.add(a);
        }
        // Chunk tablosuna sığmayan dev alan
        Alan dev = new Alan("dev", "world", new Nokta(-30_000_000, -64, -30_000_000), new Nokta(30_000_000, 320, 30_000_000));
        dev.setOncelik(1);
        alanlar.add(dev);

        AlanIndeks indeks = new AlanIndeks(alanlar);
        for (int i = 0; i < 50_000; i++) {
            String dunya = i % 2 == 0 ? "world" : "nether";
            int x = r.nextInt(5000) - 2500, y = r.nextInt(250), z = r.nextInt(5000) - 2500;

            Set<Alan> beklenen = new HashSet<>();
            for (Alan a : alanlar) if (a.getWorld().equals(dunya) && a.icerir(x, y, z)) beklenen.add(a);

            Set<Alan> bulunan = new HashSet<>();
            int oncekiOncelik = Integer.MAX_VALUE;
            for (Alan a : indeks.adaylar(dunya, x, z)) {
                assertTrue(a.getOncelik() <= oncekiOncelik, "öncelik sırası bozuk");
                oncekiOncelik = a.getOncelik();
                if (a.icerir(x, y, z)) bulunan.add(a);
            }
            assertEquals(beklenen, bulunan);
        }
    }

    @Test
    void bosIndeksVeBilinmeyenDunya() {
        assertEquals(0, new AlanIndeks(List.of()).adaylar("world", 0, 0).length);
        AlanIndeks tek = new AlanIndeks(List.of(new Alan("a", "world", new Nokta(0, 0, 0), new Nokta(1, 1, 1))));
        assertEquals(0, tek.adaylar("yok", 0, 0).length);
        assertEquals(1, tek.adaylar("world", 15, 15).length);
        assertEquals(0, tek.adaylar("world", 16, 0).length);
        assertEquals(0, tek.adaylar("world", -1, 0).length);
    }
}
