package com.advera.avera;

import static org.junit.jupiter.api.Assertions.*;

import com.advera.avera.common.alchemy.AveraChemicalRecipes;
import com.advera.avera.common.alchemy.AveraChemicalRecipes.*;
import com.advera.avera.common.gear.RadiantGear;
import java.util.List;
import org.junit.jupiter.api.Test;

class RadiantGearTest {
    @Test
    void onlyExactCopperAndTwoBatchesMakeAnIngot() {
        for (boolean forge : List.of(true, false)) {
            var recipes = AveraChemicalRecipes.all(forge);
            var solution = recipes.get(3);
            assertEquals("medium", solution.heatTier());
            assertEquals(
                    List.of(ItemSpec.item("minecraft:copper_block", 1)), solution.itemInputs());
            assertEquals(
                    List.of(
                            new FluidSpec("mhera:sulfuric_acid", 200),
                            new FluidSpec("avera:unstable_mana", 200)),
                    solution.fluidInputs());
            assertEquals(
                    List.of(new FluidSpec("avera:radiant_copper_solution", 100)),
                    solution.fluidOutputs());
            var ingot = recipes.get(4);
            assertFalse(ingot.isHeated());
            assertEquals(
                    List.of(new FluidSpec("avera:radiant_copper_solution", 200)),
                    ingot.fluidInputs());
            assertEquals(
                    List.of(ItemSpec.item("minecraft:netherite_scrap", 1)), ingot.itemInputs());
            assertEquals(
                    List.of(ItemSpec.item("avera:radiant_copper_ingot", 1)), ingot.itemOutputs());
            var powder = recipes.get(5);
            assertEquals(
                    List.of(new FluidSpec("mhera:sodium_hydroxide", 200)), powder.fluidInputs());
            assertEquals(
                    List.of(
                            ItemSpec.item("avera:radiant_copper_dust", 1),
                            ItemSpec.item("mhera:organic_toxic_powder", 1),
                            ItemSpec.item("minecraft:fermented_spider_eye", 1)),
                    powder.itemInputs());
            assertEquals(List.of(ItemSpec.item("avera:ominous_powder", 1)), powder.itemOutputs());
            assertEquals(List.of(new FluidSpec("minecraft:water", 200)), powder.fluidOutputs());
        }
    }

    @Test
    void exactEquipmentIdsAndStackedSmithingCosts() {
        assertEquals("radiant_copper_gloves", RadiantGear.upgrade("aether:netherite_gloves", 1));
        assertEquals("radiant_copper_trident", RadiantGear.upgrade("minecraft:trident", 3));
        assertEquals("radiant_copper_trident", RadiantGear.upgrade("minecraft:trident", 64));
        assertEquals(3, RadiantGear.ingotCost("minecraft:trident"));
        for (int invalid : List.of(0, 1, 2))
            assertNull(RadiantGear.upgrade("minecraft:trident", invalid));
        for (String invalid :
                List.of(
                        "minecraft:diamond_sword",
                        "minecraft:netherite_ingot",
                        "minecraft:netherite_bow",
                        "other:netherite_sword",
                        "aether:diamond_gloves",
                        "avera:radiant_copper_sword")) assertNull(RadiantGear.upgrade(invalid, 1));
        for (String source :
                List.of(
                        "minecraft:netherite_sword",
                        "minecraft:bow",
                        "minecraft:crossbow",
                        "minecraft:shield")) {
            assertNotNull(RadiantGear.upgrade(source, 1));
            assertEquals(1, RadiantGear.ingotCost(source));
            assertNotNull(RadiantGear.upgrade(source, 64));
            assertNull(RadiantGear.upgrade(source, 0));
        }
    }

    @Test
    void arrowsScaleAfterMitigation() {
        assertEquals(1.92f, RadiantGear.magicDamage(3.84f));
        for (float amount : new float[] {0, -1, Float.NaN, Float.POSITIVE_INFINITY})
            assertEquals(0, RadiantGear.magicDamage(amount));
    }
}
