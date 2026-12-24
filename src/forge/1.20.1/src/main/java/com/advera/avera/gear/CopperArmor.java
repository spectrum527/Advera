package com.advera.avera.gear;

import static com.advera.avera.common.gear.RadiantGear.*;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;

final class CopperArmor {
    static final ArmorMaterial MATERIAL =
            new ArmorMaterial() {
                public int getDurabilityForType(ArmorItem.Type slot) {
                    return ArmorMaterials.NETHERITE.getDurabilityForType(slot) / 37 * ARMOR_FACTOR;
                }

                public int getDefenseForType(ArmorItem.Type slot) {
                    return ArmorMaterials.NETHERITE.getDefenseForType(slot);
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
        ArmorItem.Type slot = ArmorItem.Type.valueOf(kind.toUpperCase(java.util.Locale.ROOT));
        return new ArmorItem(MATERIAL, slot, p);
    }

    static boolean grounded(Player player) {
        return player.onGround();
    }
}
