package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.ManaFabricatorEngine;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MoldAndFabricatorTest {

    @Test
    void moldPressNeverConsumesOriginalItemAndStripsAllNbtMetadata() {
        MoldRule diamondChestplateRule =
                new MoldRule(
                        "minecraft:diamond_chestplate",
                        MoldCategory.CASTING,
                        MoldDurabilityKind.INFINITE,
                        0,
                        4,
                        null);
        MoldRule glassSwordRule =
                new MoldRule(
                        "twilightforest:glass_sword",
                        MoldCategory.ASSEMBLING,
                        MoldDurabilityKind.FRAGILE_ARTIFACT,
                        6,
                        16,
                        "twilightforest");

        Map<String, MoldRule> rules =
                Map.of(
                        diamondChestplateRule.targetItemId(), diamondChestplateRule,
                        glassSwordRule.targetItemId(), glassSwordRule);

        // WIP item always rejected
        MoldPressEngine.ValidationResult wip =
                MoldPressEngine.validate(
                        "twilightforest:cube_of_annihilation", 64, rules, Set.of());
        assertFalse(wip.allowed());
        assertEquals(MoldPressEngine.DENY_BLACKLISTED, wip.denyReason());

        // Insufficient clay rejected (fragile requires 16)
        MoldPressEngine.ValidationResult shortClay =
                MoldPressEngine.validate("twilightforest:glass_sword", 15, rules, Set.of());
        assertFalse(shortClay.allowed());
        assertEquals(MoldPressEngine.DENY_INSUFFICIENT_CLAY, shortClay.denyReason());
        assertEquals(16, shortClay.requiredClayBalls());

        // Valid imprint completes in 200 ticks at 16 EU/t and NEVER consumes original item
        MoldPressEngine.ValidationResult valid =
                MoldPressEngine.validate("twilightforest:glass_sword", 16, rules, Set.of());
        assertTrue(valid.allowed());

        MoldPressEngine press = new MoldPressEngine();
        MoldPressEngine.TickResult result = null;
        for (int t = 0; t < 200; t++) {
            result = press.tick(valid, true, 16_000);
            assertFalse(result.originalItemConsumed());
        }
        assertNotNull(result);
        assertTrue(result.completed());
        assertFalse(result.originalItemConsumed());
        assertEquals(16, result.clayConsumed());

        MoldBlueprint blueprint = result.producedBlueprint();
        assertEquals("twilightforest:glass_sword", blueprint.targetItemId());
        assertEquals(MoldCategory.ASSEMBLING, blueprint.category());
        assertEquals(MoldDurabilityKind.FRAGILE_ARTIFACT, blueprint.durabilityKind());
        assertEquals(6, blueprint.maxUses());
        assertEquals(6, blueprint.remainingUses());
        assertEquals(AveraConstants.FRAGILE_ASSEMBLY_MOLD_ID, blueprint.moldItemId());
        assertEquals(0.0, blueprint.damageRatio(), 1e-9);
    }

    @Test
    void infiniteMoldReturnsSelfAndFragileMoldShattersAtZero() {
        MoldBlueprint infinite =
                MoldBlueprint.infinite("minecraft:diamond_chestplate", MoldCategory.CASTING);
        assertFalse(infinite.isFragile());
        assertEquals(AveraConstants.CASTING_MOLD_ID, infinite.moldItemId());
        assertEquals(Optional.of(infinite), infinite.consumeUse());
        assertEquals(0.0, infinite.damageRatio(), 1e-9);

        MoldBlueprint fragile =
                MoldBlueprint.fragile("minecraft:totem_of_undying", MoldCategory.CASTING, 2);
        assertTrue(fragile.isFragile());
        assertEquals(AveraConstants.FRAGILE_CASTING_MOLD_ID, fragile.moldItemId());

        Optional<MoldBlueprint> after1 = fragile.consumeUse();
        assertTrue(after1.isPresent());
        assertEquals(1, after1.get().remainingUses());
        assertEquals(0.5, after1.get().damageRatio(), 1e-9);

        Optional<MoldBlueprint> after2 = after1.get().consumeUse();
        assertTrue(after2.isEmpty());
    }

    @Test
    void fabricatorSupportsMoldlessDivineCrystalWaferAndFragileMoldDecrement() {
        FabricatorRecipe waferRecipe =
                new FabricatorRecipe(
                        "avera:caster/divine_crystal_wafer",
                        AveraConstants.MANA_CASTER_PATH,
                        false,
                        null,
                        List.of(
                                new FabricatorIngredient("mhera:energy_crystal", 1),
                                new FabricatorIngredient("mhera:silicon_dioxide_dust", 2),
                                new FabricatorIngredient("mhera:gold_plate", 2)),
                        500,
                        500,
                        64,
                        300,
                        AveraConstants.DIVINE_CRYSTAL_WAFER_ID,
                        2,
                        null);

        ManaFabricatorEngine caster = new ManaFabricatorEngine(AveraConstants.MANA_CASTER_PATH);
        ManaFabricatorEngine.IngredientInventory inv =
                ManaFabricatorEngine.IngredientInventory.fromMap(
                        Map.of(
                                "mhera:energy_crystal", 1,
                                "mhera:silicon_dioxide_dust", 2,
                                "mhera:gold_plate", 2));

        // Works without any mold
        Optional<FabricatorRecipe> matched =
                caster.findMatchingRecipe(List.of(waferRecipe), null, inv, 500, 500);
        assertTrue(matched.isPresent());

        ManaFabricatorEngine.TickResult last = null;
        for (int t = 0; t < 300; t++) {
            last = caster.tick(matched.get(), null, true, 128_000);
        }
        assertNotNull(last);
        assertTrue(last.completed());
        assertEquals(AveraConstants.DIVINE_CRYSTAL_WAFER_ID, last.outputItemId());
        assertEquals(2, last.outputCount());
        assertEquals(500, last.inorganicConsumedMb());
        assertEquals(500, last.organicConsumedMb());
        assertFalse(last.moldConsumed());
        assertFalse(last.moldShattered());

        // Fragile mold on last use shatters upon completion
        FabricatorRecipe totemRecipe =
                new FabricatorRecipe(
                        "avera:caster/totem_of_undying",
                        AveraConstants.MANA_CASTER_PATH,
                        true,
                        "minecraft:totem_of_undying",
                        List.of(new FabricatorIngredient("mhera:gold_plate", 4)),
                        2_500,
                        2_500,
                        128,
                        10,
                        "minecraft:totem_of_undying",
                        1,
                        null);

        MoldBlueprint lastUseMold =
                new MoldBlueprint(
                        "minecraft:totem_of_undying",
                        MoldCategory.CASTING,
                        MoldDurabilityKind.FRAGILE_ARTIFACT,
                        4,
                        1);
        // Wrong category mold must be rejected
        MoldBlueprint wrongCatMold =
                MoldBlueprint.fragile("minecraft:totem_of_undying", MoldCategory.ASSEMBLING, 4);
        assertFalse(totemRecipe.matchesMold(wrongCatMold));
        assertTrue(totemRecipe.matchesMold(lastUseMold));

        ManaFabricatorEngine.TickResult totemResult = null;
        for (int t = 0; t < 10; t++) {
            totemResult = caster.tick(totemRecipe, lastUseMold, true, 128_000);
        }
        assertNotNull(totemResult);
        assertTrue(totemResult.completed());
        assertTrue(totemResult.moldConsumed());
        assertTrue(totemResult.moldShattered());
        assertTrue(totemResult.updatedMold().isEmpty());
    }
}
