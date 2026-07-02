# LootboxPlugin (Purpur 1.18.2, Java 17) — v1.3.0

## Változások (1.3.0)
- **Helyellenőrzés nyitás előtt**: mielőtt a plugin ténylegesen elfogyasztaná a kézben tartott
  lootbox itemet, leszimulálja (egy ideiglenes, a játékos jelenlegi inventoryjának másolatán),
  hogy a kihúzott jutalmak (a `common-draws` db common + 1 rare, csak az ITEM-típusúak — a
  COMMAND-jutalmak nem foglalnak helyet) elférnének-e. Ha nem fér el minden, a láda **nem**
  nyílik ki, semmi nem fogy el a kézből, és a játékos a `config.yml` →
  `messages.not-enough-space` üzenetét kapja (`&cNincs elég helyed az inventoryban a lootbox
  jutalmainak átvételéhez!`).

## Változások (1.2.0)
- A common pool húzásainak száma mostantól **fix, konfigurálható érték**
  (`config.yml` → `common-draws`, alapból `7`), és **nem a pool méretétől függ**. Vagyis akkor is
  pontosan 7 (vagy amennyire beállítod) húzás történik a common poolból, ha abban 3, 6 vagy 20
  elem van — minden húzás önállóan, a saját %-a szerint súlyozva, visszatevéssel. A rare poolból
  továbbra is mindig pontosan 1 húzás történik. `/lb reload`-dal élőben módosítható.

## Változások (1.1.1)
- **Hibajavítás**: a common pool jutalmai néha a beállított darabszámnál (pl. 6 helyett 10) többször
  kerültek kiosztásra egyetlen nyitásra. Ennek oka az volt, hogy a `PlayerInteractEvent` bizonyos
  esetekben (jellemzően blokk felé nézve jobb-kattintáskor) **kétszer** tüzel egyetlen fizikai
  kattintásra (ismert Bukkit/Spigot/Paper viselkedés). Mostantól van egy rövid (2 tick / ~100ms)
  debounce-védelem játékosonként, ami a duplikált eseményt eldobja, így egy nyitás garantáltan
  csak egyszer fut le. Emellett az item-fogyasztás is védekezőbb lett (explicit visszaírás a
  kézbe), hogy minden szerver-implementáción konzisztensen működjön.

## Változások (1.1.0)
- Új: `/lb reload` — a `config.yml` és a `lootboxes.yml` élőben, szerver-újraindítás nélkül
  újratölthető vele.

## Fordítás (build)

Ehhez a lépéshez internetkapcsolat kell (Maven letölti a Purpur/Paper API-t).

```bash
cd LootboxPlugin
mvn clean package
```

A kész jar itt lesz: `target/LootboxPlugin.jar` — ezt másold a szerver `plugins` mappájába.

Ha a `purpur-api` repo nem érhető el nálad, a `pom.xml`-ben cseréld le a függőséget
`io.papermc.paper:paper-api:1.18.2-R0.1-SNAPSHOT`-ra (a papermc repo már benne van a pom-ban) —
a kód 100%-ban Paper/Spigot API-t használ, Purpur-specifikus osztályt nem hív.

## Parancsok

| Parancs | Jog | Leírás |
|---|---|---|
| `/lb` | - | plugin infó |
| `/lb help` | - | parancslista |
| `/lb create <ID>` | lootbox.admin | új lootbox |
| `/lb setname <ID> <name>` | lootbox.admin | név, `&` és `&#RRGGBB` HEX színekkel |
| `/lb setitem <ID>` | lootbox.admin | kézben tartott item lesz az ikon (NBT megmarad, pl. egyedi fej) |
| `/lb additem <ID> <common\|rare> <percentage> <itemname>` | lootbox.admin | kézben tartott item hozzáadása jutalomként (NBT megmarad) |
| `/lb addcommand <ID> <common\|rare> <percentage> <itemname> <command...>` | lootbox.admin | parancs-jutalom; `%player%` placeholder használható |
| `/lb removeitem <ID> <itemname> <common\|rare>` | lootbox.admin | jutalom törlése |
| `/lb listitems <ID>` | - | jutalmak listázása |
| `/lb give <ID> <player\|all>` | lootbox.admin / lootbox.give | lootbox átadása |
| `/lb reload` | lootbox.admin | `config.yml` és `lootboxes.yml` újratöltése lemezről |

Jogosultságok: `lootbox.admin` (alapból op), `lootbox.give` (alapból op), `lootbox.use` (alapból mindenki).

## Hogyan működik a nyitás

1. A `/lb give` egy olyan itemet ad, amiben egy rejtett `lootbox_id` PersistentDataTag van
   (a `setitem`-mel beállított — vagy alapértelmezett láda — ikonon).
2. Jobb kattintásra a plugin elfogyaszt 1 db-ot ebből az itemből, majd:
   - **fix számú húzás a common poolból** (`config.yml` → `common-draws`, alapból 7 —
     ettől függetlenül, hogy hány elem van ténylegesen a poolban) — minden egyes húzás önállóan,
     a beállított %-ok szerint súlyozva, visszatevéssel történik, tehát ugyanaz a jutalom akár
     többször is kijöhet, ha nagy rá az esélye,
   - **1 húzás a rare poolból** (ugyanígy súlyozva),
   így valósul meg a kettős pool rendszer, ahol mindkét pool külön 100%-ra van súlyozva, és a
   játékos összesen `common-draws` db common + 1 rare jutalmat kap egy nyitásból.
3. Item-jutalom esetén a mentett NBT-vel (voucher, kulcs stb.) pontosan úgy kerül a
   játékos inventoryjába, ahogy `additem`-nél be lett téve.
4. Command-jutalom esetén a konzol lefuttatja a megadott parancsot (`%player%` cserélve).
5. Végül kimegy a chat üzenet.

### Megjegyzés a chat üzenetről

A `config.yml` `messages.open` szekciójában van egy `header`, egy `prize-line` sablon (ez
pontosan `common-draws` alkalommal kerül kiírásra — alapból 7 sor), egy `rare-line` (a
ténylegesen kihúzott rare jutalomra), és egy `footer`. Ízlés szerint szabadon átírható színekkel,
szöveggel a `config.yml`-ben.

Alapértelmezett kimenet a példádnak megfelelően:

```
&6Player&e kinyitott egy &6Legendary Láda&e lootboxot.
&9 > Voucher 1000
&9 > Voucher 500
&9 > VIP Kulcs
&9 > Speed Effekt
&9 > Enchant Könyv
&9 > XP Bottle
&9 > Random Kit
&9 > Legendary Kard
&7Vásárlás > /lootbox
```

A `broadcast-open-message: true` beállítás miatt ez mindenkinek kimegy; `false`-ra állítva
csak a nyitó játékos látja.

## Adattárolás

A lootboxok a `plugins/LootboxPlugin/lootboxes.yml`-ben tárolódnak, az itemek (teljes NBT-vel,
pl. egyedi fejtextúra, lore, enchant, custom model data) Base64-kódolt `ItemStack` szerializációval,
így semmilyen egyedi tag nem vész el.
