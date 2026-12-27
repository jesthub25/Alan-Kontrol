package com.alankontrol.commands;

import com.alankontrol.AlanKontrol;
import com.alankontrol.gui.AlanListeMenu;
import com.alankontrol.gui.AlanMenu;
import com.alankontrol.hooks.LuckPermsHook;
import com.alankontrol.hooks.WorldEditHook;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanEfekt;
import com.alankontrol.models.AlanKural;
import com.alankontrol.models.AlanYetki;
import com.alankontrol.models.BlokEsleme;
import com.alankontrol.models.BlokKategori;
import com.alankontrol.models.YetkiDurumu;
import com.alankontrol.util.Mesajlar;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** /alan komutu — tüm alt komutlar buradan yönetilir. */
public final class AlanCommand implements CommandExecutor, TabCompleter {

    private static final List<String> ALT_KOMUTLAR = Arrays.asList(
            "olustur", "sil", "gui", "yetki", "blok", "rol", "uye", "efekt", "oncelik",
            "duzenle", "bilgi", "liste", "bypass", "reload");
    private static final List<String> DURUMLAR = Arrays.asList("izinver", "izinverme", "bos");

    /** Nokta YAML yolunu bozar; boşluk ve % placeholder'da kullanılamaz. */
    private static final Pattern GECERLI_ISIM = Pattern.compile("[\\p{L}\\p{N}_-]{1,32}");

    private final AlanKontrol plugin;
    private final AlanManager manager;
    private final Mesajlar mesajlar;

    public AlanCommand(AlanKontrol plugin) {
        this.plugin = plugin;
        this.manager = plugin.getAlanManager();
        this.mesajlar = plugin.getMesajlar();
    }

    // ═══════════════════════════════════════════════════════
    //  onCommand
    // ═══════════════════════════════════════════════════════

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String alt = args.length == 0 ? "" : altKomut(args[0]);
        boolean listeYetkisi = alt.equals("liste") && sender.hasPermission("alankontrol.oyuncu");
        if (!sender.hasPermission("alankontrol.admin") && !listeYetkisi) {
            mesajlar.gonder(sender, "yetki-yok");
            return true;
        }

        switch (alt) {
            case "olustur": cmdOlustur(sender, args); break;
            case "sil":     cmdSil(sender, args); break;
            case "gui":     cmdGui(sender, args); break;
            case "yetki":   cmdYetki(sender, args); break;
            case "blok":    cmdBlok(sender, args); break;
            case "rol":     cmdRol(sender, args); break;
            case "uye":     cmdUye(sender, args); break;
            case "efekt":   cmdEfekt(sender, args); break;
            case "oncelik": cmdOncelik(sender, args); break;
            case "duzenle": cmdDuzenle(sender, args); break;
            case "bilgi":   cmdBilgi(sender, args); break;
            case "liste":   cmdListe(sender); break;
            case "bypass":  cmdBypass(sender); break;
            case "reload":
                plugin.reload();
                mesajlar.gonder(sender, "reload-tamam", "sayi", String.valueOf(manager.getAlanSayisi()));
                break;
            default:        yardimGoster(sender);
        }
        return true;
    }

    private static String altKomut(String girilen) {
        String s = girilen.toLowerCase(Locale.ROOT);
        switch (s) {
            case "create":                  return "olustur";
            case "delete": case "remove":   return "sil";
            case "menu":                    return "gui";
            case "perm": case "permission": return "yetki";
            case "edit": case "set":        return "duzenle";
            case "list":                    return "liste";
            case "effect":                  return "efekt";
            case "info":                    return "bilgi";
            case "rl":                      return "reload";
            default:                        return s;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Alt komutlar
    // ═══════════════════════════════════════════════════════

    private void cmdOlustur(CommandSender sender, String[] args) {
        Player p = oyuncuGerekli(sender);
        if (p == null) return;
        if (args.length < 2) {
            kullanim(sender, "olustur <isim>");
            return;
        }
        String isim = args[1];
        if (!GECERLI_ISIM.matcher(isim).matches()) {
            mesajlar.gonder(sender, "isim-gecersiz", "alan", isim);
            return;
        }
        if (manager.getAlan(isim) != null) {
            mesajlar.gonder(sender, "alan-zaten-var", "alan", isim);
            return;
        }
        Alan.Nokta[] secim = WorldEditHook.getSecim(p);
        if (secim == null) {
            mesajlar.gonder(sender, "secim-yok");
            return;
        }

        Alan alan = new Alan(isim, p.getWorld().getName(), secim[0], secim[1]);
        manager.alanOlustur(alan);
        mesajlar.gonder(sender, "alan-olusturuldu", "alan", isim);
        yaz(sender, "&7Pos1: &f" + alan.getPos1() + " &7Pos2: &f" + alan.getPos2());
        if (plugin.getConfig().getBoolean("ayarlar.olusturunca-gui-ac", true)) new AlanMenu(plugin, p, alan).ac();
    }

    private void cmdSil(CommandSender sender, String[] args) {
        Alan alan = alanBul(sender, args, "sil <alan>");
        if (alan == null) return;
        manager.alanSil(alan);
        mesajlar.gonder(sender, "alan-silindi", "alan", alan.getIsim());
    }

    private void cmdGui(CommandSender sender, String[] args) {
        Player p = oyuncuGerekli(sender);
        if (p == null) return;
        if (args.length < 2) {
            new AlanListeMenu(plugin, p).ac();
            return;
        }
        Alan alan = alanBul(sender, args, "gui [alan]");
        if (alan != null) new AlanMenu(plugin, p, alan).ac();
    }

    /** /alan yetki <alan> [yetki] [izinver|izinverme|bos] */
    private void cmdYetki(CommandSender sender, String[] args) {
        Alan alan = alanBul(sender, args, "yetki <alan> [yetki] [izinver|izinverme|bos]");
        if (alan == null) return;
        if (args.length == 2) {
            bilgiGoster(sender, alan);
            return;
        }
        AlanYetki yetki = yetkiBul(sender, args[2]);
        if (yetki == null) return;
        if (args.length == 3) {
            yaz(sender, kuralSatiri(alan, yetki));
            return;
        }
        String durumAdi = args[3].toLowerCase(Locale.ROOT);
        if (!DURUMLAR.contains(durumAdi)) {
            yaz(sender, "&cGeçersiz durum: &e" + args[3] + " &c(izinver, izinverme veya bos yazın)");
            return;
        }
        YetkiDurumu durum = YetkiDurumu.fromKonfig(durumAdi);
        manager.kuralAyarla(alan, yetki, alan.getKural(yetki).durumIle(durum));
        yetkiGuncellendi(sender, alan, yetki);
    }

    /** /alan blok <alan> <kir|koy|interact|hepsi> <ekle|sil|temizle|liste> [blok|#grup|el]... */
    private void cmdBlok(CommandSender sender, String[] args) {
        String kullanim = "blok <alan> <kir|koy|interact|kirkoy> <ekle|sil|temizle|liste> [blok|#grup|el]";
        Alan alan = alanBul(sender, args, kullanim);
        if (alan == null) return;
        if (args.length < 4) {
            kullanim(sender, kullanim);
            return;
        }

        List<AlanYetki> yetkiler;
        if (args[2].equalsIgnoreCase("kirkoy")) {
            yetkiler = Arrays.asList(AlanYetki.KIR, AlanYetki.KOY);
        } else {
            AlanYetki yetki = yetkiBul(sender, args[2]);
            if (yetki == null) return;
            if (!yetki.blokDestekli()) {
                yaz(sender, "&cBu yetkide blok listesi yok. kir, koy, interact veya kirkoy yazın.");
                return;
            }
            yetkiler = Arrays.asList(yetki);
        }

        String islem = args[3].toLowerCase(Locale.ROOT);
        Collection<Material> bloklar = Collections.emptySet();
        if (islem.equals("ekle") || islem.equals("sil")) {
            if (args.length < 5) {
                kullanim(sender, kullanim);
                return;
            }
            bloklar = new ArrayList<>();
            for (String girdi : Arrays.copyOfRange(args, 4, args.length)) {
                Collection<Material> bulunan = bloklariCoz(sender, girdi);
                if (bulunan.isEmpty()) {
                    mesajlar.gonder(sender, "blok-gecersiz", "blok", girdi);
                    return;
                }
                bloklar.addAll(bulunan);
            }
        }

        for (AlanYetki yetki : yetkiler) {
            AlanKural kural = alan.getKural(yetki);
            switch (islem) {
                case "ekle":    manager.kuralAyarla(alan, yetki, kural.blokEkle(bloklar)); break;
                case "sil":     manager.kuralAyarla(alan, yetki, kural.blokSil(bloklar)); break;
                case "temizle": manager.kuralAyarla(alan, yetki, kural.blokSil(kural.getBloklar())); break;
                case "liste":
                    yaz(sender, "&f" + yetki.getKonfig() + "&7: &a" + (kural.getBloklar().isEmpty() ? "&7(liste boş)"
                            : String.join("&7, &a", kural.getBloklar().stream().map(AlanCommand::kucuk).collect(Collectors.toList()))));
                    continue;
                default:
                    kullanim(sender, kullanim);
                    return;
            }
            yetkiGuncellendi(sender, alan, yetki);
        }
    }

    private Collection<Material> bloklariCoz(CommandSender sender, String girdi) {
        if (girdi.startsWith("#")) {
            BlokKategori k = BlokKategori.fromKonfig(girdi.substring(1));
            return k == null ? Collections.emptySet() : k.getBloklar();
        }
        Material m = girdi.equalsIgnoreCase("el") && sender instanceof Player
                ? ((Player) sender).getInventory().getItemInMainHand().getType()
                : Material.matchMaterial(girdi);
        return m != null && BlokEsleme.eklenebilir(m) ? Collections.singleton(m) : Collections.emptySet();
    }

    /** /alan rol <alan> <yetki|uye> <ekle|sil> <rol> */
    private void cmdRol(CommandSender sender, String[] args) {
        String kullanim = "rol <alan> <yetki|uye> <ekle|sil> <rol>";
        Alan alan = alanBul(sender, args, kullanim);
        if (alan == null) return;
        boolean ekle = args.length >= 5 && args[3].equalsIgnoreCase("ekle");
        if (args.length < 5 || (!ekle && !args[3].equalsIgnoreCase("sil"))) {
            kullanim(sender, kullanim);
            return;
        }
        String rol = args[4].toLowerCase(Locale.ROOT);
        List<String> bilinen = LuckPermsHook.roller();
        if (ekle && !bilinen.isEmpty() && !bilinen.contains(rol)) {
            mesajlar.gonder(sender, "rol-yok", "rol", rol);
            return;
        }

        if (args[2].equalsIgnoreCase("uye")) {
            if (ekle) manager.uyeRolEkle(alan, rol);
            else manager.uyeRolSil(alan, rol);
            mesajlar.gonder(sender, ekle ? "uye-eklendi" : "uye-silindi", "alan", alan.getIsim(), "uye", rol);
            return;
        }
        AlanYetki yetki = yetkiBul(sender, args[2]);
        if (yetki == null) return;
        if (yetki.cevresel()) {
            yaz(sender, "&cÇevre kuralları oyuncudan bağımsızdır, rol eklenemez.");
            return;
        }
        AlanKural kural = alan.getKural(yetki);
        manager.kuralAyarla(alan, yetki, ekle ? kural.rolEkle(rol) : kural.rolSil(rol));
        yetkiGuncellendi(sender, alan, yetki);
    }

    /** /alan uye <alan> <ekle|sil> <oyuncu> */
    private void cmdUye(CommandSender sender, String[] args) {
        String kullanim = "uye <alan> <ekle|sil> <oyuncu>";
        Alan alan = alanBul(sender, args, kullanim);
        if (alan == null) return;
        boolean ekle = args.length >= 4 && args[2].equalsIgnoreCase("ekle");
        if (args.length < 4 || (!ekle && !args[2].equalsIgnoreCase("sil"))) {
            kullanim(sender, kullanim);
            return;
        }

        String isim = args[3];
        Player cevrimici = Bukkit.getPlayerExact(isim);
        if (cevrimici != null) {
            uyeUygula(sender, alan, cevrimici.getUniqueId(), cevrimici.getName(), ekle);
            return;
        }
        // Çevrimdışı oyuncu sorgusu Mojang'a gidebilir; ana thread'i bekletmemeli.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            @SuppressWarnings("deprecation")
            OfflinePlayer p = Bukkit.getOfflinePlayer(isim);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (ekle && !p.hasPlayedBefore()) mesajlar.gonder(sender, "oyuncu-yok", "oyuncu", isim);
                else uyeUygula(sender, alan, p.getUniqueId(), isim, ekle);
            });
        });
    }

    private void uyeUygula(CommandSender sender, Alan alan, UUID id, String isim, boolean ekle) {
        if (ekle) manager.uyeEkle(alan, id);
        else if (!manager.uyeSil(alan, id)) {
            mesajlar.gonder(sender, "oyuncu-yok", "oyuncu", isim);
            return;
        }
        mesajlar.gonder(sender, ekle ? "uye-eklendi" : "uye-silindi", "alan", alan.getIsim(), "uye", isim);
    }

    /** /alan efekt <alan> <ekle|sil|temizle|liste> [efekt] [seviye] */
    private void cmdEfekt(CommandSender sender, String[] args) {
        String kullanim = "efekt <alan> <ekle|sil|temizle|liste> [efekt] [seviye]";
        Alan alan = alanBul(sender, args, kullanim);
        if (alan == null) return;
        String islem = args.length < 3 ? "liste" : args[2].toLowerCase(Locale.ROOT);

        if (islem.equals("liste")) {
            yaz(sender, "&f" + alan.getIsim() + "&7 efektleri: " + efektMetni(alan));
            return;
        }
        if (islem.equals("temizle")) {
            manager.efektleriTemizle(alan);
            mesajlar.gonder(sender, "efektler-temizlendi", "alan", alan.getIsim());
            return;
        }
        if (args.length < 4 || (!islem.equals("ekle") && !islem.equals("sil"))) {
            kullanim(sender, kullanim);
            return;
        }

        String efekt = AlanEfekt.normallestir(args[3]);
        boolean ekle = islem.equals("ekle");
        if (ekle ? AlanEfekt.tur(efekt) == null : alan.getEfektSeviyesi(efekt) == 0) {
            mesajlar.gonder(sender, "efekt-gecersiz", "efekt", args[3]);
            return;
        }
        if (!ekle) {
            manager.efektAyarla(alan, efekt, 0);
            mesajlar.gonder(sender, "efekt-silindi", "alan", alan.getIsim(), "efekt", AlanEfekt.baslik(efekt));
            return;
        }

        int seviye = 1;
        if (args.length >= 5) {
            try {
                seviye = Integer.parseInt(args[4]);
            } catch (NumberFormatException e) {
                seviye = 0;
            }
            if (seviye < 1 || seviye > AlanEfekt.EN_YUKSEK_SEVIYE) {
                mesajlar.gonder(sender, "seviye-gecersiz",
                        "sayi", args[4], "en-yuksek", String.valueOf(AlanEfekt.EN_YUKSEK_SEVIYE));
                return;
            }
        }
        manager.efektAyarla(alan, efekt, seviye);
        mesajlar.gonder(sender, "efekt-ayarlandi",
                "alan", alan.getIsim(), "efekt", AlanEfekt.baslik(efekt), "sayi", String.valueOf(seviye));
    }

    private static String efektMetni(Alan alan) {
        if (alan.getEfektler().isEmpty()) return "&7-";
        return alan.getEfektler().entrySet().stream()
                .map(e -> "&f" + AlanEfekt.baslik(e.getKey()) + " &b" + e.getValue())
                .collect(Collectors.joining("&7, "));
    }

    private void cmdOncelik(CommandSender sender, String[] args) {
        Alan alan = alanBul(sender, args, "oncelik <alan> <sayı>");
        if (alan == null) return;
        if (args.length < 3) {
            yaz(sender, "&7" + alan.getIsim() + " önceliği: &f" + alan.getOncelik());
            return;
        }
        try {
            manager.oncelikAyarla(alan, Integer.parseInt(args[2]));
            mesajlar.gonder(sender, "oncelik-guncellendi", "alan", alan.getIsim(), "sayi", args[2]);
        } catch (NumberFormatException e) {
            mesajlar.gonder(sender, "sayi-gecersiz", "sayi", args[2]);
        }
    }

    /** /alan duzenle <alan> secim  |  /alan duzenle <alan> <pos1|pos2> <x> <y> <z> */
    private void cmdDuzenle(CommandSender sender, String[] args) {
        String kullanim = "duzenle <alan> <secim | pos1|pos2 <x> <y> <z>>";
        Alan alan = alanBul(sender, args, kullanim);
        if (alan == null) return;

        if (args.length == 3 && args[2].equalsIgnoreCase("secim")) {
            Player p = oyuncuGerekli(sender);
            if (p == null) return;
            Alan.Nokta[] secim = WorldEditHook.getSecim(p);
            if (secim == null) {
                mesajlar.gonder(sender, "secim-yok");
            } else if (!p.getWorld().getName().equals(alan.getWorld())) {
                yaz(sender, "&cSeçim alanın dünyasında değil: &e" + alan.getWorld());
            } else {
                manager.sinirAyarla(alan, secim[0], secim[1]);
                mesajlar.gonder(sender, "alan-guncellendi", "alan", alan.getIsim(), "pos", "pos1/pos2");
            }
            return;
        }

        String pos = args.length < 6 ? "" : args[2].toLowerCase(Locale.ROOT);
        if (!pos.equals("pos1") && !pos.equals("pos2")) {
            kullanim(sender, kullanim);
            return;
        }
        try {
            Alan.Nokta n = new Alan.Nokta(koordinat(args[3]), koordinat(args[4]), koordinat(args[5]));
            if (pos.equals("pos1")) manager.sinirAyarla(alan, n, alan.getPos2());
            else manager.sinirAyarla(alan, alan.getPos1(), n);
            mesajlar.gonder(sender, "alan-guncellendi", "alan", alan.getIsim(), "pos", pos);
        } catch (NumberFormatException e) {
            mesajlar.gonder(sender, "pozisyon-gecersiz");
        }
    }

    /** Dünya sınırı dışındaki değerler (NaN ve sonsuz dahil) reddedilir. */
    private static int koordinat(String s) {
        double d = Double.parseDouble(s);
        if (!(Math.abs(d) <= 30_000_000)) throw new NumberFormatException(s);
        return (int) Math.floor(d);
    }

    private void cmdBilgi(CommandSender sender, String[] args) {
        if (args.length >= 2 || !(sender instanceof Player)) {
            Alan alan = alanBul(sender, args, "bilgi [alan]");
            if (alan != null) bilgiGoster(sender, alan);
            return;
        }
        List<Alan> alanlar = manager.getAlanlarAtLocation(((Player) sender).getLocation());
        if (alanlar.isEmpty()) yaz(sender, "&7Bulunduğunuz yerde alan yok.");
        for (Alan alan : alanlar) bilgiGoster(sender, alan);
    }

    private void cmdListe(CommandSender sender) {
        if (manager.getAlanSayisi() == 0) {
            yaz(sender, "&7Henüz alan oluşturulmamış.");
            return;
        }
        yaz(sender, "&8=== &bAlan Listesi &8===");
        for (String isim : manager.getIsimler()) {
            yaz(sender, "&7• &f" + isim + " &8(&b" + manager.getOyuncuSayisi(isim) + "&8 oyuncu) &7Dünya: &f"
                    + manager.getAlan(isim).getWorld());
        }
    }

    private void cmdBypass(CommandSender sender) {
        Player p = oyuncuGerekli(sender);
        if (p != null) mesajlar.gonder(sender, manager.bypassDegistir(p) ? "bypass-acik" : "bypass-kapali");
    }

    // ═══════════════════════════════════════════════════════
    //  Tab complete
    // ═══════════════════════════════════════════════════════

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission("alankontrol.admin")) {
            return args.length == 1 && sender.hasPermission("alankontrol.oyuncu")
                    ? Arrays.asList("liste") : Collections.emptyList();
        }
        String filtre = args[args.length - 1].toLowerCase(Locale.ROOT);
        return oneriler(args).stream()
                .filter(s -> s.toLowerCase(Locale.ROOT).startsWith(filtre))
                .sorted().collect(Collectors.toList());
    }

    private List<String> oneriler(String[] args) {
        if (args.length == 1) return ALT_KOMUTLAR;
        String alt = altKomut(args[0]);
        if (args.length == 2) {
            return ALT_KOMUTLAR.contains(alt) && !Arrays.asList("olustur", "liste", "reload", "bypass").contains(alt)
                    ? manager.getIsimler() : Collections.emptyList();
        }

        switch (alt) {
            case "yetki":
                if (args.length == 3) return Arrays.asList(AlanYetki.konfigIsimleri());
                if (args.length == 4) return DURUMLAR;
                break;
            case "blok":
                if (args.length == 3) return Arrays.asList("kir", "koy", "interact", "kirkoy");
                if (args.length == 4) return Arrays.asList("ekle", "sil", "temizle", "liste");
                if (args[3].equalsIgnoreCase("ekle") || args[3].equalsIgnoreCase("sil")) return blokOnerileri();
                break;
            case "rol":
                if (args.length == 3) {
                    List<String> l = new ArrayList<>(Arrays.asList("uye"));
                    for (AlanYetki y : AlanYetki.values()) if (!y.cevresel()) l.add(y.getKonfig());
                    return l;
                }
                if (args.length == 4) return Arrays.asList("ekle", "sil");
                if (args.length == 5) return LuckPermsHook.roller();
                break;
            case "uye":
                if (args.length == 3) return Arrays.asList("ekle", "sil");
                if (args.length == 4) return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
                break;
            case "efekt":
                if (args.length == 3) return Arrays.asList("ekle", "sil", "temizle", "liste");
                if (args.length == 4 && args[2].equalsIgnoreCase("ekle")) return AlanEfekt.adlar();
                if (args.length == 4 && args[2].equalsIgnoreCase("sil")) {
                    Alan a = manager.getAlan(args[1]);
                    if (a != null) return new ArrayList<>(a.getEfektler().keySet());
                }
                if (args.length == 5 && args[2].equalsIgnoreCase("ekle")) return Arrays.asList("1", "2", "3", "4", "5");
                break;
            case "duzenle":
                if (args.length == 3) return Arrays.asList("pos1", "pos2", "secim");
                Alan alan = manager.getAlan(args[1]);
                if (alan == null || args.length > 6 || args[2].equalsIgnoreCase("secim")) break;
                Alan.Nokta n = args[2].equalsIgnoreCase("pos2") ? alan.getPos2() : alan.getPos1();
                return Arrays.asList(String.valueOf(args.length == 4 ? n.x() : args.length == 5 ? n.y() : n.z()));
            default:
                break;
        }
        return Collections.emptyList();
    }

    private static List<String> blokOnerileri;

    private static List<String> blokOnerileri() {
        if (blokOnerileri == null) {
            List<String> l = new ArrayList<>();
            l.add("el");
            for (BlokKategori k : BlokKategori.values()) l.add("#" + k.getKonfig());
            for (Material m : Material.values()) {
                if (!m.name().startsWith("LEGACY_") && BlokEsleme.kanonik(m) == m && BlokEsleme.eklenebilir(m)) {
                    l.add(kucuk(m));
                }
            }
            blokOnerileri = l;
        }
        return blokOnerileri;
    }

    // ═══════════════════════════════════════════════════════
    //  Yardımcı metodlar
    // ═══════════════════════════════════════════════════════

    private Alan alanBul(CommandSender sender, String[] args, String kullanim) {
        if (args.length < 2) {
            kullanim(sender, kullanim);
            return null;
        }
        Alan alan = manager.getAlan(args[1]);
        if (alan == null) mesajlar.gonder(sender, "alan-yok", "alan", args[1]);
        return alan;
    }

    private AlanYetki yetkiBul(CommandSender sender, String ad) {
        AlanYetki yetki = AlanYetki.fromKonfig(ad);
        if (yetki == null) {
            yaz(sender, "&cGeçersiz yetki: &e" + ad);
            yaz(sender, "&7Geçerli yetkiler: &f" + String.join("&7, &f", AlanYetki.konfigIsimleri()));
        }
        return yetki;
    }

    private Player oyuncuGerekli(CommandSender sender) {
        if (sender instanceof Player) return (Player) sender;
        mesajlar.gonder(sender, "konsol-engel");
        return null;
    }

    private void bilgiGoster(CommandSender sender, Alan alan) {
        yaz(sender, "&8=== &b" + alan.getIsim() + " &8===");
        yaz(sender, "&7Dünya: &f" + alan.getWorld() + " &7Köşeler: &f" + alan.getPos1() + " &8→ &f" + alan.getPos2());
        yaz(sender, "&7Öncelik: &f" + alan.getOncelik() + " &7Üye: &f" + alan.getUyeler().size()
                + " &7Üye rolleri: &f" + (alan.getUyeRolleri().isEmpty() ? "-" : String.join(", ", alan.getUyeRolleri())));
        yaz(sender, "&7Efektler: " + efektMetni(alan));
        for (AlanYetki yetki : AlanYetki.values()) yaz(sender, kuralSatiri(alan, yetki));
    }

    private static String kuralSatiri(Alan alan, AlanYetki yetki) {
        AlanKural kural = alan.getKural(yetki);
        StringBuilder sb = new StringBuilder("  &7").append(yetki.getKonfig()).append(" &8→ ").append(durum(kural));
        if (!kural.getBloklar().isEmpty()) sb.append(" &7| serbest blok: &f").append(kural.getBloklar().size());
        if (!kural.getRoller().isEmpty()) {
            sb.append(" &7| roller: &f").append(String.join(", ", kural.getRoller()));
        }
        return sb.toString();
    }

    private static String durum(AlanKural kural) {
        switch (kural.getDurum()) {
            case IZINVER:   return "&aizinver";
            case IZINVERME: return "&cizinverme";
            default:        return "&7boş";
        }
    }

    private void yetkiGuncellendi(CommandSender sender, Alan alan, AlanYetki yetki) {
        AlanKural kural = alan.getKural(yetki);
        String ek = kural.getBloklar().isEmpty() && kural.getRoller().isEmpty() ? ""
                : " &7(" + kural.getBloklar().size() + " blok, " + kural.getRoller().size() + " rol hariç)";
        mesajlar.gonder(sender, "yetki-guncellendi",
                "alan", alan.getIsim(), "yetki", yetki.getKonfig(), "durum", durum(kural) + ek);
    }

    private static String kucuk(Material m) {
        return m.name().toLowerCase(Locale.ROOT);
    }

    private void kullanim(CommandSender sender, String metin) {
        yaz(sender, "&cKullanım: /alan " + metin);
    }

    private static void yaz(CommandSender sender, String metin) {
        sender.sendMessage(Mesajlar.renk(metin));
    }

    private void yardimGoster(CommandSender sender) {
        yaz(sender, "&8=== &bAlanKontrol &8===");
        yaz(sender, "&f/alan olustur &7<isim> &8— WorldEdit seçiminden alan oluştur");
        yaz(sender, "&f/alan gui &7[alan] &8— Düzenleme menüsü");
        yaz(sender, "&f/alan yetki &7<alan> [yetki] [izinver|izinverme|bos]");
        yaz(sender, "&f/alan blok &7<alan> <kir|koy|interact|kirkoy> <ekle|sil|temizle|liste> [blok|#grup|el]");
        yaz(sender, "&f/alan rol &7<alan> <yetki|uye> <ekle|sil> <rol>");
        yaz(sender, "&f/alan uye &7<alan> <ekle|sil> <oyuncu>");
        yaz(sender, "&f/alan efekt &7<alan> <ekle|sil|temizle|liste> [efekt] [seviye] &8— Girene verilen efektler");
        yaz(sender, "&f/alan oncelik &7<alan> <sayı> &8— İç içe alanlarda karar sırası");
        yaz(sender, "&f/alan duzenle &7<alan> <secim | pos1|pos2 x y z>");
        yaz(sender, "&f/alan bilgi &7[alan] &8— Alanın ayarları");
        yaz(sender, "&f/alan bypass &8— Kuralları kendi üzerinde test et");
        yaz(sender, "&f/alan sil &7<alan> &8| &f/alan liste &8| &f/alan reload");
    }
}
