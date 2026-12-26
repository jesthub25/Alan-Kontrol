package com.alankontrol.gui;

import com.alankontrol.AlanKontrol;
import com.alankontrol.util.Mesajlar;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Tüm menülerin tabanı: slot → eylem eşlemesi ve eşya oluşturma. */
public abstract class Menu {

    protected final AlanKontrol plugin;
    protected final Player oyuncu;
    private final Inventory envanter;
    private final Map<Integer, Consumer<ClickType>> eylemler = new HashMap<>();

    protected Menu(AlanKontrol plugin, Player oyuncu, int satir, String baslik) {
        this.plugin = plugin;
        this.oyuncu = oyuncu;
        this.envanter = Bukkit.createInventory(null, satir * 9, Mesajlar.renk(baslik));
    }

    /** Menü içeriğini baştan yerleştirir. */
    protected abstract void ciz();

    /** Menünün gösterdiği veri hâlâ duruyor mu? (ör. alan bu sırada silindiyse false) */
    protected boolean gecerli() { return true; }

    /** Oyuncu kendi envanterindeki bir eşyaya tıkladı. */
    protected void kendiEnvanterineTikladi(ItemStack esya) {}

    public final void ac() { plugin.getMenuler().ac(this); }

    protected final void yenile() {
        envanter.clear();
        eylemler.clear();
        ciz();
    }

    protected final void koy(int slot, ItemStack esya, Consumer<ClickType> eylem) {
        envanter.setItem(slot, esya);
        if (eylem != null) eylemler.put(slot, eylem);
    }

    protected final void koy(int slot, ItemStack esya) { koy(slot, esya, null); }

    final void tiklandi(int slot, ClickType tur) {
        Consumer<ClickType> eylem = eylemler.get(slot);
        if (eylem != null) eylem.accept(tur);
    }

    final Inventory getEnvanter() { return envanter; }
    final Player getOyuncu()      { return oyuncu; }

    // ───────── Eşya oluşturma ─────────

    protected static ItemStack esya(Material tur, String isim, String... aciklama) {
        return esya(new ItemStack(tur), isim, Arrays.asList(aciklama));
    }

    /** @param isim null ise eşyanın oyuncunun dilindeki kendi adı görünür */
    protected static ItemStack esya(ItemStack esya, String isim, List<String> aciklama) {
        ItemMeta meta = esya.getItemMeta();
        if (meta == null) return esya;
        if (isim != null) meta.setDisplayName(Mesajlar.renk(isim));
        List<String> satirlar = new ArrayList<>(aciklama.size());
        for (String s : aciklama) satirlar.add(Mesajlar.renk(s));
        meta.setLore(satirlar);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        esya.setItemMeta(meta);
        return esya;
    }
}
