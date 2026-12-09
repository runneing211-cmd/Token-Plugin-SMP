package me.tokensmp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public final class TokenService {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final TokenSMP plugin;
    private final NamespacedKey idKey;
    private final Map<UUID, EnumSet<TokenType>> carried = new HashMap<>();
    private final Map<UUID, EnumMap<TokenType, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Integer> adminSelection = new HashMap<>();
    private final List<NamespacedKey> recipeKeys = new ArrayList<>();

    public TokenService(TokenSMP plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "token_id");
    }

    public static Component line(String mini) {
        return MM.deserialize("<!italic>" + mini);
    }

    // ---------- config accessors ----------

    private String path(TokenType t, String key) {
        return "tokens." + t.name() + "." + key;
    }

    public boolean enabled(TokenType t) {
        return plugin.getConfig().getBoolean(path(t, "enabled"), true);
    }

    public String name(TokenType t) {
        return plugin.getConfig().getString(path(t, "name"), t.display());
    }

    public String rarity(TokenType t) {
        return plugin.getConfig().getString(path(t, "rarity"), t.rarity()).toUpperCase(Locale.ROOT);
    }

    public int cooldownSeconds(TokenType t) {
        return plugin.getConfig().getInt(path(t, "cooldown"), t.cooldown());
    }

    public String passive(TokenType t) {
        return plugin.getConfig().getString(path(t, "passive"), t.passive());
    }

    public String active(TokenType t) {
        return plugin.getConfig().getString(path(t, "active"), t.active());
    }

    public int weight(TokenType t) {
        return plugin.getConfig().getInt(path(t, "weight"), 5);
    }

    public Material ingredient(TokenType t) {
        String def = t.ingredient() == null ? null : t.ingredient().name();
        String s = plugin.getConfig().getString(path(t, "ingredient"), def);
        return s == null ? null : Material.matchMaterial(s);
    }

    public Material recipeCenter() {
        Material m = Material.matchMaterial(plugin.getConfig().getString("recipes.center", "NETHER_STAR"));
        return m == null ? Material.NETHER_STAR : m;
    }

    public static String rarityColor(String rarity) {
        return switch (rarity) {
            case "UNCOMMON" -> "<green>";
            case "RARE" -> "<aqua>";
            case "EPIC" -> "<light_purple>";
            case "LEGENDARY" -> "<gold>";
            default -> "<white>";
        };
    }

    public String coloredName(TokenType t) {
        return rarityColor(rarity(t)) + name(t);
    }

    // ---------- items ----------

    public ItemStack create(TokenType t) {
        ItemStack item = new ItemStack(t.icon());
        ItemMeta meta = item.getItemMeta();
        String color = rarityColor(rarity(t));
        meta.displayName(line(color + name(t) + " Token"));

        List<Component> lore = new ArrayList<>();
        lore.add(line(color + capitalize(rarity(t))));
        lore.add(line(""));
        lore.add(line("<green>Passive: <white>" + passive(t)));
        lore.add(line("<yellow>Active: <white>" + active(t)));
        if (!t.isAdmin()) {
            lore.add(line("<gray>Cooldown: " + cooldownSeconds(t) + "s"));
        }
        lore.add(line(""));
        lore.add(line("<dark_gray>Hold it and Shift + Right-click to use"));
        for (String extra : plugin.getConfig().getStringList(path(t, "lore"))) {
            lore.add(line(extra));
        }
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        if (plugin.getConfig().getBoolean("resource-pack.use-item-models", false)) {
            meta.setItemModel(new NamespacedKey("tokensmp", t.name().toLowerCase(Locale.ROOT)));
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, t.name());
        item.setItemMeta(meta);
        return item;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT);
    }

    public TokenType tokenOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return TokenType.parse(pdc.get(idKey, PersistentDataType.STRING));
    }

    public void give(Player p, TokenType t, int amount) {
        for (int i = 0; i < amount; i++) {
            for (ItemStack left : p.getInventory().addItem(create(t)).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), left);
            }
        }
    }

    /** Removes tokens from a player. {@code only == null} removes every token. */
    public int remove(Player p, TokenType only) {
        PlayerInventory inv = p.getInventory();
        int count = 0;
        for (int i = 0; i < inv.getSize(); i++) {
            TokenType t = tokenOf(inv.getItem(i));
            if (t != null && (only == null || t == only)) {
                inv.setItem(i, null);
                count++;
            }
        }
        return count;
    }

    /** Picks a random non-admin token using the first-join weights. */
    public TokenType roll() {
        List<TokenType> pool = new ArrayList<>();
        int total = 0;
        for (TokenType t : TokenType.values()) {
            if (t.isAdmin() || !enabled(t) || weight(t) <= 0) continue;
            pool.add(t);
            total += weight(t);
        }
        if (pool.isEmpty()) return null;
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (TokenType t : pool) {
            roll -= weight(t);
            if (roll < 0) return t;
        }
        return pool.get(0);
    }

    // ---------- carried tokens ----------

    private EnumSet<TokenType> scan(Player p) {
        EnumSet<TokenType> set = EnumSet.noneOf(TokenType.class);
        PlayerInventory inv = p.getInventory();
        boolean handOnly = "HAND".equalsIgnoreCase(plugin.getConfig().getString("passive-mode", "INVENTORY"));
        List<ItemStack> items = handOnly
                ? Arrays.asList(inv.getItemInMainHand(), inv.getItemInOffHand())
                : Arrays.asList(inv.getContents());
        for (ItemStack it : items) {
            TokenType t = tokenOf(it);
            if (t == null || !enabled(t)) continue;
            if (t.isAdmin()) {
                for (TokenType other : TokenType.values()) {
                    if (enabled(other)) set.add(other);
                }
            } else {
                set.add(t);
            }
        }
        return set;
    }

    public EnumSet<TokenType> refresh(Player p) {
        EnumSet<TokenType> set = scan(p);
        carried.put(p.getUniqueId(), set);
        return set;
    }

    public EnumSet<TokenType> carried(Player p) {
        EnumSet<TokenType> set = carried.get(p.getUniqueId());
        return set != null ? set : refresh(p);
    }

    public void forget(UUID id) {
        carried.remove(id);
        adminSelection.remove(id);
    }

    // ---------- cooldowns ----------

    public long remainingMs(UUID id, TokenType t) {
        EnumMap<TokenType, Long> m = cooldowns.get(id);
        if (m == null) return 0;
        Long until = m.get(t);
        return until == null ? 0 : Math.max(0, until - System.currentTimeMillis());
    }

    public void startCooldown(UUID id, TokenType t) {
        int seconds = cooldownSeconds(t);
        if (seconds <= 0) return;
        cooldowns.computeIfAbsent(id, k -> new EnumMap<>(TokenType.class))
                .put(t, System.currentTimeMillis() + seconds * 1000L);
    }

    public void resetCooldown(UUID id, TokenType t) {
        EnumMap<TokenType, Long> m = cooldowns.get(id);
        if (m != null) m.remove(t);
    }

    public void resetAllCooldowns(UUID id) {
        cooldowns.remove(id);
    }

    // ---------- admin token selection ----------

    private List<TokenType> adminPowers() {
        List<TokenType> list = new ArrayList<>();
        for (TokenType t : TokenType.values()) {
            if (!t.isAdmin() && enabled(t)) list.add(t);
        }
        return list;
    }

    public TokenType adminSelected(Player p) {
        List<TokenType> powers = adminPowers();
        if (powers.isEmpty()) return null;
        int idx = adminSelection.getOrDefault(p.getUniqueId(), 0) % powers.size();
        return powers.get(idx);
    }

    public TokenType cycleAdmin(Player p) {
        List<TokenType> powers = adminPowers();
        if (powers.isEmpty()) return null;
        int idx = (adminSelection.getOrDefault(p.getUniqueId(), 0) + 1) % powers.size();
        adminSelection.put(p.getUniqueId(), idx);
        return powers.get(idx);
    }

    // ---------- recipes ----------

    public String recipeText(TokenType t) {
        Material ing = ingredient(t);
        if (t.isAdmin() || ing == null) return "Not craftable";
        return "8x " + pretty(ing) + " around 1x " + pretty(recipeCenter());
    }

    private static String pretty(Material m) {
        String[] parts = m.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public void registerRecipes() {
        unregisterRecipes();
        if (!plugin.getConfig().getBoolean("recipes.enabled", true)) return;
        Material center = recipeCenter();
        for (TokenType t : TokenType.values()) {
            if (t.isAdmin() || !enabled(t)) continue;
            Material ing = ingredient(t);
            if (ing == null) continue;
            NamespacedKey key = new NamespacedKey(plugin, "token_" + t.name().toLowerCase(Locale.ROOT));
            ShapedRecipe recipe = new ShapedRecipe(key, create(t));
            recipe.shape("III", "ICI", "III");
            recipe.setIngredient('I', ing);
            recipe.setIngredient('C', center);
            Bukkit.addRecipe(recipe);
            recipeKeys.add(key);
        }
    }

    public void unregisterRecipes() {
        for (NamespacedKey key : recipeKeys) Bukkit.removeRecipe(key);
        recipeKeys.clear();
    }
}
