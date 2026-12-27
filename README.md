# AlanKontrol

WorldEdit/FAWE seçimiyle alan oluşturan, WorldGuard mantığında çalışan Türkçe alan koruma eklentisi.
Hangi blokların kırılıp konulabileceği, hangi LuckPerms rollerinin girebileceği gibi ayarlar oyun içi menüden yapılır.

## Kurulum

1. `AlanKontrol.jar` dosyasını `plugins` klasörüne koyun.
2. Sunucuyu yeniden başlatın.

### Güncelleme

Yeni `AlanKontrol.jar` dosyasını eskisinin üzerine yazıp sunucuyu yeniden başlatın. `plugins/AlanKontrol` klasörünü **silmeyin**:

- Alanlarınız (`alanlar.yml`) olduğu gibi kullanılır.
- `config.yml` içindeki ayarlarınız ve yorumlarınız korunur, yalnızca yeni sürümde eklenen satırlar yerleştirilir. Eski hali `config.yedek.yml` olarak saklanır.

3.0.0 ve öncesinin jar adında sürüm numarası vardı (`AlanKontrol-3.0.0.jar`). O sürümlerden geçerken eski **jar** dosyasını bir kereliğine silin, yoksa iki sürüm birden yüklenmeye çalışır.

**Gerekenler:** Spigot/Paper 1.16 – 1.21.x, Java 8+ (sunucunuzun kullandığı sürüm yeterli), WorldEdit 7.2+ veya FastAsyncWorldEdit.
**İsteğe bağlı:** LuckPerms (menüde rol listesi), PlaceholderAPI.

Tek jar tüm bu sürümlerde kullanılır. Otomatik testler sahte (mock) sunucu üzerinde Paper 1.21.11 API'si ile çalışır.

v2'den geçişte `config.yml` içindeki alanlar otomatik olarak `alanlar.yml` dosyasına taşınır.

## Hızlı örnek: sadece tahta kırılıp konulabilsin

1. `//wand` ile iki köşeyi seçin, `/alan olustur arena` yazın. Menü açılır.
   Yeni alanda blok kırma, koyma ve etkileşim üye olmayanlara kapalı gelir.
2. **Blok Kırma** simgesine **Shift + tık** yapın.
3. Envanterinizdeki tahtaya tıklayın (veya **Hazır gruplar → Tahtalar**).
4. **Blok Koyma için de ekle** düğmesine basın.

Listede olmayan her blok yasak kalır, tek tek ayarlamanız gerekmez.

Komutla aynısı: `/alan blok arena kirkoy ekle #tahta`

## Örnek: alana sadece VIP girebilsin

Menüde **Giriş** simgesine **sağ tıklayıp** `vip` rolünü seçin veya:

```
/alan rol arena gir ekle vip
```

## Örnek: alana giren Hız 2 alsın

Menüde **Alan efektleri** simgesine tıklayın, **Hız**'a iki kez sol tıklayın veya:

```
/alan efekt arena ekle speed 2
```

- Efekt alana giren herkese verilir, alandan çıkınca gider. Oyundan çıkma, ölme, ışınlanma ve alanın silinmesi de çıkış sayılır.
- Bir alana birden fazla efekt eklenebilir, seviye 1 ile 100 arasıdır.
- Oyuncunun kendi iksiri kaybolmaz: daha güçlüyse dokunulmaz, daha zayıfsa çıkışta kalan süresiyle geri verilir.
- Alandayken süt içmek efekti kalıcı olarak silmez, yarım saniye içinde geri gelir.
- Anlık can, anlık hasar ve uğursuzluk efektleri seçilemez.

## Komutlar

| Komut | Açıklama |
|---|---|
| `/alan olustur <isim>` | WorldEdit seçiminden alan oluşturur |
| `/alan gui [alan]` | Düzenleme menüsü |
| `/alan yetki <alan> [yetki] [izinver\|izinverme\|bos]` | Yetki durumu. `bos` o yetkinin blok ve rol listesini de siler |
| `/alan blok <alan> <kir\|koy\|interact\|kirkoy> <ekle\|sil\|temizle\|liste> [blok\|#grup\|el]` | Serbest bloklar |
| `/alan rol <alan> <yetki\|uye> <ekle\|sil> <rol>` | LuckPerms rolüne izin verir veya üye yapar |
| `/alan uye <alan> <ekle\|sil> <oyuncu>` | Üye oyuncular |
| `/alan efekt <alan> <ekle\|sil\|temizle\|liste> [efekt] [seviye]` | Alana girenlere verilen efektler |
| `/alan oncelik <alan> <sayı>` | İç içe alanlarda karar sırası |
| `/alan duzenle <alan> <secim \| pos1\|pos2 x y z>` | Sınırları değiştirir |
| `/alan bilgi [alan]` | Alanın (veya bulunduğunuz yerin) ayarları |
| `/alan bypass` | Yöneticinin muafiyetini açar/kapatır, kuralları kendi üzerinizde denemek için |
| `/alan sil <alan>`, `/alan liste`, `/alan reload` | |

Blok grupları: `#tahta #kutuk #yaprak #toprak #tas #cevher #yun #cam #beton #ekin #kapi #dugme #sandik #calisma`

## Yetkiler

| Yetki | Neyi denetler |
|---|---|
| `gir`, `cik` | Alana giriş ve çıkış (yürüme, elytra, araç, ender incisi, ışınlanma) |
| `kir`, `koy` | Blok kırma/koyma, kova, tablo, çerçeve, zırh askısı, vagon |
| `interact` | Sandık, kapı, düğme, köylü vb. kullanma |
| `item` | Eşya atma ve toplama |
| `hasar` | PvP ve mob hasarı (ok, TNT ve evcil hayvanlar dahil) |
| `komut` | Komut kullanımı (`izinli-komutlar` hariç) |
| `patlama`, `ates`, `dis-etki`, `mob-dogma` | Çevre kuralları, oyuncudan bağımsızdır |

### Karar nasıl verilir?

1. Yetki `izinver` ise herkese serbesttir.
2. `izinverme` ise yalnızca şunlar yapabilir: alanın üyeleri, o yetkide izinli roller ve (kırma/koyma/etkileşimde) serbest bloklar için herkes.
3. `bos` ise `config.yml` içindeki `varsayilan-yetkiler` geçerlidir.
4. İç içe alanlarda önceliği yüksek olan karar verir. Öncelik eşitse biri bile yasaklıyorsa yasaktır.

OP'lar ve `alankontrol.admin` / `alankontrol.bypass` yetkisi olanlar kurallardan muaftır.

## İzinler

| İzin | Açıklama |
|---|---|
| `alankontrol.admin` | Tüm komutlar, menüler ve muafiyet (varsayılan: OP) |
| `alankontrol.bypass` | Yalnızca muafiyet |
| `alankontrol.uye.<alan>` | O alanın üyesi sayılır (alan adı küçük harf) |
| `alankontrol.oyuncu` | Yalnızca `/alan liste` |

## Placeholder

`%alankontrol_<alan>%` → alandaki oyuncu sayısı

## Performans

- Alanlar chunk bazlı indekslenir: alan sayısı arttıkça olay başına maliyet artmaz.
- Serbest bloklar bit kümesinde tutulur: listenin uzunluğu kontrol süresini değiştirmez.
- Hiçbir alanın kısıtlamadığı yetkilerin olayları anında geçilir.
- LuckPerms sorgusu yalnızca eylem bir kurala takıldığında yapılır.
- Oyuncu sayısı yalnızca placeholder istendiğinde hesaplanır.
- Kayıtlar toplu ve asenkron yazılır.

## Derleme

```
mvn package
```

Testler için JDK 21 gerekir. Çıktı: `target/AlanKontrol.jar`
