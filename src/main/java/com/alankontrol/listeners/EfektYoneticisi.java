package com.alankontrol.listeners;

import com.alankontrol.AlanKontrol;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.AlanEfekt;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Alan efektleri: oyuncu alana girince verilir, çıkınca alınır.
 *
 *  - Yürüyerek geçiş anında işlenir. Işınlanma, araç, alanın silinmesi veya ayarının değişmesi gibi
 *    diğer tüm durumları yarım saniyede bir çalışan denetim yakalar.
 *  - Oyuncunun kendi iksiri kaybolmaz: daha güçlüyse dokunulmaz, daha zayıfsa çıkışta kalan süresiyle geri verilir.
 *  - Verilen efektler oyuncu verisine işaretlenir. Sunucu çökerse bir sonraki girişte temizlenir.
 *  - Efektler süresiz verilir; sık sık tazelemek can artışı ve emilim kalplerini bozardı.
 */
public final class EfektYoneticisi implements Listener {

    private static final int DENETIM_ARALIGI = 10;
    /** Bundan uzun süreli efekt (yaklaşık 1,5 yıl) normal bir iksir olamaz. */
    private static final int UZUN_SURE = 1_000_000_000;
    private static final int SURESIZ = suresiz();

    /** Oyuncuya bu eklentinin verdiği tek bir efekt. */
    private static final class Verilen {
        final int guc;
        /** Oyuncunun, bizimki yüzünden görünmeyen kendi efekti; yoksa null. */
        private PotionEffect kendisininki;
        private long saklanmaZamani;
        /** Emilim kalpleri bitince oyun efekti kaldırır; yenisi ancak alana tekrar girince verilir. */
        boolean tukendi;

        Verilen(int guc, PotionEffect kendisininki, long simdi) {
            this.guc = guc;
            this.kendisininki = kendisininki;
            this.saklanmaZamani = simdi;
        }

        /** Bizim verdiğimiz efekt mi, yoksa oyuncunun aynı türden kendi efekti mi? */
        boolean bizimMi(PotionEffect e) {
            return e.getAmplifier() == guc && (e.getDuration() < 0 || e.getDuration() > UZUN_SURE);
        }

        void sil() { kendisininki = null; }

        /** Oyuncu alandayken yeni bir iksir içti: güçlü olan, eşitse uzun olan saklanır. */
        void sakla(PotionEffect yeni, long simdi) {
            PotionEffect eski = kalan(simdi);
            if (eski != null && (eski.getAmplifier() > yeni.getAmplifier()
                    || (eski.getAmplifier() == yeni.getAmplifier() && sure(eski) >= sure(yeni)))) return;
            kendisininki = yeni;
            saklanmaZamani = simdi;
        }

        /** Saklanan efekt, alanda geçen süre düşülmüş haliyle; bittiyse null. */
        PotionEffect kalan(long simdi) {
            PotionEffect e = kendisininki;
            if (e == null || e.getDuration() < 0) return e;
            long sure = e.getDuration() - (simdi - saklanmaZamani);
            return sure <= 0 ? null : new PotionEffect(e.getType(), (int) sure, e.getAmplifier(),
                    e.isAmbient(), e.hasParticles(), e.hasIcon());
        }

        private static int sure(PotionEffect e) {
            return e.getDuration() < 0 ? Integer.MAX_VALUE : e.getDuration();
        }
    }

    private final AlanKontrol plugin;
    private final AlanManager manager;
    private final NamespacedKey isaret;
    private final Map<UUID, Map<String, Verilen>> verilenler = new HashMap<>();
    private long tick;
    /** Eklentinin kendi yaptığı efekt değişiklikleri olay olarak işlenmez. */
    private boolean kendiIslemimiz;

    public EfektYoneticisi(AlanKontrol plugin) {
        this.plugin = plugin;
        this.manager = plugin.getAlanManager();
        this.isaret = new NamespacedKey(plugin, "efektler");
        for (Player p : Bukkit.getOnlinePlayers()) kalintiTemizle(p);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickle, 1L, 1L);
    }

    /** 1.19.4+ istemciler süresiz efekti "∞" gösterir; eskilerde en uzun süre "**:**" görünür. */
    private static int suresiz() {
        try {
            return PotionEffect.class.getField("INFINITE_DURATION").getInt(null);
        } catch (ReflectiveOperationException e) {
            return Integer.MAX_VALUE;
        }
    }

    private void tickle() {
        if (++tick % DENETIM_ARALIGI != 0 || bosta()) return;
        for (Player p : Bukkit.getOnlinePlayers()) guncelle(p, p.getLocation());
    }

    /** Hiçbir alanda efekt yok ve kimsede bizden kalan efekt yok. */
    private boolean bosta() {
        return !manager.efektVarMi() && verilenler.isEmpty();
    }

    /** Eklenti kapanıyor: kimsede süresiz efekt kalmamalı. */
    public void kapat() {
        for (Player p : Bukkit.getOnlinePlayers()) hepsiniAl(p);
        verilenler.clear();
    }

    // ═══════════════════════════════════════════════════════
    //  Olaylar
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom(), to = event.getTo();
        if (to == null || bosta()) return;
        if (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()
                && from.getBlockY() == to.getBlockY()) return;
        guncelle(event.getPlayer(), to);
    }

    /** Işınlanma olay bittikten sonra gerçekleştiği için bir tick beklenir. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (bosta()) return;
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) guncelle(p, p.getLocation());
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        kalintiTemizle(event.getPlayer());
    }

    /** Oyuncu verisi bu olaydan sonra kaydedilir; efekt dosyaya hiç yazılmaz. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        hepsiniAl(event.getPlayer());
    }

    /** Ölünce oyuncunun kendi iksirleri de gider, saklananlar geri verilmez. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Map<String, Verilen> efektler = verilenler.get(event.getEntity().getUniqueId());
        if (efektler == null) return;
        efektler.values().forEach(Verilen::sil);
        hepsiniAl(event.getEntity());
    }

    /** Alandayken içilen iksir, süt, totem, /effect... Sütle silinen alan efektini denetim geri verir. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent event) {
        if (kendiIslemimiz || !(event.getEntity() instanceof Player)) return;
        Map<String, Verilen> efektler = verilenler.get(event.getEntity().getUniqueId());
        if (efektler == null) return;
        Verilen v = efektler.get(AlanEfekt.normallestir(event.getModifiedType().getName()));
        if (v == null) return;

        PotionEffect yeni = event.getNewEffect();
        if (yeni == null) {
            v.sil();
            PotionEffect eski = event.getOldEffect();
            if (event.getCause() == EntityPotionEffectEvent.Cause.EXPIRATION && eski != null && v.bizimMi(eski)) {
                v.tukendi = true;
            }
        } else if (!event.isOverride()) {
            // Bizimki daha güçlü olduğu için oyun yeni iksiri yok sayacak; çıkışta verilmek üzere sakla
            v.sakla(yeni, tick);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Verme / alma
    // ═══════════════════════════════════════════════════════

    /** Oyuncudaki alan efektlerini verilen konumda olması gerekene eşitler. */
    private void guncelle(Player p, Location konum) {
        if (p.isDead()) return;
        Map<String, Integer> olmasiGereken = manager.efektler(konum);
        Map<String, Verilen> efektler = verilenler.get(p.getUniqueId());
        if (efektler == null) {
            if (olmasiGereken.isEmpty()) return;
            efektler = new HashMap<>();
        }

        boolean degisti = false;
        for (Iterator<Map.Entry<String, Verilen>> it = efektler.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Verilen> e = it.next();
            Integer seviye = olmasiGereken.get(e.getKey());
            if (seviye != null && seviye - 1 == e.getValue().guc) continue;
            al(p, e.getKey(), e.getValue());
            it.remove();
            degisti = true;
        }

        for (Map.Entry<String, Integer> e : olmasiGereken.entrySet()) {
            PotionEffectType tur = AlanEfekt.tur(e.getKey());
            if (tur == null) continue; // bu sunucu sürümünde olmayan efekt
            Verilen onceki = efektler.get(e.getKey());
            if (onceki != null && onceki.tukendi) continue;

            int guc = e.getValue() - 1;
            PotionEffect simdiki = p.getPotionEffect(tur);
            if (simdiki != null && simdiki.getAmplifier() >= guc) continue;
            if (ekle(p, new PotionEffect(tur, SURESIZ, guc, true, false, true))) {
                efektler.put(e.getKey(), new Verilen(guc, simdiki, tick));
                degisti = true;
            }
        }
        if (degisti) kaydet(p, efektler);
    }

    private void hepsiniAl(Player p) {
        Map<String, Verilen> efektler = verilenler.get(p.getUniqueId());
        if (efektler == null) return;
        efektler.forEach((ad, v) -> al(p, ad, v));
        efektler.clear();
        kaydet(p, efektler);
    }

    private void al(Player p, String ad, Verilen v) {
        PotionEffectType tur = AlanEfekt.tur(ad);
        if (tur == null) return;
        PotionEffect simdiki = p.getPotionEffect(tur);
        if (simdiki != null) {
            // Daha güçlü bir iksir içilmişse bizimki onun altında gizli bekler; hepsini silip iksiri geri koymak gerekir
            sil(p, tur);
            if (!v.bizimMi(simdiki)) ekle(p, simdiki);
        }
        PotionEffect kendisininki = v.kalan(tick);
        if (kendisininki != null) ekle(p, kendisininki);
    }

    private boolean ekle(Player p, PotionEffect e) {
        kendiIslemimiz = true;
        try {
            return p.addPotionEffect(e);
        } finally {
            kendiIslemimiz = false;
        }
    }

    private void sil(Player p, PotionEffectType tur) {
        kendiIslemimiz = true;
        try {
            p.removePotionEffect(tur);
        } finally {
            kendiIslemimiz = false;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Çökme koruması
    // ═══════════════════════════════════════════════════════

    /** İşaret, efektlerle aynı dosyada (playerdata) saklandığı için ikisi hep tutarlıdır. */
    private void kaydet(Player p, Map<String, Verilen> efektler) {
        PersistentDataContainer veri = p.getPersistentDataContainer();
        if (efektler.isEmpty()) {
            verilenler.remove(p.getUniqueId());
            veri.remove(isaret);
            return;
        }
        verilenler.put(p.getUniqueId(), efektler);
        veri.set(isaret, PersistentDataType.STRING, efektler.entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue().guc).collect(Collectors.joining(",")));
    }

    /** Sunucu çöktüyse oyuncuda önceki oturumdan kalan süresiz efektleri siler. */
    private void kalintiTemizle(Player p) {
        PersistentDataContainer veri = p.getPersistentDataContainer();
        String kayit = veri.get(isaret, PersistentDataType.STRING);
        if (kayit == null) return;
        for (String parca : kayit.split(",")) {
            int ayrac = parca.lastIndexOf(':');
            if (ayrac < 0) continue;
            try {
                al(p, parca.substring(0, ayrac), new Verilen(Integer.parseInt(parca.substring(ayrac + 1)), null, tick));
            } catch (NumberFormatException e) {
                plugin.getLogger().warning(p.getName() + " için geçersiz efekt kaydı atlandı: " + parca);
            }
        }
        veri.remove(isaret);
    }
}
