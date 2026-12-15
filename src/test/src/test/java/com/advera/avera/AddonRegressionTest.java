package com.advera.avera;

import static org.junit.jupiter.api.Assertions.*;

import com.advera.avera.common.catalog.*;
import com.advera.avera.common.mana.*;
import com.advera.avera.common.mold.*;
import com.advera.avera.common.quench.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AddonRegressionTest {
    private static final class Registry implements PresenceFilter {
        private final List<String> rejected = new ArrayList<>();
        boolean hasEnchantment;

        @Override
        public boolean isModLoaded(String id) {
            return true;
        }

        @Override
        public boolean itemExists(String id) {
            return true;
        }

        @Override
        public boolean entityExists(String id) {
            return false;
        }

        @Override
        public boolean enchantmentExists(String id) {
            return hasEnchantment;
        }

        @Override
        public void invalidInjection(MheraInjectionRecipe recipe) {
            rejected.add(recipe.id());
        }
    }

    @Test
    void repeatedItemsAndFluidsMustAllFit() {
        var engine = new ManaFabricatorEngine("mana_caster");
        for (String fluid : List.of("minecraft:water", "avera:inorganic_mana")) {
            var item = new FabricatorIngredient("minecraft:apple", 2);
            var amount = new FluidAmount(fluid, 250);
            var recipe =
                    new FabricatorRecipe(
                            "test:batch",
                            "mana_caster",
                            false,
                            null,
                            List.of(item, item),
                            0,
                            0,
                            4,
                            1,
                            "minecraft:bread",
                            1,
                            null,
                            List.of(amount, amount));
            assertEquals(List.of(new FluidAmount(fluid, 500)), recipe.effectiveFluidInputs());
            for (int count : new int[] {2, 4})
                for (int mb : new int[] {250, 500}) {
                    var selected =
                            engine.findMatchingRecipe(
                                    List.of(recipe),
                                    null,
                                    ManaFabricatorEngine.IngredientInventory.fromMap(
                                            Map.of("minecraft:apple", count)),
                                    ManaFabricatorEngine.FluidInventory.fromMap(Map.of(fluid, mb)));
                    var result = engine.tick(selected.orElse(null), null, true, 4);
                    assertEquals(count == 4 && mb == 500, result.completed());
                    if (!result.completed()) assertEquals(0, result.feConsumed());
                }
        }
    }

    @Test
    void overlappingTagsAndExactItemsReserveDistinctUnitsInEitherOrder() {
        var tag = new FabricatorIngredient("#test:fruit", 3);
        var exact = new FabricatorIngredient("apple", 2);
        for (var demands : List.of(List.of(tag, exact), List.of(exact, tag))) {
            for (var items : List.of(List.of("apple", "pear"), List.of("pear", "apple"))) {
                int[] counts = {2, 3};
                var plan =
                        new FabricatorInputs(
                                2,
                                i -> counts[i],
                                (i, id) -> id.equals("#test:fruit") || id.equals(items.get(i)));
                assertTrue(plan.canSupply(demands));
                assertEquals(2, plan.reserved(0));
                assertEquals(3, plan.reserved(1));
                counts[1]--;
                assertFalse(plan.canSupply(demands));
                assertThrows(IllegalStateException.class, () -> plan.reserved(0));
            }
        }
    }

    @Test
    void transitiveTagOverlapCanReassignMultipleSlots() {
        var plan =
                new FabricatorInputs(
                        3,
                        i -> 4,
                        (i, id) ->
                                switch (id) {
                                    case "#ab" -> i <= 1;
                                    case "#bc" -> i >= 1;
                                    default -> i == 0;
                                });
        assertTrue(
                plan.canSupply(
                        List.of(
                                new FabricatorIngredient("#ab", 4),
                                new FabricatorIngredient("#bc", 4),
                                new FabricatorIngredient("a", 4))));
        for (int i = 0; i < 3; i++) assertEquals(4, plan.reserved(i));
    }

    @Test
    void lostOptionalEnchantmentIsPrunedAndCannotSpend() {
        var registry = new Registry();
        var recipe =
                QuenchRecipe.symmetric(
                        "test:missing",
                        1,
                        List.of(20),
                        List.of(8),
                        List.of(1),
                        List.of(),
                        null,
                        null);
        registry.hasEnchantment = true;
        assertEquals(
                List.of(recipe), RecipeCatalogPruner.pruneQuenchRecipes(List.of(recipe), registry));
        registry.hasEnchantment = false;
        assertTrue(RecipeCatalogPruner.pruneQuenchRecipes(List.of(recipe), registry).isEmpty());
        var result = new QuencherEngine().tickRecipe(false, recipe, 0, List.of(), 100, 100, 100);
        assertFalse(result.completed());
        assertEquals(
                0, result.feConsumed() + result.inorganicConsumedMb() + result.organicConsumedMb());
    }

    @Test
    void singleResultProcessorsRejectMultiOutputWithoutDroppingSideProducts() {
        var registry = new Registry();
        var out = new MheraInjectionRecipe.OutputStack("minecraft:apple", 1);
        for (String machine :
                List.of("macerator", "extractor", "compressor", "electric_furnace", "centrifuge")) {
            var one =
                    new MheraInjectionRecipe(
                            "test:one", machine, "minecraft:dirt", 1, List.of(out), 0, null);
            var two =
                    new MheraInjectionRecipe(
                            "test:two", machine, "minecraft:dirt", 1, List.of(out, out), 0, null);
            var result = RecipeCatalogPruner.pruneMheraInjections(List.of(one, two), registry);
            assertEquals(machine.equals("centrifuge") ? List.of(one, two) : List.of(one), result);
        }
        assertEquals(Collections.nCopies(4, "test:two"), registry.rejected);
    }

    @Test
    void activeFuelIsAStableMenuSnapshotIndependentOfRegistryOrder() {
        var defaults = List.copyOf(ManaFuelRegistry.all());
        var custom =
                ManaGeneratorFuel.dual(
                        "test:custom",
                        "minecraft:water",
                        1,
                        "minecraft:lava",
                        1,
                        100000,
                        "test.key",
                        null);
        var changed =
                ManaGeneratorFuel.single(
                        "test:custom", "minecraft:lava", 5, 17, "test.updated", "test");
        for (var fuel : Arrays.asList(custom, changed, null)) {
            var update = new ManaFuelUpdate(13, fuel);
            assertEquals(update, ManaFuelUpdate.decode(update.encode()));
        }
        assertEquals(defaults, ManaFuelRegistry.all());
        assertThrows(IllegalArgumentException.class, () -> ManaFuelUpdate.decode(new byte[3]));
        assertThrows(
                IllegalArgumentException.class,
                () -> ManaFuelUpdate.decode(new byte[ManaFuelUpdate.MAX_BYTES + 1]));
    }
}
