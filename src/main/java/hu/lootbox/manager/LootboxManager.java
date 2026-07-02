package hu.lootbox.manager;

import hu.lootbox.LootboxPlugin;
import hu.lootbox.model.Lootbox;
import hu.lootbox.model.LootReward;
import hu.lootbox.util.ItemUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;

/**
 * A lootboxok memóriában tartása és a lootboxes.yml fájlba történő perzisztálása.
 */
public class LootboxManager {

    private final LootboxPlugin plugin;
    private final File file;
    private final Map<String, Lootbox> lootboxes = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    public LootboxManager(LootboxPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "lootboxes.yml");
    }

    public Lootbox getLootbox(String id) {
        return lootboxes.get(id);
    }

    public boolean exists(String id) {
        return lootboxes.containsKey(id);
    }

    public Lootbox createLootbox(String id) {
        Lootbox box = new Lootbox(id);
        lootboxes.put(id, box);
        save();
        return box;
    }

    public Map<String, Lootbox> getAll() {
        return lootboxes;
    }

    public void load() {
        lootboxes.clear();

        if (!file.exists()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("lootboxes");
        if (root == null) return;

        for (String id : root.getKeys(false)) {
            try {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section == null) continue;

                Lootbox box = new Lootbox(id);
                box.setName(section.getString("name", id));

                String itemBase64 = section.getString("item");
                if (itemBase64 != null && !itemBase64.isEmpty()) {
                    box.setDisplayItem(ItemUtil.itemFromBase64(itemBase64));
                }

                loadPool(section, "common", box);
                loadPool(section, "rare", box);

                lootboxes.put(id, box);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Nem sikerült betölteni a(z) '" + id + "' lootboxot!", ex);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void loadPool(ConfigurationSection section, String poolKey, Lootbox box) throws Exception {
        List<Map<?, ?>> list = section.getMapList(poolKey);
        if (list == null) return;

        for (Map<?, ?> raw : list) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : raw.entrySet()) {
                map.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            LootReward reward = LootReward.deserialize(map);
            box.getPool(reward.getPool()).add(reward);
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();

        for (Lootbox box : lootboxes.values()) {
            String path = "lootboxes." + box.getId();
            yaml.set(path + ".name", box.getName());

            try {
                if (box.getDisplayItem() != null) {
                    yaml.set(path + ".item", ItemUtil.itemToBase64(box.getDisplayItem()));
                }

                yaml.set(path + ".common", serializePool(box.getCommonPool()));
                yaml.set(path + ".rare", serializePool(box.getRarePool()));
            } catch (IOException ex) {
                plugin.getLogger().log(Level.SEVERE, "Nem sikerült elmenteni a(z) '" + box.getId() + "' lootboxot!", ex);
            }
        }

        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nem sikerült elmenteni a lootboxes.yml fájlt!", ex);
        }
    }

    private List<Map<String, Object>> serializePool(List<LootReward> pool) throws IOException {
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (LootReward reward : pool) {
            result.add(reward.serialize());
        }
        return result;
    }
}
