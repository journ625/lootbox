package hu.lootbox.listener;

import hu.lootbox.LootboxPlugin;
import hu.lootbox.model.Lootbox;
import hu.lootbox.model.LootReward;
import hu.lootbox.util.ItemUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class LootboxListener implements Listener {

    private final LootboxPlugin plugin;

    // Védelem az ismert Bukkit-hiba ellen, ami miatt egyetlen jobb kattintásra a
    // PlayerInteractEvent néha kétszer (ugyanabban a tick-ben, RIGHT_CLICK_BLOCK +
    // RIGHT_CLICK_AIR formában) is lefut ugyanarra a fizikai kattintásra. Enélkül a
    // common pool húzása (és a jutalom kiosztása) duplán történne meg egyetlen nyitásra.
    private final Set<UUID> currentlyOpening = ConcurrentHashMap.newKeySet();

    public LootboxListener(LootboxPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        // Csak a fő kézben tartott itemre reagáljunk, ne fusson le duplán az off-handre is
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack hand = event.getItem();

        if (hand == null || hand.getType() == Material.AIR || !hand.hasItemMeta()) {
            return;
        }

        ItemMeta meta = hand.getItemMeta();
        if (meta == null) return;

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (!pdc.has(plugin.getLootboxKey(), PersistentDataType.STRING)) {
            return;
        }

        // Ez egy lootbox item -> ne engedjük a normál blokk-elhelyezést / interakciót
        event.setCancelled(true);

        if (!player.hasPermission("lootbox.use")) {
            player.sendMessage(ItemUtil.color("&cNincs jogosultságod lootbox nyitásához."));
            return;
        }

        // Dupla esemény elleni védelem: ha ennek a játékosnak épp folyamatban van egy
        // nyitása (pl. a Bukkit duplán tüzelte az eseményt), a második hívást eldobjuk.
        if (!currentlyOpening.add(player.getUniqueId())) {
            return;
        }

        try {
            String id = pdc.get(plugin.getLootboxKey(), PersistentDataType.STRING);
            Lootbox box = plugin.getLootboxManager().getLootbox(id);

            if (box == null) {
                player.sendMessage(ItemUtil.color("&cEz a lootbox már nem létezik!"));
                return;
            }

            if (box.getCommonPool().isEmpty() && box.getRarePool().isEmpty()) {
                player.sendMessage(ItemUtil.color("&cEnnek a lootboxnak nincs beállítva jutalma!"));
                return;
            }

            // Húzás mindkét poolból: FIX számú húzás a common poolból (config.yml:
            // common-draws, alapból 7), minden húzás önállóan, a saját %-a szerint
            // súlyozva, visszatevéssel — nem függ attól, hány elem van ténylegesen a poolban.
            // A rare poolból mindig 1 húzás történik.
            int commonDraws = plugin.getConfig().getInt("common-draws", 7);
            List<LootReward> commonWon = new ArrayList<>();
            if (!box.getCommonPool().isEmpty()) {
                for (int i = 0; i < commonDraws; i++) {
                    LootReward reward = ItemUtil.weightedRandom(box.getCommonPool());
                    if (reward != null) {
                        commonWon.add(reward);
                    }
                }
            }
            LootReward rareWon = box.getRarePool().isEmpty() ? null : ItemUtil.weightedRandom(box.getRarePool());

            // Helyellenőrzés: ha a kihúzott ITEM-jutalmak nem férnének el a játékos
            // inventoryjában, ne engedjük kinyitni a ládát (a kézben tartott item se fogyjon el).
            if (!hasEnoughSpace(player, commonWon, rareWon)) {
                player.sendMessage(msg("not-enough-space"));
                return;
            }

            // Egy darab item elfogyasztása a kézből
            consumeOne(player, hand);

            for (LootReward reward : commonWon) {
                grantReward(player, reward);
            }
            grantReward(player, rareWon);

            announceOpening(player, box, commonWon, rareWon);
        } finally {
            // Pár tick múlva feloldjuk a zárat, hogy a következő, valódi kattintás már mehessen.
            UUID uuid = player.getUniqueId();
            Bukkit.getScheduler().runTaskLater(plugin, () -> currentlyOpening.remove(uuid), 2L);
        }
    }

    private void consumeOne(Player player, ItemStack hand) {
        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
            // Néhány szerver-implementáción az event.getItem() nem élő referencia,
            // ezért biztos, ami biztos, explicit módon is visszaírjuk a kézbe.
            player.getInventory().setItemInMainHand(hand);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
    }

    /**
     * Ellenőrzi, hogy a kihúzott ITEM-típusú jutalmak (a COMMAND-típusúak nem foglalnak
     * helyet) elférnének-e a játékos inventoryjában, anélkül hogy ténylegesen odaadnánk
     * őket. Ehhez egy ideiglenes, a jelenlegi inventory-tartalmat tükröző Inventory
     * példányon szimuláljuk az addItem-et — ha bármelyik jutalomból maradna ki nem
     * helyezhető rész, nincs elég hely.
     */
    private boolean hasEnoughSpace(Player player, List<LootReward> commonWon, LootReward rareWon) {
        Inventory simulated = Bukkit.createInventory(null, 36);
        simulated.setContents(player.getInventory().getStorageContents());

        List<LootReward> allWon = new ArrayList<>(commonWon);
        if (rareWon != null) {
            allWon.add(rareWon);
        }

        for (LootReward reward : allWon) {
            if (reward.getType() != LootReward.Type.ITEM || reward.getItem() == null) {
                continue; // a COMMAND jutalmak nem foglalnak inventory helyet
            }
            Map<Integer, ItemStack> leftover = simulated.addItem(reward.getItem().clone());
            if (!leftover.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private String msg(String path) {
        String s = plugin.getConfig().getString("messages." + path, path);
        return ItemUtil.color(s);
    }

    private void grantReward(Player player, LootReward reward) {
        if (reward == null) return;

        if (reward.getType() == LootReward.Type.ITEM) {
            ItemStack item = reward.getItem() != null ? reward.getItem().clone() : null;
            if (item == null) return;

            var leftover = player.getInventory().addItem(item);
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItem(player.getLocation(), drop);
            }
        } else if (reward.getType() == LootReward.Type.COMMAND && reward.getCommand() != null) {
            String cmd = reward.getCommand().replace("%player%", player.getName());
            Bukkit.getScheduler().runTask(plugin, () ->
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd));
        }
    }

    /**
     * A chat üzenet felépítése a config.yml messages.open sablonja alapján:
     * header -> prize-line minden TÉNYLEGESEN kihúzott common jutalomra (a te példádban 7 db)
     * -> rare-line a kihúzott rare jutalomra -> footer.
     *
     * Placeholderek: %player%, %lootbox_name%, %prize%
     */
    private void announceOpening(Player player, Lootbox box, List<LootReward> commonWon, LootReward rareWon) {
        boolean broadcast = plugin.getConfig().getBoolean("broadcast-open-message", true);

        String header = plugin.getConfig().getString("messages.open.header", "");
        String prizeLineTemplate = plugin.getConfig().getString("messages.open.prize-line", "&9 > %prize%");
        String rareLineTemplate = plugin.getConfig().getString("messages.open.rare-line", "&9 > %prize%");
        String footer = plugin.getConfig().getString("messages.open.footer", "");

        List<String> lines = new ArrayList<>();

        lines.add(replaceBase(header, player, box));

        // Egy sor minden ténylegesen kihúzott common jutalomra (a te példádban 7 sort jelent)
        for (LootReward reward : commonWon) {
            lines.add(replaceBase(prizeLineTemplate, player, box).replace("%prize%", reward.getName()));
        }

        // A ténylegesen kihúzott rare jutalom
        if (rareWon != null) {
            lines.add(replaceBase(rareLineTemplate, player, box).replace("%prize%", rareWon.getName()));
        }

        if (footer != null && !footer.isEmpty()) {
            lines.add(replaceBase(footer, player, box));
        }

        for (String line : lines) {
            String colored = ItemUtil.color(line);
            if (broadcast) {
                Bukkit.broadcastMessage(colored);
            } else {
                player.sendMessage(colored);
            }
        }
    }

    private String replaceBase(String template, Player player, Lootbox box) {
        if (template == null) return "";
        return template
                .replace("%player%", player.getName())
                .replace("%lootbox_name%", box.getName());
    }
}
