# LootboxPlugin (Purpur 1.18.2, Java 17)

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

Jogosultságok: `lootbox.admin` (alapból op), `lootbox.give` (alapból op), `lootbox.use` (alapból mindenki).

## Hogyan működik a nyitás

1. A `/lb give` egy olyan itemet ad, amiben egy rejtett `lootbox_id` PersistentDataTag van
   (a `setitem`-mel beállított — vagy alapértelmezett láda — ikonon).
2. Jobb kattintásra a plugin elfogyaszt 1 db-ot ebből az itemből, majd:
   - **annyi húzás a common poolból, ahány elem van benne** (a te példádban 7 db) — minden
     egyes húzás önállóan, a beállított %-ok szerint súlyozva, visszatevéssel történik, tehát
     ugyanaz a jutalom akár többször is kijöhet, ha nagy rá az esélye,
   - **1 húzás a rare poolból** (ugyanígy súlyozva),
   így valósul meg a kettős pool rendszer, ahol mindkét pool külön 100%-ra van súlyozva, és a
   játékos összesen 7 common + 1 rare jutalmat kap egy nyitásból.
3. Item-jutalom esetén a mentett NBT-vel (voucher, kulcs stb.) pontosan úgy kerül a
   játékos inventoryjába, ahogy `additem`-nél be lett téve.
4. Command-jutalom esetén a konzol lefuttatja a megadott parancsot (`%player%` cserélve).
5. Végül kimegy a chat üzenet.

### Megjegyzés a chat üzenetről

A specifikációban egy fix, 7 common + 1 rare soros példa szerepelt. Mivel a poolok mérete
lootboxonként eltérő lehet, ezt **dinamikussá** tettem: a `config.yml`
`messages.open` szekciójában van egy `header`, egy `prize-line` sablon (ez annyiszor kerül
kiírásra, ahány elem van az adott lootbox common poolban — a te 7 elemes példádnál pont 7 sor
lesz), egy `rare-line` (a ténylegesen kihúzott rare jutalomra), és egy `footer`. Ízlés szerint
szabadon átírható színekkel, szöveggel a `config.yml`-ben.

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
