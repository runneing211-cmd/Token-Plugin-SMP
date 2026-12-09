package me.tokensmp;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class RtpService {
    private static final Set<Material> DANGEROUS = EnumSet.of(
            Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.FIRE, Material.SOUL_FIRE,
            Material.LAVA, Material.WATER, Material.WITHER_ROSE);

    private final TokenSMP plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Set<UUID> searching = new HashSet<>();

    public RtpService(TokenSMP plugin) {
        this.plugin = plugin;
    }

    public void start(Player p) {
        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("rtp.enabled", true)) {
            plugin.message(p, "rtp-disabled");
            return;
        }
        World w = p.getWorld();
        if (!c.getStringList("rtp.worlds").contains(w.getName()) || w.getEnvironment() != World.Environment.NORMAL) {
            plugin.message(p, "rtp-world");
            return;
        }
        UUID id = p.getUniqueId();
        if (searching.contains(id)) return;
        if (!p.hasPermission("tokensmp.rtp.bypass")) {
            long left = cooldowns.getOrDefault(id, 0L) - System.currentTimeMillis();
            if (left > 0) {
                plugin.message(p, "rtp-cooldown", "time", String.valueOf(left / 1000 + 1));
                return;
            }
        }
        searching.add(id);
        plugin.message(p, "rtp-searching");
        attempt(p, w, c.getInt("rtp.max-attempts", 15));
    }

    private void attempt(Player p, World w, int left) {
        UUID id = p.getUniqueId();
        if (!p.isOnline()) {
            searching.remove(id);
            return;
        }
        if (left <= 0) {
            searching.remove(id);
            plugin.message(p, "rtp-failed");
            return;
        }
        FileConfiguration c = plugin.getConfig();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double min = c.getDouble("rtp.min-radius", 300);
        double max = Math.max(min + 1, c.getDouble("rtp.max-radius", 5000));
        double dist = rng.nextDouble(min, max);
        double angle = rng.nextDouble(0, Math.PI * 2);
        final int x = (int) Math.round(c.getDouble("rtp.center-x", 0) + Math.cos(angle) * dist);
        final int z = (int) Math.round(c.getDouble("rtp.center-z", 0) + Math.sin(angle) * dist);

        if (blacklisted(w, x, z) || !w.getWorldBorder().isInside(new Location(w, x, 64, z))) {
            attempt(p, w, left - 1);
            return;
        }

        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!p.isOnline()) {
                        searching.remove(id);
                        return;
                    }
                    int y = w.getHighestBlockYAt(x, z);
                    Block ground = w.getBlockAt(x, y, z);
                    if (!safe(ground)) {
                        attempt(p, w, left - 1);
                        return;
                    }
                    Location from = p.getLocation();
                    Location dest = new Location(w, x + 0.5, y + 1.0, z + 0.5, from.getYaw(), from.getPitch());
                    p.teleportAsync(dest).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
                        searching.remove(id);
                        if (!ok) {
                            plugin.message(p, "rtp-failed");
                            return;
                        }
                        cooldowns.put(id, System.currentTimeMillis()
                                + plugin.getConfig().getInt("rtp.cooldown", 300) * 1000L);
                        if (plugin.getConfig().getBoolean("rtp.particles", true)) {
                            w.spawnParticle(Particle.PORTAL, from.clone().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.2);
                            w.spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.2);
                        }
                        if (plugin.sounds()) {
                            w.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                        }
                        plugin.message(p, "rtp-success", "x", String.valueOf(x),
                                "y", String.valueOf(y + 1), "z", String.valueOf(z));
                    }));
                }));
    }

    private boolean blacklisted(World w, int x, int z) {
        for (String entry : plugin.getConfig().getStringList("rtp.blacklist")) {
            String[] parts = entry.split(",");
            if (parts.length != 5 || !parts[0].trim().equals(w.getName())) continue;
            try {
                int x1 = Integer.parseInt(parts[1].trim());
                int z1 = Integer.parseInt(parts[2].trim());
                int x2 = Integer.parseInt(parts[3].trim());
                int z2 = Integer.parseInt(parts[4].trim());
                if (x >= Math.min(x1, x2) && x <= Math.max(x1, x2)
                        && z >= Math.min(z1, z2) && z <= Math.max(z1, z2)) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
                // skip malformed entries
            }
        }
        return false;
    }

    private boolean safe(Block ground) {
        Material m = ground.getType();
        if (!m.isSolid() || Tag.LEAVES.isTagged(m) || DANGEROUS.contains(m)) return false;
        Block a = ground.getRelative(BlockFace.UP);
        Block b = a.getRelative(BlockFace.UP);
        return a.isPassable() && !a.isLiquid() && !DANGEROUS.contains(a.getType())
                && b.isPassable() && !b.isLiquid() && !DANGEROUS.contains(b.getType());
    }
}
