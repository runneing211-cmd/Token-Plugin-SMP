package me.tokensmp;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.ShulkerBullet;
import org.bukkit.entity.WitherSkull;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class AbilityService {
    private final TokenSMP plugin;
    private final TokenService tokens;
    private final Map<UUID, EnumSet<TokenType>> previous = new HashMap<>();

    public AbilityService(TokenSMP plugin, TokenService tokens) {
        this.plugin = plugin;
        this.tokens = tokens;
    }

    public void forget(UUID id) {
        previous.remove(id);
    }

    // ---------- using a token ----------

    public void use(Player p, TokenType held) {
        if (!tokens.enabled(held)) {
            plugin.message(p, "token-disabled");
            return;
        }
        if (held.isAdmin()) {
            TokenType selected = tokens.adminSelected(p);
            if (selected != null && execute(p, selected)) {
                p.sendActionBar(plugin.format("used", "token", tokens.name(selected)));
            }
            return;
        }
        long left = tokens.remainingMs(p.getUniqueId(), held);
        if (left > 0) {
            p.sendActionBar(plugin.format("cooldown", "token", tokens.name(held),
                    "time", String.valueOf(left / 1000 + 1)));
            return;
        }
        if (execute(p, held)) {
            tokens.startCooldown(p.getUniqueId(), held);
            p.sendActionBar(plugin.format("used", "token", tokens.name(held)));
        }
    }

    public void cycleAdmin(Player p) {
        TokenType next = tokens.cycleAdmin(p);
        if (next != null) {
            p.sendActionBar(plugin.format("admin-selected", "token", tokens.name(next)));
        }
    }

    private boolean execute(Player p, TokenType t) {
        return switch (t) {
            case ZOMBIE -> zombie(p);
            case CREEPER -> creeper(p);
            case ENDERMAN -> enderman(p);
            case SKELETON -> skeleton(p);
            case SPIDER -> spider(p);
            case BLAZE -> blaze(p);
            case SLIME -> slime(p);
            case MAGMA_CUBE -> magma(p);
            case WITCH -> witch(p);
            case PHANTOM -> phantom(p);
            case GUARDIAN -> guardian(p);
            case DROWNED -> drowned(p);
            case WITHER_SKELETON -> witherSkeleton(p);
            case GHAST -> ghast(p);
            case PIGLIN -> piglin(p);
            case HOGLIN -> hoglin(p);
            case SHULKER -> shulker(p);
            case WARDEN -> warden(p);
            case ENDER_DRAGON -> dragon(p);
            case VEX -> vex(p);
            case ADMIN -> false;
        };
    }

    // ---------- helpers ----------

    private void sound(Location at, Sound s, float pitch) {
        if (plugin.sounds()) at.getWorld().playSound(at, s, 1f, pitch);
    }

    private void particle(Particle type, Location at, int count, double spread) {
        if (plugin.particles()) at.getWorld().spawnParticle(type, at, count, spread, spread / 2, spread, 0.02);
    }

    private void effect(Player p, PotionEffectType type, int ticks, int amp) {
        p.addPotionEffect(new PotionEffect(type, ticks, amp, false, true));
    }

    private static double rand(double max) {
        return ThreadLocalRandom.current().nextDouble(-max, max);
    }

    private List<LivingEntity> nearby(Player p, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(radius, radius, radius)) {
            if (e instanceof LivingEntity le && !(le instanceof ArmorStand)) out.add(le);
        }
        return out;
    }

    private LivingEntity target(Player p, int range) {
        if (p.getTargetEntity(range) instanceof LivingEntity le && !(le instanceof ArmorStand)) return le;
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity le : nearby(p, range)) {
            double d = le.getLocation().distanceSquared(p.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = le;
            }
        }
        return best;
    }

    private Vector away(Location from, Location to, double strength, double y) {
        Vector v = to.toVector().subtract(from.toVector());
        v.setY(0);
        if (v.lengthSquared() < 1.0E-4) return new Vector(0, y, 0);
        return v.normalize().multiply(strength).setY(y);
    }

    private RayTraceResult rayEntity(Player p, double range) {
        Location eye = p.getEyeLocation();
        return p.getWorld().rayTraceEntities(eye, eye.getDirection(), range, 0.6,
                e -> e instanceof LivingEntity && e != p && !(e instanceof ArmorStand));
    }

    private void beam(Player p, Particle type, double length) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        for (double d = 1; d < length; d += 0.7) {
            particle(type, eye.clone().add(dir.clone().multiply(d)), 1, 0);
        }
    }

    // ---------- abilities ----------

    private boolean zombie(Player p) {
        effect(p, PotionEffectType.STRENGTH, 200, 1);
        effect(p, PotionEffectType.SPEED, 200, 0);
        sound(p.getLocation(), Sound.ENTITY_ZOMBIE_AMBIENT, 0.8f);
        return true;
    }

    private boolean creeper(Player p) {
        boolean grief = plugin.getConfig().getBoolean("break-blocks", false);
        p.getWorld().createExplosion(p.getLocation(), 4.0f, false, grief, p);
        return true;
    }

    private boolean enderman(Player p) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        double range = 15;
        RayTraceResult hit = w.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        Location dest = hit == null
                ? eye.clone().add(dir.clone().multiply(range))
                : hit.getHitPosition().clone().subtract(dir.clone().multiply(0.6)).toLocation(w);
        dest.subtract(0, 1.0, 0);
        if (!dest.getBlock().isPassable()) dest.add(0, 1.0, 0);
        dest.setYaw(p.getLocation().getYaw());
        dest.setPitch(p.getLocation().getPitch());
        particle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 30, 0.4);
        p.teleport(dest);
        sound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f);
        return true;
    }

    private boolean skeleton(Player p) {
        for (int i = 0; i < 15; i++) {
            Vector dir = p.getEyeLocation().getDirection()
                    .add(new Vector(rand(0.18), rand(0.08), rand(0.18))).normalize().multiply(2.5);
            Arrow arrow = p.launchProjectile(Arrow.class, dir);
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        }
        sound(p.getLocation(), Sound.ENTITY_SKELETON_SHOOT, 1f);
        return true;
    }

    private boolean spider(Player p) {
        LivingEntity target = target(p, 12);
        if (target == null) {
            plugin.message(p, "no-target");
            return false;
        }
        web(target);
        target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0));
        sound(p.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1.2f);
        return true;
    }

    private void web(LivingEntity target) {
        List<Block> placed = new ArrayList<>();
        for (Block b : new Block[]{target.getLocation().getBlock(), target.getEyeLocation().getBlock()}) {
            if (b.getType().isAir()) {
                b.setType(Material.COBWEB);
                placed.add(b);
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Block b : placed) {
                if (b.getType() == Material.COBWEB) b.setType(Material.AIR);
            }
        }, 120L);
    }

    private boolean blaze(Player p) {
        for (LivingEntity le : nearby(p, 7)) {
            le.setFireTicks(160);
            le.damage(4.0, p);
        }
        particle(Particle.FLAME, p.getLocation().add(0, 1, 0), 80, 3.0);
        sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f);
        return true;
    }

    private boolean slime(Player p) {
        Location center = p.getLocation();
        for (LivingEntity le : nearby(p, 4)) {
            le.setVelocity(away(center, le.getLocation(), 1.2, 0.6));
        }
        p.setVelocity(new Vector(0, 1.4, 0));
        particle(Particle.CLOUD, center, 30, 1.5);
        sound(center, Sound.ENTITY_SLIME_JUMP, 0.8f);
        return true;
    }

    private boolean magma(Player p) {
        Location center = p.getLocation();
        for (LivingEntity le : nearby(p, 6)) {
            le.damage(6.0, p);
            le.setFireTicks(100);
            le.setVelocity(away(center, le.getLocation(), 1.0, 0.4));
        }
        particle(Particle.FLAME, center.clone().add(0, 0.5, 0), 80, 3.0);
        sound(center, Sound.ENTITY_MAGMA_CUBE_JUMP, 0.7f);
        return true;
    }

    private boolean witch(Player p) {
        for (LivingEntity le : nearby(p, 8)) {
            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 160, 0));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 160, 1));
            le.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100, 0));
        }
        particle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 40, 3.0);
        sound(p.getLocation(), Sound.ENTITY_WITCH_THROW, 0.9f);
        return true;
    }

    private boolean phantom(Player p) {
        Vector v = p.getLocation().getDirection().multiply(1.8);
        v.setY(Math.max(v.getY(), 0.5));
        p.setVelocity(v);
        effect(p, PotionEffectType.SLOW_FALLING, 200, 0);
        particle(Particle.CLOUD, p.getLocation(), 25, 0.5);
        sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f);
        return true;
    }

    private boolean guardian(Player p) {
        RayTraceResult r = rayEntity(p, 20);
        if (r == null || !(r.getHitEntity() instanceof LivingEntity target)) {
            plugin.message(p, "no-target");
            return false;
        }
        beam(p, Particle.END_ROD, p.getEyeLocation().toVector().distance(r.getHitPosition()));
        target.damage(10.0, p);
        sound(p.getLocation(), Sound.ENTITY_GUARDIAN_ATTACK, 1f);
        return true;
    }

    private boolean drowned(Player p) {
        Location center = p.getLocation();
        for (LivingEntity le : nearby(p, 8)) {
            le.setVelocity(away(center, le.getLocation(), 1.5, 0.3));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
        }
        particle(Particle.SPLASH, center.clone().add(0, 1, 0), 120, 4.0);
        sound(center, Sound.ENTITY_PLAYER_SPLASH, 0.7f);
        return true;
    }

    private boolean witherSkeleton(Player p) {
        for (int i = 0; i < 3; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                WitherSkull skull = p.launchProjectile(WitherSkull.class, p.getEyeLocation().getDirection());
                skull.setYield(0f);
                sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 1.2f);
            }, i * 5L);
        }
        return true;
    }

    private boolean ghast(Player p) {
        LargeFireball fb = p.launchProjectile(LargeFireball.class, p.getEyeLocation().getDirection());
        fb.setYield(2.0f);
        fb.setIsIncendiary(false);
        fb.getPersistentDataContainer().set(plugin.safeKey(), PersistentDataType.BYTE, (byte) 1);
        sound(p.getLocation(), Sound.ENTITY_GHAST_SHOOT, 1f);
        return true;
    }

    private boolean piglin(Player p) {
        effect(p, PotionEffectType.ABSORPTION, 400, 2);
        effect(p, PotionEffectType.SPEED, 200, 1);
        sound(p.getLocation(), Sound.ENTITY_PIGLIN_ADMIRING_ITEM, 1f);
        return true;
    }

    private boolean hoglin(Player p) {
        Location facing = p.getLocation();
        facing.setPitch(0);
        Vector dir = facing.getDirection().multiply(1.4);
        Set<UUID> hit = new HashSet<>();
        sound(p.getLocation(), Sound.ENTITY_HOGLIN_ANGRY, 1f);
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!p.isOnline() || ticks++ >= 8) {
                    cancel();
                    return;
                }
                Vector v = dir.clone();
                v.setY(p.getVelocity().getY());
                p.setVelocity(v);
                for (LivingEntity le : nearby(p, 2)) {
                    if (hit.add(le.getUniqueId())) {
                        le.damage(6.0, p);
                        le.setVelocity(dir.clone().multiply(0.8).setY(0.5));
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    private boolean shulker(Player p) {
        LivingEntity target = target(p, 20);
        if (target == null) {
            plugin.message(p, "no-target");
            return false;
        }
        Location base = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.5));
        for (int i = 0; i < 3; i++) {
            Location at = base.clone().add(rand(0.6), rand(0.4), rand(0.6));
            ShulkerBullet bullet = p.getWorld().spawn(at, ShulkerBullet.class);
            bullet.setShooter(p);
            bullet.setTarget(target);
        }
        sound(p.getLocation(), Sound.ENTITY_SHULKER_SHOOT, 1f);
        return true;
    }

    private boolean warden(Player p) {
        RayTraceResult r = rayEntity(p, 15);
        if (r == null || !(r.getHitEntity() instanceof LivingEntity target)) {
            plugin.message(p, "no-target");
            return false;
        }
        beam(p, Particle.SONIC_BOOM, p.getEyeLocation().toVector().distance(r.getHitPosition()));
        target.damage(14.0, p);
        target.setVelocity(p.getEyeLocation().getDirection().multiply(1.2));
        sound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1f);
        return true;
    }

    private boolean dragon(Player p) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult hit = w.rayTraceBlocks(eye, dir, 12, FluidCollisionMode.NEVER, true);
        Location center = hit == null
                ? eye.clone().add(dir.clone().multiply(10))
                : hit.getHitPosition().toLocation(w);
        sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f);
        new BukkitRunnable() {
            int pulses = 0;

            @Override
            public void run() {
                if (!p.isOnline() || pulses++ >= 12) {
                    cancel();
                    return;
                }
                particle(Particle.PORTAL, center, 60, 2.0);
                particle(Particle.END_ROD, center, 10, 2.0);
                for (LivingEntity le : w.getNearbyLivingEntities(center, 4)) {
                    if (le != p && !(le instanceof ArmorStand)) le.damage(1.5, p);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    private boolean vex(Player p) {
        effect(p, PotionEffectType.INVISIBILITY, 160, 0);
        effect(p, PotionEffectType.SPEED, 160, 2);
        particle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 30, 0.5);
        sound(p.getLocation(), Sound.ENTITY_VEX_CHARGE, 1f);
        return true;
    }

    // ---------- passives ----------

    private static PotionEffectType passiveType(TokenType t) {
        return switch (t) {
            case ZOMBIE -> PotionEffectType.HEALTH_BOOST;
            case SPIDER -> PotionEffectType.JUMP_BOOST;
            case BLAZE -> PotionEffectType.FIRE_RESISTANCE;
            case PHANTOM -> PotionEffectType.SLOW_FALLING;
            case GUARDIAN -> PotionEffectType.WATER_BREATHING;
            case DROWNED -> PotionEffectType.DOLPHINS_GRACE;
            case PIGLIN -> PotionEffectType.HASTE;
            case HOGLIN -> PotionEffectType.RESISTANCE;
            case WARDEN -> PotionEffectType.NIGHT_VISION;
            case ENDER_DRAGON -> PotionEffectType.REGENERATION;
            case VEX -> PotionEffectType.SPEED;
            default -> null;
        };
    }

    private static int passiveAmp(TokenType t) {
        return t == TokenType.SPIDER ? 1 : 0;
    }

    public void startPassiveTask() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                EnumSet<TokenType> now = tokens.refresh(p);
                EnumSet<TokenType> before = previous.getOrDefault(p.getUniqueId(), EnumSet.noneOf(TokenType.class));

                for (TokenType t : before) {
                    PotionEffectType type = passiveType(t);
                    if (!now.contains(t) && type != null) p.removePotionEffect(type);
                }
                for (TokenType t : now) {
                    PotionEffectType type = passiveType(t);
                    if (type == null) continue;
                    int amp = passiveAmp(t);
                    PotionEffect cur = p.getPotionEffect(type);
                    if (cur == null || cur.getDuration() < 140 || cur.getAmplifier() < amp) {
                        p.addPotionEffect(new PotionEffect(type, 220, amp, false, false));
                    }
                }
                previous.put(p.getUniqueId(), EnumSet.copyOf(now.isEmpty() ? EnumSet.noneOf(TokenType.class) : now));
            }
        }, 20L, 20L);
    }
}
