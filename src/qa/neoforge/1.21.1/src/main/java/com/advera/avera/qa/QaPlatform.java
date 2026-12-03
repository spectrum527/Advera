package com.advera.avera.qa;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/** NeoForge 1.21.1 version-specific QA helpers. */
public final class QaPlatform {

    private QaPlatform() {}

    public static void ensureDaytimeClear(MinecraftServer server, ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.setDayTime(6_000L);
        level.setWeatherParameters(100_000, 0, false, false);
    }

    public static Mob spawnZombie(ServerLevel level, double x, double y, double z) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) {
            throw new AssertionError("Failed to create Zombie");
        }
        zombie.setPos(x, y, z);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        if (!level.addFreshEntity(zombie)) {
            throw new AssertionError("Failed to add Zombie to level");
        }
        return zombie;
    }

    public static Mob spawnVillager(ServerLevel level, double x, double y, double z) {
        Villager villager = EntityType.VILLAGER.create(level);
        if (villager == null) {
            throw new AssertionError("Failed to create Villager");
        }
        villager.setPos(x, y, z);
        villager.setNoAi(true);
        villager.setPersistenceRequired();
        if (!level.addFreshEntity(villager)) {
            throw new AssertionError("Failed to add Villager to level");
        }
        return villager;
    }

    public static Mob spawnCow(ServerLevel level, double x, double y, double z) {
        Cow cow = EntityType.COW.create(level);
        if (cow == null) {
            throw new AssertionError("Failed to create Cow");
        }
        cow.setPos(x, y, z);
        cow.setNoAi(true);
        cow.setPersistenceRequired();
        if (!level.addFreshEntity(cow)) {
            throw new AssertionError("Failed to add Cow to level");
        }
        return cow;
    }

    public static Mob spawnTamedWolf(
            ServerLevel level, Player owner, double x, double y, double z) {
        Wolf wolf = EntityType.WOLF.create(level);
        if (wolf == null) {
            throw new AssertionError("Failed to create Wolf");
        }
        wolf.setPos(x, y, z);
        wolf.tame(owner);
        wolf.setNoAi(true);
        wolf.setPersistenceRequired();
        if (!level.addFreshEntity(wolf)) {
            throw new AssertionError("Failed to add tamed Wolf to level");
        }
        return wolf;
    }

    public static void setGuaranteedMainHandDrop(Mob mob, ItemStack item) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, item);
        mob.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
    }

    public static boolean hasEnchantmentRegistered(ServerLevel level, String enchantId) {
        ResourceLocation key = ResourceLocation.tryParse(enchantId);
        if (key == null) {
            return false;
        }
        return level.registryAccess()
                .lookup(Registries.ENCHANTMENT)
                .flatMap(reg -> reg.get(ResourceKey.create(Registries.ENCHANTMENT, key)))
                .isPresent();
    }

    public static int enchantmentMaxLevel(ServerLevel level, String enchantId) {
        ResourceLocation key = ResourceLocation.tryParse(enchantId);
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
        ResourceLocation key = ResourceLocation.tryParse(damageTypeId);
        if (key == null) {
            return false;
        }
        return level.registryAccess()
                .lookup(Registries.DAMAGE_TYPE)
                .flatMap(reg -> reg.get(ResourceKey.create(Registries.DAMAGE_TYPE, key)))
                .isPresent();
    }
}
