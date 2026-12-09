package me.tokensmp;

import java.util.EnumSet;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.SmallFireball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class TokenListener implements Listener {
    private final TokenSMP plugin;
    private final TokenService tokens;
    private final AbilityService abilities;

    public TokenListener(TokenSMP plugin, TokenService tokens, AbilityService abilities) {
        this.plugin = plugin;
        this.tokens = tokens;
        this.abilities = abilities;
    }

    // ---------- using tokens ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        TokenType held = tokens.tokenOf(e.getItem());
        if (held == null) return;
        e.setCancelled(true); // stops heads from being placed
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player p = e.getPlayer();
        if (held.isAdmin() && !p.isSneaking()) {
            abilities.cycleAdmin(p);
            return;
        }
        if (p.isSneaking()) abilities.use(p, held);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (tokens.tokenOf(e.getItemInHand()) != null) e.setCancelled(true);
    }

    // ---------- token items on the ground ----------

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        if (tokens.tokenOf(e.getEntity().getItemStack()) != null) {
            e.getEntity().setUnlimitedLifetime(true);
        }
    }

    // ---------- passive abilities ----------

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        Entity entity = e.getEntity();
        DamageCause cause = e.getCause();

        if (entity instanceof Item item) {
            if (tokens.tokenOf(item.getItemStack()) != null && cause != DamageCause.VOID) {
                e.setCancelled(true);
            }
            return;
        }
        if (!(entity instanceof Player p)) return;
        EnumSet<TokenType> set = tokens.carried(p);
        if (set.isEmpty()) return;

        if (set.contains(TokenType.CREEPER)
                && (cause == DamageCause.BLOCK_EXPLOSION || cause == DamageCause.ENTITY_EXPLOSION)) {
            e.setCancelled(true);
            return;
        }
        if ((set.contains(TokenType.SLIME) || set.contains(TokenType.ENDER_DRAGON)) && cause == DamageCause.FALL) {
            e.setCancelled(true);
            return;
        }
        if (set.contains(TokenType.MAGMA_CUBE)
                && (cause == DamageCause.LAVA || cause == DamageCause.HOT_FLOOR
                || cause == DamageCause.FIRE_TICK || cause == DamageCause.FIRE)) {
            e.setCancelled(true);
            p.setFireTicks(0);
            return;
        }

        if (e instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (set.contains(TokenType.GHAST) && (damager instanceof LargeFireball || damager instanceof SmallFireball)) {
                e.setCancelled(true);
                return;
            }
            if (set.contains(TokenType.SKELETON) && damager instanceof AbstractArrow) {
                e.setDamage(e.getDamage() * 0.5);
            }
            if (set.contains(TokenType.ENDERMAN) && damager instanceof LivingEntity
                    && ThreadLocalRandom.current().nextDouble() < 0.15) {
                e.setCancelled(true);
                if (plugin.particles()) {
                    p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3, 0.2);
                }
                if (plugin.sounds()) {
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.4f);
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        PotionEffect incoming = e.getNewEffect();
        if (incoming == null) return;
        EnumSet<TokenType> set = tokens.carried(p);
        if (set.isEmpty()) return;
        PotionEffectType type = incoming.getType();
        if ((type.equals(PotionEffectType.POISON) && set.contains(TokenType.WITCH))
                || (type.equals(PotionEffectType.WITHER) && set.contains(TokenType.WITHER_SKELETON))
                || (type.equals(PotionEffectType.LEVITATION) && set.contains(TokenType.SHULKER))
                || (type.equals(PotionEffectType.DARKNESS) && set.contains(TokenType.WARDEN))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        boolean marked = e.getEntity().getPersistentDataContainer()
                .has(plugin.safeKey(), PersistentDataType.BYTE);
        if (marked && !plugin.getConfig().getBoolean("break-blocks", false)) {
            e.blockList().clear();
        }
    }

    // ---------- join / quit ----------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        tokens.refresh(p);
        if (p.hasPlayedBefore() || !plugin.getConfig().getBoolean("first-join.enabled", true)) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            TokenType rolled = tokens.roll();
            if (rolled == null) return;
            tokens.give(p, rolled, 1);
            plugin.message(p, "first-join", "token", tokens.name(rolled));
            if (plugin.particles()) {
                p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.3);
            }
            if (plugin.sounds()) {
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            }
        }, 40L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        tokens.forget(e.getPlayer().getUniqueId());
        abilities.forget(e.getPlayer().getUniqueId());
    }
}
