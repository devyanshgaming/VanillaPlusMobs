
package com.devyanshgaming.vanillaplusmobs;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.ThreadLocalRandom;

public final class VanillaPlusMobs extends JavaPlugin implements Listener {

    private NamespacedKey enhancedKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        enhancedKey = new NamespacedKey(this, "enhanced_mob");
        getServer().getPluginManager().registerEvents(this, this);

        // Remove the old glowing outline.
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity mob : world.getLivingEntities()) {
                if (isEnhanced(mob)) {
                    mob.setGlowing(false);
                }
            }
        }

        // Red particle aura every 10 ticks.
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (!getConfig().getBoolean("red-glow", true)) return;

            for (World world : Bukkit.getWorlds()) {
                for (LivingEntity mob : world.getLivingEntities()) {
                    if (!isEnhanced(mob) || !mob.isValid() || mob.isDead()) continue;

                    Location center = mob.getLocation()
                            .add(0, mob.getHeight() * 0.5, 0);

                    world.spawnParticle(
                            Particle.DUST,
                            center,
                            5,
                            0.35,
                            Math.max(0.2, mob.getHeight() * 0.35),
                            0.35,
                            0,
                            new Particle.DustOptions(
                                    Color.fromRGB(220, 25, 35),
                                    1.15f
                            )
                    );
                }
            }
        }, 0L, 10L);

        getLogger().info("VanillaPlusMobs has been enabled!");
    }

    @EventHandler
    public void onNaturalSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;

        LivingEntity mob = event.getEntity();
        if (!isEligible(mob.getType())) return;

        double chance = Math.max(0.0, Math.min(1.0,
                getConfig().getDouble("enhanced-spawn-chance", 0.30)));

        if (ThreadLocalRandom.current().nextDouble() < chance) {
            makeEnhanced(mob);
        }
    }

    private boolean isEligible(EntityType type) {
        return type == EntityType.ZOMBIE
                || type == EntityType.SKELETON
                || type == EntityType.CREEPER
                || type == EntityType.SPIDER
                || type == EntityType.ENDERMAN;
    }

    private void makeEnhanced(LivingEntity mob) {
        if (isEnhanced(mob)) return;

        mob.getPersistentDataContainer().set(
                enhancedKey, PersistentDataType.BYTE, (byte) 1
        );

        AttributeInstance maxHealth = mob.getAttribute(Attribute.MAX_HEALTH);

        if (maxHealth != null) {
            double multiplier = Math.max(0.1,
                    getConfig().getDouble("health-multiplier", 2.0));

            double newMaxHealth = maxHealth.getBaseValue() * multiplier;
            maxHealth.setBaseValue(newMaxHealth);
            mob.setHealth(newMaxHealth);
        }

        mob.setGlowing(false);
    }

    private boolean isEnhanced(LivingEntity mob) {
        return mob.getPersistentDataContainer().has(
                enhancedKey, PersistentDataType.BYTE
        );
    }

    @EventHandler
    public void onMobDamage(EntityDamageByEntityEvent event) {
        Entity attacker = event.getDamager();

        if (attacker instanceof Projectile projectile
                && projectile.getShooter() instanceof Entity shooter) {
            attacker = shooter;
        }

        if (attacker instanceof LivingEntity living && isEnhanced(living)) {
            double multiplier = Math.max(0.0,
                    getConfig().getDouble("damage-multiplier", 1.5));

            event.setDamage(event.getDamage() * multiplier);
        }
    }

    @EventHandler
    public void onEnhancedMobDeath(EntityDeathEvent event) {
        LivingEntity mob = event.getEntity();
        if (!isEnhanced(mob)) return;

        switch (mob.getType()) {
            case ZOMBIE -> {
                addDrop(event, "bonus-drops.ZOMBIE.rotten-flesh",
                        Material.ROTTEN_FLESH);

                double chance = Math.max(0.0, Math.min(1.0,
                        getConfig().getDouble(
                                "bonus-drops.ZOMBIE.iron-ingot-chance", 0.05
                        )));

                if (ThreadLocalRandom.current().nextDouble() < chance) {
                    event.getDrops().add(new ItemStack(Material.IRON_INGOT));
                }
            }

            case SKELETON -> {
                addDrop(event, "bonus-drops.SKELETON.bone", Material.BONE);
                addDrop(event, "bonus-drops.SKELETON.arrow", Material.ARROW);
            }

            case CREEPER -> addDrop(event,
                    "bonus-drops.CREEPER.gunpowder", Material.GUNPOWDER);

            case SPIDER -> addDrop(event,
                    "bonus-drops.SPIDER.string", Material.STRING);

            case ENDERMAN -> addDrop(event,
                    "bonus-drops.ENDERMAN.ender-pearl", Material.ENDER_PEARL);

            default -> { }
        }
    }

    private void addDrop(EntityDeathEvent event, String path, Material material) {
        int amount = getConfig().getInt(path, 0);

        if (amount > 0) {
            event.getDrops().add(new ItemStack(material, amount));
        }
    }
}
