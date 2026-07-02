package hu.lootbox;

import hu.lootbox.command.LootboxCommand;
import hu.lootbox.listener.LootboxListener;
import hu.lootbox.manager.LootboxManager;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public class LootboxPlugin extends JavaPlugin {

    private LootboxManager lootboxManager;
    private NamespacedKey lootboxKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.lootboxKey = new NamespacedKey(this, "lootbox_id");
        this.lootboxManager = new LootboxManager(this);
        this.lootboxManager.load();

        LootboxCommand executor = new LootboxCommand(this);
        getCommand("lb").setExecutor(executor);
        getCommand("lb").setTabCompleter(executor);

        getServer().getPluginManager().registerEvents(new LootboxListener(this), this);

        getLogger().info("LootboxPlugin engedélyezve. Betöltött lootboxok: " + lootboxManager.getAll().size());
    }

    @Override
    public void onDisable() {
        if (lootboxManager != null) {
            lootboxManager.save();
        }
        getLogger().info("LootboxPlugin letiltva.");
    }

    public LootboxManager getLootboxManager() {
        return lootboxManager;
    }

    public NamespacedKey getLootboxKey() {
        return lootboxKey;
    }
}
