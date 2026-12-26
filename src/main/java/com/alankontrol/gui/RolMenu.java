package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.hooks.LuckPermsHook;
import com.alankontrol.manager.AlanManager;
import com.alankontrol.models.Alan;
import com.alankontrol.models.AlanKural;
import com.alankontrol.models.AlanYetki;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** LuckPerms rolü seçimi: bir yetkinin izinli rolleri veya alanın üye rolleri. */
public final class RolMenu extends SayfaliMenu<String> {

    private final Alan alan;
    /** null → alanın üye rolleri düzenleniyor */
    private final AlanYetki yetki;

    public RolMenu(AlanKontrol plugin, Player oyuncu, Alan alan, AlanYetki yetki) {
        super(plugin, oyuncu, yetki == null ? "&8Üye roller" : "&8" + yetki.getBaslik() + ": izinli roller",
                new AlanMenu(plugin, oyuncu, alan));
        this.alan = alan;
        this.yetki = yetki;
    }

    @Override
    protected boolean gecerli() {
        return plugin.getAlanManager().getAlan(alan.getIsim()) == alan;
    }

    private Set<String> secililer() {
        return yetki == null ? alan.getUyeRolleri() : alan.getKural(yetki).getRoller();
    }

    @Override
    List<String> ogeler() {
        // Seçili ama LuckPerms'ten silinmiş roller de görünsün ki kaldırılabilsin
        Set<String> hepsi = new TreeSet<>(LuckPermsHook.roller());
        hepsi.addAll(secililer());
        return new ArrayList<>(hepsi);
    }

    @Override
    ItemStack gorunum(String rol) {
        boolean secili = secililer().contains(rol);
        return esya(secili ? Material.LIME_DYE : Material.GRAY_DYE,
                (secili ? "&a✔ " : "&7○ ") + rol,
                secili ? "&cÇıkarmak için tıkla" : "&eİzin vermek için tıkla");
    }

    @Override
    void secildi(String rol, ClickType tur) {
        AlanManager manager = plugin.getAlanManager();
        boolean secili = secililer().contains(rol);
        if (yetki == null) {
            if (secili) manager.uyeRolSil(alan, rol);
            else manager.uyeRolEkle(alan, rol);
        } else {
            AlanKural kural = alan.getKural(yetki);
            manager.kuralAyarla(alan, yetki, secili ? kural.rolSil(rol) : kural.rolEkle(rol));
        }
        yenile();
    }

    @Override
    void altSatir() {
        if (LuckPermsHook.aktif()) {
            koy(49, esya(Material.OAK_SIGN, "&eNasıl çalışır?",
                    yetki == null ? "&7Seçili roller alandaki yasaklardan etkilenmez."
                            : "&7Rol seçilince bu yetki yalnızca",
                    yetki == null ? "" : "&7seçili rollere ve üyelere açık olur.",
                    "&7Üst rollerin miras aldığı roller de sayılır."));
        } else {
            koy(49, esya(Material.BARRIER, "&cLuckPerms bulunamadı",
                    "&7Rol listesi alınamıyor. Elle eklemek için:",
                    "&f/alan rol " + alan.getIsim() + " " + (yetki == null ? "uye" : yetki.getKonfig()) + " ekle <rol>"));
        }
    }
}
