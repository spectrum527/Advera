package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.compat.AetherGloves;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.equipment.*;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.bus.api.IEventBus;

final class GearItems {
    private static final TagKey<Item> REPAIR =
            TagKey.create(
                    Registries.ITEM,
                    Identifier.fromNamespaceAndPath("avera", "radiant_copper_repair"));
    private static final ToolMaterial COPPER =
            new ToolMaterial(
                    ToolMaterial.NETHERITE.incorrectBlocksForDrops(),
                    TOOL_USES,
                    MINING_SPEED,
                    ToolMaterial.NETHERITE.attackDamageBonus(),
                    ENCHANTABILITY,
                    REPAIR);
    private static final ArmorMaterial ARMOR =
            new ArmorMaterial(
                    ARMOR_FACTOR,
                    ArmorMaterials.NETHERITE.defense(),
                    ENCHANTABILITY,
                    ArmorMaterials.NETHERITE.equipSound(),
                    ArmorMaterials.NETHERITE.toughness(),
                    ArmorMaterials.NETHERITE.knockbackResistance(),
                    REPAIR,
                    ResourceKey.create(
                            EquipmentAssets.ROOT_ID,
                            Identifier.fromNamespaceAndPath("avera", "radiant_copper")));

    static net.minecraft.world.entity.LightningBolt bolt(
            net.minecraft.server.level.ServerLevel level) {
        return (net.minecraft.world.entity.LightningBolt)
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .getOptional(Identifier.parse("minecraft:lightning_bolt"))
                        .orElseThrow()
                        .create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
    }

    static void install(IEventBus bus) {
        MODERN.forEach(kind -> GearRegistration.register(PREFIX + kind));
    }

    static Holder<MobEffect> resistance() {
        return MobEffects.RESISTANCE;
    }

    static Item create(String path, Item.Properties p) {
        if (path.equals(DUST) || path.equals(POWDER)) return new Item(p);
        p.fireResistant();
        if (path.equals(INGOT)) return new Item(p);
        if (path.equals(SABER)) return new SaberItem(p);
        String kind = path.substring(PREFIX.length());
        p.repairable(REPAIR).enchantable(ENCHANTABILITY);
        return switch (kind) {
            case "sword" -> new Item(p.sword(COPPER, 3, -2));
            case "pickaxe" -> new Item(p.pickaxe(COPPER, 1, -2.5f));
            case "axe" -> new AxeItem(COPPER, 5, -2.7f, p);
            case "shovel" -> new ShovelItem(COPPER, 1.5f, -2.7f, p);
            case "hoe" -> new HoeItem(COPPER, -4, .4f, p);
            case "helmet", "chestplate", "leggings", "boots" ->
                    new Item(
                            p.humanoidArmor(
                                    ARMOR,
                                    ArmorType.valueOf(kind.toUpperCase(java.util.Locale.ROOT))));
            case "horse_armor" -> new Item(p.horseArmor(ARMOR));
            case "nautilus_armor" -> new Item(p.nautilusArmor(ARMOR));
            case "gloves" -> AetherGloves.create(ARMOR, p.durability(TOOL_USES));
            case "bow" -> new BowItem(p.durability(BOW_USES));
            case "crossbow" ->
                    new CopperCrossbow(
                            p.durability(CROSSBOW_USES)
                                    .component(
                                            DataComponents.CHARGED_PROJECTILES,
                                            ChargedProjectiles.EMPTY));
            case "trident" ->
                    new CopperTrident(
                            p.durability(TRIDENT_USES)
                                    .attributes(TridentItem.createAttributes())
                                    .component(
                                            DataComponents.TOOL, TridentItem.createToolProperties())
                                    .component(DataComponents.WEAPON, new Weapon(1)));
            case "shield" ->
                    new ShieldItem(
                            p.durability(SHIELD_USES)
                                    .attributes(GearAttributes.shield())
                                    .equippableUnswappable(EquipmentSlot.OFFHAND)
                                    .component(
                                            DataComponents.BANNER_PATTERNS,
                                            BannerPatternLayers.EMPTY)
                                    .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK)
                                    .delayedComponent(
                                            DataComponents.BLOCKS_ATTACKS,
                                            lookup ->
                                                    new BlocksAttacks(
                                                            .25f,
                                                            1f,
                                                            List.of(
                                                                    new BlocksAttacks
                                                                            .DamageReduction(
                                                                            90,
                                                                            Optional.empty(),
                                                                            0,
                                                                            1)),
                                                            new BlocksAttacks.ItemDamageFunction(
                                                                    3, 1, 1),
                                                            Optional.of(
                                                                    lookup.lookupOrThrow(
                                                                                    Registries
                                                                                            .DAMAGE_TYPE)
                                                                            .getOrThrow(
                                                                                    DamageTypeTags
                                                                                            .BYPASSES_SHIELD)),
                                                            Optional.of(SoundEvents.SHIELD_BLOCK),
                                                            Optional.of(
                                                                    SoundEvents.SHIELD_BREAK))));
            case "spear" ->
                    new Item(p.spear(COPPER, .9f, 1.2f, .4f, 2.5f, 9f, 5.5f, 5.1f, 8.75f, 4.6f));
            default -> throw new IllegalArgumentException(path);
        };
    }
}
