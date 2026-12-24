package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;

final class CopperArmor {
    static final ArmorMaterial MATERIAL =
            new ArmorMaterial() {
                public int getDurabilityForSlot(EquipmentSlot slot) {
                    return ArmorMaterials.NETHERITE.getDurabilityForSlot(slot) / 37 * ARMOR_FACTOR;
                }

                public int getDefenseForSlot(EquipmentSlot slot) {
                    return ArmorMaterials.NETHERITE.getDefenseForSlot(slot);
                }

                public int getEnchantmentValue() {
                    return ENCHANTABILITY;
                }

                public SoundEvent getEquipSound() {
                    return ArmorMaterials.NETHERITE.getEquipSound();
                }

                public Ingredient getRepairIngredient() {
                    return Ingredient.of(Gear.get(INGOT));
                }

                public String getName() {
                    return "avera:radiant_copper";
                }

                public float getToughness() {
                    return ArmorMaterials.NETHERITE.getToughness();
                }

                public float getKnockbackResistance() {
                    return ArmorMaterials.NETHERITE.getKnockbackResistance();
                }
            };

    static Item make(String kind, Item.Properties p) {
        EquipmentSlot slot =
                switch (kind) {
                    case "helmet" -> EquipmentSlot.HEAD;
                    case "chestplate" -> EquipmentSlot.CHEST;
                    case "leggings" -> EquipmentSlot.LEGS;
                    default -> EquipmentSlot.FEET;
                };
        return new ArmorItem(MATERIAL, slot, p);
    }

    static boolean grounded(Player player) {
        return player.isOnGround();
    }
}
