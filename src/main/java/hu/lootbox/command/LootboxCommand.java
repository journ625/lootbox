package hu.lootbox.command;

import hu.lootbox.LootboxPlugin;
import hu.lootbox.model.Lootbox;
import hu.lootbox.model.LootReward;
import hu.lootbox.util.ItemUtil;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class LootboxCommand implements CommandExecutor, TabCompleter {

    private final LootboxPlugin plugin;

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "help", "create", "setname", "setitem", "additem", "removeitem",
            "listitems", "give", "addcommand", "reload"
    );

    public LootboxCommand(LootboxPlugin plugin) {
        this.plugin = plugin;
    }

    private String msg(String path, String... replacements) {
        String s = plugin.getConfig().getString("messages." + path, path);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            s = s.replace(replacements[i], replacements[i + 1]);
        }
        return ItemUtil.color(s);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ItemUtil.color("&6LootboxPlugin &7v" + plugin.getDescription().getVersion()
                    + " &7- írd be: &e/lb help"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "help":
                sendHelp(sender);
                return true;
            case "create":
                return handleCreate(sender, args);
            case "setname":
                return handleSetName(sender, args);
            case "setitem":
                return handleSetItem(sender, args);
            case "additem":
                return handleAddItem(sender, args);
            case "addcommand":
                return handleAddCommand(sender, args);
            case "removeitem":
                return handleRemoveItem(sender, args);
            case "listitems":
                return handleListItems(sender, args);
            case "give":
                return handleGive(sender, args);
            case "reload":
                return handleReload(sender);
            default:
                sender.sendMessage(ItemUtil.color("&cIsmeretlen alparancs. Használd: &e/lb help"));
                return true;
        }
    }

    // ---------------------------------------------------------------------
    // /lb help
    // ---------------------------------------------------------------------
    private void sendHelp(CommandSender sender) {
        List<String> lines = Arrays.asList(
                "&6=== LootboxPlugin parancsok ===",
                "&e/lb &7- plugin infó",
                "&e/lb help &7- ez a lista",
                "&e/lb create <ID> &7- új lootbox létrehozása",
                "&e/lb setname <ID> <name> &7- lootbox neve (& és &#RRGGBB színekkel)",
                "&e/lb setitem <ID> &7- kézben tartott item lesz a lootbox ikonja",
                "&e/lb additem <ID> <common/rare> <percentage> <itemname> &7- item jutalom hozzáadása",
                "&e/lb addcommand <ID> <common/rare> <percentage> <itemname> <command> &7- parancs jutalom hozzáadása",
                "&e/lb removeitem <ID> <itemname> <common/rare> &7- jutalom törlése",
                "&e/lb listitems <ID> &7- jutalmak kilistázása",
                "&e/lb give <ID> <player/all> &7- lootbox adása",
                "&e/lb reload &7- config.yml és lootboxes.yml újratöltése"
        );
        for (String line : lines) {
            sender.sendMessage(ItemUtil.color(line));
        }
    }

    private boolean requireAdmin(CommandSender sender) {
        if (!sender.hasPermission("lootbox.admin")) {
            sender.sendMessage(msg("no-permission"));
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb create <ID>
    // ---------------------------------------------------------------------
    private boolean handleCreate(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return true;
        if (args.length < 2) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb create <ID>"));
            return true;
        }
        String id = args[1];
        if (plugin.getLootboxManager().exists(id)) {
            sender.sendMessage(ItemUtil.color("&cMár létezik ilyen ID-jú lootbox!"));
            return true;
        }
        plugin.getLootboxManager().createLootbox(id);
        sender.sendMessage(msg("lootbox-created", "%id%", id));
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb setname <ID> <name...>   (& és &#RRGGBB HEX színekkel)
    // ---------------------------------------------------------------------
    private boolean handleSetName(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return true;
        if (args.length < 3) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb setname <ID> <name>"));
            return true;
        }
        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        String rawName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        box.setName(ItemUtil.color(rawName));
        plugin.getLootboxManager().save();
        sender.sendMessage(msg("name-set", "%name%", box.getName()));
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb setitem <ID>   (a kézben tartott item lesz az ikon, NBT megmarad)
    // ---------------------------------------------------------------------
    private boolean handleSetItem(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return true;
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ItemUtil.color("&cEzt a parancsot csak játékosként lehet használni."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb setitem <ID>"));
            return true;
        }
        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) {
            sender.sendMessage(msg("hold-item-required"));
            return true;
        }

        box.setDisplayItem(hand.clone());
        plugin.getLootboxManager().save();
        sender.sendMessage(msg("item-set", "%id%", box.getId()));
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb additem <ID> <common/rare> <percentage> <itemname>
    // (a kézben tartott item NBT-jével együtt kerül mentésre)
    // ---------------------------------------------------------------------
    private boolean handleAddItem(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return true;
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ItemUtil.color("&cEzt a parancsot csak játékosként lehet használni."));
            return true;
        }
        if (args.length < 5) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb additem <ID> <common/rare> <percentage> <itemname>"));
            return true;
        }

        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        LootReward.Pool pool = parsePool(sender, args[2]);
        if (pool == null) return true;

        Double percentage = parsePercentage(sender, args[3]);
        if (percentage == null) return true;

        String itemName = args[4];

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) {
            sender.sendMessage(msg("hold-item-required"));
            return true;
        }

        if (box.findReward(itemName, pool) != null) {
            sender.sendMessage(ItemUtil.color("&cMár létezik ilyen nevű jutalom ebben a poolban!"));
            return true;
        }

        LootReward reward = new LootReward(itemName, LootReward.Type.ITEM, pool, percentage, hand.clone(), null);
        box.getPool(pool).add(reward);
        plugin.getLootboxManager().save();

        sender.sendMessage(msg("item-added",
                "%pool%", pool.name().toLowerCase(Locale.ROOT),
                "%itemname%", itemName,
                "%percentage%", String.valueOf(percentage)));
        warnIfPoolNot100(sender, box, pool);
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb addcommand <ID> <common/rare> <percentage> <itemname> <command...>
    // %player% placeholder használható a parancsban.
    // ---------------------------------------------------------------------
    private boolean handleAddCommand(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return true;
        if (args.length < 6) {
            sender.sendMessage(ItemUtil.color(
                    "&cHasználat: /lb addcommand <ID> <common/rare> <percentage> <itemname> <command...>"));
            sender.sendMessage(ItemUtil.color("&7A parancsban használható a %player% placeholder."));
            return true;
        }

        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        LootReward.Pool pool = parsePool(sender, args[2]);
        if (pool == null) return true;

        Double percentage = parsePercentage(sender, args[3]);
        if (percentage == null) return true;

        String itemName = args[4];
        String cmd = String.join(" ", Arrays.copyOfRange(args, 5, args.length));

        if (box.findReward(itemName, pool) != null) {
            sender.sendMessage(ItemUtil.color("&cMár létezik ilyen nevű jutalom ebben a poolban!"));
            return true;
        }

        LootReward reward = new LootReward(itemName, LootReward.Type.COMMAND, pool, percentage, null, cmd);
        box.getPool(pool).add(reward);
        plugin.getLootboxManager().save();

        sender.sendMessage(msg("command-added",
                "%pool%", pool.name().toLowerCase(Locale.ROOT),
                "%itemname%", itemName,
                "%percentage%", String.valueOf(percentage)));
        warnIfPoolNot100(sender, box, pool);
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb removeitem <ID> <itemname> <common/rare>
    // ---------------------------------------------------------------------
    private boolean handleRemoveItem(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return true;
        if (args.length < 4) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb removeitem <ID> <itemname> <common/rare>"));
            return true;
        }

        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        String itemName = args[2];
        LootReward.Pool pool = parsePool(sender, args[3]);
        if (pool == null) return true;

        LootReward reward = box.findReward(itemName, pool);
        if (reward == null) {
            sender.sendMessage(msg("item-not-found", "%itemname%", itemName));
            return true;
        }

        box.getPool(pool).remove(reward);
        plugin.getLootboxManager().save();
        sender.sendMessage(msg("item-removed", "%itemname%", itemName));
        return true;
    }

    // ---------------------------------------------------------------------
    // /lb listitems <ID>
    // ---------------------------------------------------------------------
    private boolean handleListItems(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb listitems <ID>"));
            return true;
        }
        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        sender.sendMessage(ItemUtil.color("&6=== " + box.getName() + " &6(" + box.getId() + ") jutalmai ==="));

        sender.sendMessage(ItemUtil.color("&e-- Common pool (össz: " + box.getPoolTotalPercentage(LootReward.Pool.COMMON) + "%) --"));
        for (LootReward reward : box.getCommonPool()) {
            sender.sendMessage(ItemUtil.color(formatRewardLine(reward)));
        }

        sender.sendMessage(ItemUtil.color("&e-- Rare pool (össz: " + box.getPoolTotalPercentage(LootReward.Pool.RARE) + "%) --"));
        for (LootReward reward : box.getRarePool()) {
            sender.sendMessage(ItemUtil.color(formatRewardLine(reward)));
        }
        return true;
    }

    private String formatRewardLine(LootReward reward) {
        String typeTag = reward.getType() == LootReward.Type.ITEM ? "&f[ITEM]" : "&b[COMMAND]";
        String extra = reward.getType() == LootReward.Type.COMMAND ? " &8(" + reward.getCommand() + ")" : "";
        return " &9> " + typeTag + " &f" + reward.getName() + " &7- &a" + reward.getPercentage() + "%" + extra;
    }

    // ---------------------------------------------------------------------
    // /lb give <ID> <player/all>
    // ---------------------------------------------------------------------
    private boolean handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("lootbox.admin") && !sender.hasPermission("lootbox.give")) {
            sender.sendMessage(msg("no-permission"));
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(ItemUtil.color("&cHasználat: /lb give <ID> <player/all>"));
            return true;
        }

        Lootbox box = findBox(sender, args[1]);
        if (box == null) return true;

        String target = args[2];
        ItemStack lootItem = buildGiveItem(box);

        if (target.equalsIgnoreCase("all")) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                giveItemSafely(online, lootItem.clone());
            }
            sender.sendMessage(msg("given-all", "%id%", box.getId()));
            return true;
        }

        Player player = Bukkit.getPlayerExact(target);
        if (player == null) {
            sender.sendMessage(ItemUtil.color("&cNincs ilyen néven online játékos: " + target));
            return true;
        }

        giveItemSafely(player, lootItem);
        sender.sendMessage(msg("given", "%player%", player.getName(), "%id%", box.getId()));
        return true;
    }

    /**
     * Elkészíti az adható lootbox itemet: a setitem-mel beállított ikonra (vagy alapértelmezett
     * ládára, ha nincs beállítva) rárakja a lootbox_id persistent data taget és egy leírást.
     */
    private ItemStack buildGiveItem(Lootbox box) {
        ItemStack base = box.getDisplayItem() != null
                ? box.getDisplayItem().clone()
                : new ItemStack(org.bukkit.Material.CHEST);

        ItemMeta meta = base.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(box.getName());
            List<String> lore = new ArrayList<>();
            lore.add(ItemUtil.color("&7Kattints jobb gombbal a kinyitáshoz!"));
            meta.setLore(lore);

            NamespacedKey key = plugin.getLootboxKey();
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, box.getId());

            base.setItemMeta(meta);
        }
        return base;
    }

    private void giveItemSafely(Player player, ItemStack item) {
        var leftover = player.getInventory().addItem(item);
        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItem(player.getLocation(), drop);
        }
    }

    // ---------------------------------------------------------------------
    // /lb reload  (config.yml + lootboxes.yml újratöltése)
    // ---------------------------------------------------------------------
    private boolean handleReload(CommandSender sender) {
        if (!requireAdmin(sender)) return true;

        try {
            plugin.reloadConfig();
            plugin.getLootboxManager().load();
            int count = plugin.getLootboxManager().getAll().size();
            sender.sendMessage(ItemUtil.color(
                    "&aA config.yml és a lootboxes.yml sikeresen újratöltve. Betöltött lootboxok: &e" + count));
        } catch (Exception ex) {
            sender.sendMessage(ItemUtil.color("&cHiba történt az újratöltés közben: " + ex.getMessage()));
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Hiba a /lb reload közben!", ex);
        }
        return true;
    }

    // ---------------------------------------------------------------------
    // Segéd metódusok
    // ---------------------------------------------------------------------
    private Lootbox findBox(CommandSender sender, String id) {
        Lootbox box = plugin.getLootboxManager().getLootbox(id);
        if (box == null) {
            sender.sendMessage(msg("lootbox-not-found", "%id%", id));
        }
        return box;
    }

    private LootReward.Pool parsePool(CommandSender sender, String raw) {
        if (raw.equalsIgnoreCase("common")) return LootReward.Pool.COMMON;
        if (raw.equalsIgnoreCase("rare")) return LootReward.Pool.RARE;
        sender.sendMessage(ItemUtil.color("&cA pool csak 'common' vagy 'rare' lehet!"));
        return null;
    }

    private Double parsePercentage(CommandSender sender, String raw) {
        try {
            double value = Double.parseDouble(raw.replace(",", "."));
            if (value < 0 || value > 100) {
                sender.sendMessage(ItemUtil.color("&cA százaléknak 0 és 100 között kell lennie!"));
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            sender.sendMessage(ItemUtil.color("&cÉrvénytelen százalék: " + raw));
            return null;
        }
    }

    private void warnIfPoolNot100(CommandSender sender, Lootbox box, LootReward.Pool pool) {
        double total = box.getPoolTotalPercentage(pool);
        if (Math.abs(total - 100.0) > 0.001) {
            sender.sendMessage(ItemUtil.color("&e[Figyelmeztetés] A(z) " + pool.name().toLowerCase(Locale.ROOT)
                    + " pool jelenlegi összege: " + total + "% (ajánlott: 100%)"));
        }
    }

    // ---------------------------------------------------------------------
    // Tab completion
    // ---------------------------------------------------------------------
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return SUBCOMMANDS.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .collect(Collectors.toList());
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (Arrays.asList("setname", "setitem", "additem", "removeitem", "listitems", "give", "addcommand")
                    .contains(sub)) {
                return plugin.getLootboxManager().getAll().keySet().stream()
                        .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                        .collect(Collectors.toList());
            }
        }

        if (args.length == 3) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("additem") || sub.equals("addcommand")) {
                return Arrays.asList("common", "rare");
            }
            if (sub.equals("removeitem")) {
                Lootbox box = plugin.getLootboxManager().getLootbox(args[1]);
                if (box != null) {
                    List<String> names = new ArrayList<>();
                    box.getCommonPool().forEach(r -> names.add(r.getName()));
                    box.getRarePool().forEach(r -> names.add(r.getName()));
                    return names;
                }
            }
            if (sub.equals("give")) {
                List<String> options = new ArrayList<>();
                options.add("all");
                Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
                return options;
            }
        }

        if (args.length == 4 && args[0].equalsIgnoreCase("removeitem")) {
            return Arrays.asList("common", "rare");
        }

        return new ArrayList<>();
    }
}
