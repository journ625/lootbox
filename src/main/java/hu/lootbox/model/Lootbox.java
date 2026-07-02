package hu.lootbox.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Egy lootbox definíció: ID, megjelenített név, ikon (item), és a két pool (common/rare).
 */
public class Lootbox {

    private final String id;
    private String name;
    private ItemStack displayItem; // /lb setitem által beállított ikon
    private final List<LootReward> commonPool = new ArrayList<>();
    private final List<LootReward> rarePool = new ArrayList<>();

    public Lootbox(String id) {
        this.id = id;
        this.name = id;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ItemStack getDisplayItem() {
        return displayItem;
    }

    public void setDisplayItem(ItemStack displayItem) {
        this.displayItem = displayItem;
    }

    public List<LootReward> getCommonPool() {
        return commonPool;
    }

    public List<LootReward> getRarePool() {
        return rarePool;
    }

    public List<LootReward> getPool(LootReward.Pool pool) {
        return pool == LootReward.Pool.COMMON ? commonPool : rarePool;
    }

    public LootReward findReward(String itemName, LootReward.Pool pool) {
        for (LootReward reward : getPool(pool)) {
            if (reward.getName().equalsIgnoreCase(itemName)) {
                return reward;
            }
        }
        return null;
    }

    public double getPoolTotalPercentage(LootReward.Pool pool) {
        double total = 0.0;
        for (LootReward reward : getPool(pool)) {
            total += reward.getPercentage();
        }
        return total;
    }
}
