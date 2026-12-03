package com.advera.avera.qa;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** NeoForge 26.x (26.1.2 &amp; 26.2) version-specific QA helpers. */
public final class QaPlatform {

    private QaPlatform() {}

    public static void ensureDaytimeClear(MinecraftServer server, ServerLevel level) {
        var weather = level.getWeatherData();
        weather.setRaining(false);
        weather.setThundering(false);
        weather.setClearWeatherTime(100_000);
        level.dimensionType()
                .defaultClock()
                .ifPresent(
                        clock -> {
                            level.clockManager().setTotalTicks(clock, 6_000L);
                            level.clockManager().setPaused(clock, true);
                        });
    }

    public static Mob spawnZombie(ServerLevel level, double x, double y, double z) {
        return spawnMob(level, "minecraft:zombie", x, y, z);
    }

    public static Mob spawnVillager(ServerLevel level, double x, double y, double z) {
        return spawnMob(level, "minecraft:villager", x, y, z);
    }

    public static Mob spawnCow(ServerLevel level, double x, double y, double z) {
        return spawnMob(level, "minecraft:cow", x, y, z);
    }

    public static Mob spawnTamedWolf(
            ServerLevel level, Player owner, double x, double y, double z) {
        Mob mob = spawnMob(level, "minecraft:wolf", x, y, z);
        if (!(mob instanceof TamableAnimal tamable)) {
            throw new AssertionError("Expected TamableAnimal for minecraft:wolf, got: " + mob);
        }
        tamable.tame(owner);
        return mob;
    }

    private static Mob spawnMob(ServerLevel level, String entityId, double x, double y, double z) {
        EntityType<?> type =
                BuiltInRegistries.ENTITY_TYPE
                        .getOptional(Identifier.parse(entityId))
                        .orElseThrow(() -> new AssertionError("Missing entity type: " + entityId));
        Entity created = type.create(level, EntitySpawnReason.COMMAND);
        if (!(created instanceof Mob mob)) {
            throw new AssertionError("Failed to create Mob " + entityId + ": " + created);
        }
        mob.setPos(x, y, z);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        if (!level.addFreshEntity(mob)) {
            throw new AssertionError("Failed to add " + entityId + " to level");
        }
        return mob;
    }

    public static void setGuaranteedMainHandDrop(Mob mob, ItemStack item) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, item);
        mob.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
    }

    public static boolean hasEnchantmentRegistered(ServerLevel level, String enchantId) {
        Identifier key = Identifier.tryParse(enchantId);
        if (key == null) {
            return false;
        }
        return level.registryAccess()
                .lookup(Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ResourceKey.create(Registries.ENCHANTMENT, key)))
                .isPresent();
    }

    public static int enchantmentMaxLevel(ServerLevel level, String enchantId) {
        Identifier key = Identifier.tryParse(enchantId);
        if (key == null) {
            return 0;
        }
        return level.registryAccess()
                .lookup(Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ResourceKey.create(Registries.ENCHANTMENT, key)))
                .map(holder -> holder.value().getMaxLevel())
                .orElse(0);
    }

    public static boolean hasDamageTypeRegistered(ServerLevel level, String damageTypeId) {
        Identifier key = Identifier.tryParse(damageTypeId);
        if (key == null) {
            return false;
        }
        return level.registryAccess()
                .lookup(Registries.DAMAGE_TYPE)
                .flatMap(reg -> reg.get(ResourceKey.create(Registries.DAMAGE_TYPE, key)))
                .isPresent();
    }
}
