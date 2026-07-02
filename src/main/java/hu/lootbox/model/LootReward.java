package hu.lootbox.model;

import hu.lootbox.util.ItemUtil;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Egy jutalom a lootbox common vagy rare poolján belül.
 * Lehet ITEM típusú (kézben tartott item NBT-jével együtt eltárolva),
 * vagy COMMAND típusú (konzol parancs, ami lefut ha a játékos ezt húzza ki).
 */
public class LootReward {

    public enum Type {
        ITEM,
        COMMAND
    }

    public enum Pool {
        COMMON,
        RARE
    }

    private final String name;       // egyedi azonosító / megjelenő név (additem/addcommand <itemname>)
    private final Type type;
    private final Pool pool;
    private final double percentage;
    private final ItemStack item;    // csak ITEM típusnál
    private final String command;    // csak COMMAND típusnál, %player% placeholderrel

    public LootReward(String name, Type type, Pool pool, double percentage, ItemStack item, String command) {
        this.name = name;
        this.type = type;
        this.pool = pool;
        this.percentage = percentage;
        this.item = item;
        this.command = command;
    }

    public String getName() {
        return name;
    }

    public Type getType() {
        return type;
    }

    public Pool getPool() {
        return pool;
    }

    public double getPercentage() {
        return percentage;
    }

    public ItemStack getItem() {
        return item;
    }

    public String getCommand() {
        return command;
    }

    /**
     * Szerializálás YAML-be tárolható Map-pé.
     */
    public Map<String, Object> serialize() throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("type", type.name());
        map.put("pool", pool.name());
        map.put("percentage", percentage);
        if (type == Type.ITEM && item != null) {
            map.put("item", ItemUtil.itemToBase64(item));
        }
        if (type == Type.COMMAND && command != null) {
            map.put("command", command);
        }
        return map;
    }

    /**
     * Visszaalakítás Map-ből (config.yml / lootboxes.yml beolvasásakor).
     */
    @SuppressWarnings("unchecked")
    public static LootReward deserialize(Map<String, Object> map) throws IOException, ClassNotFoundException {
        String name = String.valueOf(map.get("name"));
        Type type = Type.valueOf(String.valueOf(map.get("type")));
        Pool pool = Pool.valueOf(String.valueOf(map.get("pool")));
        double percentage = ((Number) map.get("percentage")).doubleValue();

        ItemStack item = null;
        String command = null;

        if (type == Type.ITEM && map.get("item") != null) {
            item = ItemUtil.itemFromBase64(String.valueOf(map.get("item")));
        }
        if (type == Type.COMMAND && map.get("command") != null) {
            command = String.valueOf(map.get("command"));
        }

        return new LootReward(name, type, pool, percentage, item, command);
    }
}
