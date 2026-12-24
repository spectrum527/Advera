package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import com.advera.avera.compat.AetherGloves;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;

final class GearItems {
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

                public int getLevel() {
                    return Tiers.NETHERITE.getLevel();
                }

                public int getEnchantmentValue() {
                    return ENCHANTABILITY;
                }

                public Ingredient getRepairIngredient() {
                    return Ingredient.of(Gear.get(INGOT));
                }
            };

    static Item create(String path, Item.Properties p) {
        if (path.equals(DUST) || path.equals(POWDER)) return new Item(p);
        p.fireResistant();
        if (path.equals(INGOT)) return new Item(p);
        if (path.equals(SABER)) return new SaberItem(p);
        String kind = path.substring(PREFIX.length());
        return switch (kind) {
            case "sword" -> new SwordItem(COPPER, 3, -2.0f, p);
            case "pickaxe" -> new PickaxeItem(COPPER, 1, -2.5f, p);
            case "axe" -> new AxeItem(COPPER, 5, -2.7f, p);
            case "shovel" -> new ShovelItem(COPPER, 1.5f, -2.7f, p);
            case "hoe" -> new HoeItem(COPPER, -4, 0.4f, p);
            case "helmet", "chestplate", "leggings", "boots" -> CopperArmor.make(kind, p);
            case "gloves" -> AetherGloves.create(CopperArmor.MATERIAL, p.durability(TOOL_USES));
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

                        @Override
                        public AbstractArrow customArrow(AbstractArrow arrow) {
                            arrow.getPersistentData().putBoolean(GearEvents.ARCANE, true);
                            return arrow;
                        }
                    };
            case "crossbow" -> new CopperCrossbow(p.durability(CROSSBOW_USES));
            case "trident" -> new CopperTrident(p.durability(TRIDENT_USES));
            case "shield" ->
                    new ShieldItem(p.durability(SHIELD_USES)) {
                        @Override
                        public int getEnchantmentValue() {
                            return ENCHANTABILITY;
                        }

                        @Override
                        public boolean isValidRepairItem(ItemStack a, ItemStack b) {
                            return b.is(Gear.get(INGOT));
                        }

                        @Override
                        public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(
                                EquipmentSlot slot) {
                            if (slot != EquipmentSlot.MAINHAND)
                                return super.getDefaultAttributeModifiers(slot);
                            return ImmutableMultimap.of(
                                    Attributes.ATTACK_DAMAGE,
                                    new AttributeModifier(
                                            BASE_ATTACK_DAMAGE_UUID,
                                            "Shield strike",
                                            7,
                                            AttributeModifier.Operation.ADDITION),
                                    Attributes.ATTACK_SPEED,
                                    new AttributeModifier(
                                            BASE_ATTACK_SPEED_UUID,
                                            "Shield speed",
                                            -2.8,
                                            AttributeModifier.Operation.ADDITION));
                        }
                    };
            default -> throw new IllegalArgumentException(path);
        };
    }

    private static final class CopperCrossbow extends CrossbowItem {
        CopperCrossbow(Item.Properties p) {
            super(p);
        }

        @Override
        public int getEnchantmentValue() {
            return ENCHANTABILITY;
        }

        @Override
        public boolean isValidRepairItem(ItemStack a, ItemStack b) {
            return b.is(Gear.get(INGOT));
        }

        @Override
        public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
            return enchantment == Enchantments.INFINITY_ARROWS
                    || super.canApplyAtEnchantingTable(stack, enchantment);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(
                Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!isCharged(stack)) return super.use(level, player, hand);
            var previous = GearEvents.FIRING.get();
            GearEvents.FIRING.set(new GearEvents.Shot(player, stack));
            try {
                return super.use(level, player, hand);
            } finally {
                GearEvents.FIRING.set(previous);
            }
        }

        @Override
        public void releaseUsing(
                ItemStack stack, Level level, LivingEntity shooter, int remaining) {
            int before =
                    Gear.arrows(
                            shooter,
                            stack,
                            EnchantmentHelper.getItemEnchantmentLevel(
                                    Enchantments.INFINITY_ARROWS, stack));
            super.releaseUsing(stack, level, shooter, remaining);
            if (!level.isClientSide() && isCharged(stack)) Gear.refund(shooter, before);
        }
    }

    private static final class CopperTrident extends TridentItem {
        CopperTrident(Item.Properties p) {
            super(p);
        }

        @Override
        public int getEnchantmentValue() {
            return ENCHANTABILITY;
        }

        @Override
        public boolean isValidRepairItem(ItemStack a, ItemStack b) {
            return b.is(Gear.get(INGOT));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(
                Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (EnchantmentHelper.getRiptide(stack) == 0
                    || player.isInWaterOrRain()
                    || stack.getDamageValue() >= stack.getMaxDamage() - 1)
                return super.use(level, player, hand);
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }

        @Override
        public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
            int rank = EnchantmentHelper.getRiptide(stack);
            if (rank > 0 && !user.isInWaterOrRain() && user instanceof Player player) {
                if (getUseDuration(stack) - remaining < 10) return;
                if (!level.isClientSide())
                    stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
                Gear.launch(player, 0.75 * (1 + rank), CopperArmor.grounded(player));
                player.startAutoSpinAttack(20);
                return;
            }
            var previous = GearEvents.FIRING.get();
            GearEvents.FIRING.set(new GearEvents.Shot(user, stack));
            try {
                super.releaseUsing(stack, level, user, remaining);
            } finally {
                GearEvents.FIRING.set(previous);
            }
        }
    }
}
