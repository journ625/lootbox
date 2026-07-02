package hu.lootbox.util;

import hu.lootbox.model.LootReward;
import org.bukkit.ChatColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Segéd osztály: item (NBT-vel együtt történő) szerializáció Base64 stringbe/vissza,
 * szín kód fordítás ( &-kódok + &#RRGGBB HEX kódok, 1.16+ ), és súlyozott véletlen választás.
 */
public final class ItemUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final Random RANDOM = new Random();

    private ItemUtil() {
    }

    /**
     * ItemStack -> Base64 string, a teljes NBT-t (fejtextúra, egyedi tagek, enchant stb.) megőrizve.
     */
    public static String itemToBase64(ItemStack item) throws IOException {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
             BukkitObjectOutputStream dataOutput = new BukkitObjectOutputStream(outputStream)) {
            dataOutput.writeObject(item);
            return Base64.getEncoder().encodeToString(outputStream.toByteArray());
        }
    }

    /**
     * Base64 string -> ItemStack, a teljes NBT-vel együtt.
     */
    public static ItemStack itemFromBase64(String data) throws IOException, ClassNotFoundException {
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(Base64.getDecoder().decode(data));
             BukkitObjectInputStream dataInput = new BukkitObjectInputStream(inputStream)) {
            return (ItemStack) dataInput.readObject();
        }
    }

    /**
     * & színkódok és &#RRGGBB HEX (html) színkódok lefordítása Minecraft színkódokká.
     */
    public static String color(String input) {
        if (input == null) return "";

        Matcher matcher = HEX_PATTERN.matcher(input);
        StringBuilder buffer = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("§x");
            for (char c : hex.toCharArray()) {
                replacement.append('§').append(c);
            }
            matcher.appendReplacement(buffer, replacement.toString());
        }
        matcher.appendTail(buffer);

        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    /**
     * Súlyozott véletlen választás egy jutalom-poolból a beállított százalékok alapján.
     * A százalékok relatív súlyként működnek (nem kötelező pontosan 100-ra kijönniük,
     * de a specifikáció szerint a pool teljes súlya 100% legyen).
     */
    public static LootReward weightedRandom(List<LootReward> pool) {
        if (pool == null || pool.isEmpty()) return null;

        double totalWeight = 0.0;
        for (LootReward reward : pool) {
            totalWeight += Math.max(0.0, reward.getPercentage());
        }

        if (totalWeight <= 0.0) {
            // Ha valamiért nincs érvényes súly beállítva, egyenlő eséllyel válasszunk.
            return pool.get(RANDOM.nextInt(pool.size()));
        }

        double roll = RANDOM.nextDouble() * totalWeight;
        double cumulative = 0.0;
        for (LootReward reward : pool) {
            cumulative += Math.max(0.0, reward.getPercentage());
            if (roll <= cumulative) {
                return reward;
            }
        }
        // Kerekítési hiba esetén az utolsó elemet adjuk vissza.
        return pool.get(pool.size() - 1);
    }
}
