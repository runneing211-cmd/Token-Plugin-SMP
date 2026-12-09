package me.tokensmp;

import java.util.Locale;
import org.bukkit.Material;

/** Defaults for every token. Everything here can be overridden in config.yml. */
public enum TokenType {
    ZOMBIE("Zombie", "COMMON", 60, Material.ZOMBIE_HEAD, Material.ROTTEN_FLESH,
            "Extra health",
            "Undead Rage: Strength II and speed for 10s"),
    CREEPER("Creeper", "COMMON", 60, Material.CREEPER_HEAD, Material.GUNPOWDER,
            "Explosion immunity",
            "Detonator: a huge blast around you"),
    ENDERMAN("Enderman", "UNCOMMON", 20, Material.ENDER_EYE, Material.ENDER_PEARL,
            "15% chance to dodge melee hits",
            "Blink: teleport up to 15 blocks"),
    SKELETON("Skeleton", "COMMON", 45, Material.SKELETON_SKULL, Material.BONE,
            "Half damage from arrows",
            "Arrow Barrage: fire 15 arrows at once"),
    SPIDER("Spider", "COMMON", 40, Material.SPIDER_EYE, Material.STRING,
            "Jump Boost II",
            "Web Trap: web and poison your target"),
    BLAZE("Blaze", "UNCOMMON", 40, Material.BLAZE_POWDER, Material.BLAZE_ROD,
            "Fire resistance",
            "Inferno: burn everything within 7 blocks"),
    SLIME("Slime", "COMMON", 30, Material.SLIME_BLOCK, Material.SLIME_BALL,
            "No fall damage",
            "Slime Slam: leap up and shove nearby enemies"),
    MAGMA_CUBE("Magma Cube", "UNCOMMON", 35, Material.MAGMA_BLOCK, Material.MAGMA_CREAM,
            "Lava and fire immunity",
            "Magma Wave: burn and blast back enemies"),
    WITCH("Witch", "UNCOMMON", 45, Material.CAULDRON, Material.REDSTONE,
            "Poison immunity",
            "Hex: weaken, slow and poison nearby enemies"),
    PHANTOM("Phantom", "UNCOMMON", 25, Material.FEATHER, Material.PHANTOM_MEMBRANE,
            "Slow falling",
            "Glide Dash: launch forward and glide"),
    GUARDIAN("Guardian", "RARE", 30, Material.PRISMARINE_CRYSTALS, Material.PRISMARINE_SHARD,
            "Water breathing",
            "Laser Beam: hit the target you look at"),
    DROWNED("Drowned", "RARE", 30, Material.NAUTILUS_SHELL, Material.COPPER_INGOT,
            "Dolphin's grace",
            "Tidal Wave: push enemies away and slow them"),
    WITHER_SKELETON("Wither Skeleton", "RARE", 45, Material.WITHER_SKELETON_SKULL, Material.COAL,
            "Wither immunity",
            "Wither Skulls: fire three skulls"),
    GHAST("Ghast", "RARE", 30, Material.FIRE_CHARGE, Material.GHAST_TEAR,
            "Fireball immunity",
            "Fireball: launch an explosive fireball"),
    PIGLIN("Piglin", "UNCOMMON", 60, Material.PIGLIN_HEAD, Material.GOLD_INGOT,
            "Haste",
            "Gilded Guard: absorption hearts and speed"),
    HOGLIN("Hoglin", "RARE", 25, Material.COOKED_PORKCHOP, Material.PORKCHOP,
            "Resistance",
            "Charge: dash forward ramming enemies"),
    SHULKER("Shulker", "EPIC", 25, Material.PURPLE_SHULKER_BOX, Material.SHULKER_SHELL,
            "Levitation immunity",
            "Shulker Bullets: homing bullets that levitate"),
    WARDEN("Warden", "LEGENDARY", 60, Material.SCULK_SHRIEKER, Material.ECHO_SHARD,
            "Night vision and darkness immunity",
            "Sonic Boom: blast the target you look at"),
    ENDER_DRAGON("Ender Dragon", "LEGENDARY", 60, Material.DRAGON_HEAD, Material.DRAGON_BREATH,
            "No fall damage and regeneration",
            "Dragon Breath: a lingering damaging cloud"),
    VEX("Vex", "EPIC", 40, Material.IRON_SWORD, Material.GLOWSTONE_DUST,
            "Speed",
            "Phase Shift: turn invisible and sprint"),
    ADMIN("Admin", "LEGENDARY", 0, Material.CRYING_OBSIDIAN, null,
            "Every passive at once",
            "Right-click cycles the power, Shift + Right-click uses it, no cooldown");

    private final String display;
    private final String rarity;
    private final int cooldown;
    private final Material icon;
    private final Material ingredient;
    private final String passive;
    private final String active;

    TokenType(String display, String rarity, int cooldown, Material icon, Material ingredient,
              String passive, String active) {
        this.display = display;
        this.rarity = rarity;
        this.cooldown = cooldown;
        this.icon = icon;
        this.ingredient = ingredient;
        this.passive = passive;
        this.active = active;
    }

    public String display() { return display; }
    public String rarity() { return rarity; }
    public int cooldown() { return cooldown; }
    public Material icon() { return icon; }
    public Material ingredient() { return ingredient; }
    public String passive() { return passive; }
    public String active() { return active; }
    public boolean isAdmin() { return this == ADMIN; }

    public static TokenType parse(String s) {
        if (s == null) return null;
        try {
            return valueOf(s.toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
