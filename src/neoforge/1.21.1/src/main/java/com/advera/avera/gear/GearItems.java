package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.compat.AetherGloves;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class GearItems {
    private static final DeferredRegister<ArmorMaterial> MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, "avera");
    private static final Holder<ArmorMaterial> ARMOR =
            MATERIALS.register(
                    "radiant_copper",
                    () ->
                            new ArmorMaterial(
                                    Map.of(
                                            ArmorItem.Type.HELMET,
                                            3,
                                            ArmorItem.Type.CHESTPLATE,
                                            8,
                                            ArmorItem.Type.LEGGINGS,
                                            6,
                                            ArmorItem.Type.BOOTS,
                                            3),
                                    ENCHANTABILITY,
                                    SoundEvents.ARMOR_EQUIP_NETHERITE,
                                    () -> Ingredient.of(Gear.get(INGOT)),
                                    List.of(
                                            new ArmorMaterial.Layer(
                                                    ResourceLocation.fromNamespaceAndPath(
                                                            "avera", "radiant_copper"))),
                                    3,
                                    0.1f));
    private static final Tier COPPER =
            new Tier() {
                public int getUses() {
                    return TOOL_USES;
                }

                public float getSpeed() {
                    return MINING_SPEED;
                }

                public float getAttackDamageBonus() {
                    return Tiers.NETHERITE.getAttackDamageBonus();
                }

                public TagKey<Block> getIncorrectBlocksForDrops() {
                    return Tiers.NETHERITE.getIncorrectBlocksForDrops();
                }

                public int getEnchantmentValue() {
                    return ENCHANTABILITY;
                }

                public Ingredient getRepairIngredient() {
                    return Ingredient.of(Gear.get(INGOT));
                }
            };

    static net.minecraft.world.entity.LightningBolt bolt(
            net.minecraft.server.level.ServerLevel level) {
        return new net.minecraft.world.entity.LightningBolt(
                net.minecraft.world.entity.EntityType.LIGHTNING_BOLT, level);
    }

    static void install(IEventBus bus) {
        MATERIALS.register(bus);
    }

    static Holder<MobEffect> resistance() {
        return MobEffects.DAMAGE_RESISTANCE;
    }

    static Item create(String path, Item.Properties p) {
        if (path.equals(DUST) || path.equals(POWDER)) return new Item(p);
        p.fireResistant();
        if (path.equals(INGOT)) return new Item(p);
        if (path.equals(SABER)) return new SaberItem(p);
        String kind = path.substring(PREFIX.length());
        return switch (kind) {
            case "sword" ->
                    new SwordItem(COPPER, p.attributes(SwordItem.createAttributes(COPPER, 3, -2)));
            case "pickaxe" ->
                    new PickaxeItem(
                            COPPER, p.attributes(DiggerItem.createAttributes(COPPER, 1, -2.5f)));
            case "axe" ->
                    new AxeItem(
                            COPPER, p.attributes(DiggerItem.createAttributes(COPPER, 5, -2.7f)));
            case "shovel" ->
                    new ShovelItem(
                            COPPER, p.attributes(DiggerItem.createAttributes(COPPER, 1.5f, -2.7f)));
            case "hoe" ->
                    new HoeItem(
                            COPPER, p.attributes(DiggerItem.createAttributes(COPPER, -4, 0.4f)));
            case "helmet", "chestplate", "leggings", "boots" -> {
                var type = ArmorItem.Type.valueOf(kind.toUpperCase(java.util.Locale.ROOT));
                yield new ArmorItem(ARMOR, type, p.durability(type.getDurability(ARMOR_FACTOR)));
            }
            case "gloves" -> AetherGloves.create(ARMOR, p.durability(TOOL_USES));
            case "bow" ->
                    new BowItem(p.durability(BOW_USES)) {
                        @Override
                        public int getEnchantmentValue() {
                            return ENCHANTABILITY;
                        }

                        @Override
                        public boolean isValidRepairItem(ItemStack a, ItemStack b) {
                            return b.is(Gear.get(INGOT));
                        }
                    };
            case "crossbow" ->
                    new CopperCrossbow(
                            p.durability(CROSSBOW_USES)
                                    .component(
                                            DataComponents.CHARGED_PROJECTILES,
                                            ChargedProjectiles.EMPTY));
            case "trident" ->
                    new CopperTrident(
                            p.durability(TRIDENT_USES)
                                    .component(
                                            DataComponents.TOOL, TridentItem.createToolProperties())
                                    .attributes(TridentItem.createAttributes()));
            case "shield" ->
                    new ShieldItem(
                            p.durability(SHIELD_USES)
                                    .component(
                                            DataComponents.BANNER_PATTERNS,
                                            BannerPatternLayers.EMPTY)
                                    .attributes(GearAttributes.shield())) {
                        @Override
                        public int getEnchantmentValue() {
                            return ENCHANTABILITY;
                        }

                        @Override
                        public boolean isValidRepairItem(ItemStack a, ItemStack b) {
                            return b.is(Gear.get(INGOT));
                        }
                    };
            default -> throw new IllegalArgumentException(path);
        };
    }
}
