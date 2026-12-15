package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.AveraChemicalRecipes;
import com.advera.avera.common.alchemy.BombFalloffMath;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine;
import com.advera.avera.common.alchemy.HealingSpringBombMath;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.common.alchemy.UnstableManaBurnPolicy;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BombAndUpgraderTest {

    @Test
    void chemicalReactionPoolRecipesMatchExactContract() {
        List<AveraChemicalRecipes.ChemicalRecipeSpec> neoRecipes = AveraChemicalRecipes.all(false);
        assertEquals(3, neoRecipes.size());

        AveraChemicalRecipes.ChemicalRecipeSpec unstable = neoRecipes.get(0);
        assertEquals(AveraChemicalRecipes.UNSTABLE_MANA_RECIPE_ID, unstable.id());
        assertEquals(3, unstable.fluidInputs().size());
        assertTrue(unstable.requiresFluidExpansion());
        assertEquals(160, unstable.durationTicks());
        assertEquals(64, unstable.energyPerTick());
        assertEquals(10_240, unstable.totalFe());
        assertEquals(AveraConstants.UNSTABLE_MANA_ID, unstable.fluidOutputs().get(0).fluidId());
        assertEquals(1_000, unstable.fluidOutputs().get(0).amountMb());
        assertFalse(unstable.isHeated());
        assertEquals("none", unstable.heatTier());

        AveraChemicalRecipes.ChemicalRecipeSpec springNeo = neoRecipes.get(1);
        assertEquals(AveraChemicalRecipes.HEALING_HOT_SPRING_RECIPE_ID, springNeo.id());
        assertFalse(springNeo.requiresFluidExpansion());
        assertTrue(springNeo.isHeated());
        assertEquals("low", springNeo.heatTier());
        assertEquals(160, springNeo.durationTicks());
        assertEquals(48, springNeo.energyPerTick());
        assertEquals(17_920, springNeo.totalFe());
        assertEquals("#c:dusts/sulfur", springNeo.itemInputs().get(0).prefixedId());
        assertEquals(
                AveraConstants.DIVINE_CRYSTAL_DUST_ID, springNeo.itemInputs().get(1).itemOrTagId());

        AveraChemicalRecipes.ChemicalRecipeSpec springForge =
                AveraChemicalRecipes.healingHotSpring(true);
        assertEquals("#forge:dusts/sulfur", springForge.itemInputs().get(0).prefixedId());
        assertTrue(unstable.requiredMods().isEmpty());
        assertTrue(springNeo.requiredMods().isEmpty());
    }

    @Test
    void standardPoolRefinesTaggedShardsAndDustOnlyWithAether() {
        for (boolean forge : List.of(true, false)) {
            String prefix = forge ? "forge:" : "c:";
            var recipe =
                    AveraChemicalRecipes.all(forge).stream()
                            .filter(
                                    r ->
                                            r.id().equals(
                                                            "avera:chemical_reaction/enchanted_gravitite"))
                            .findFirst()
                            .orElseThrow();
            assertEquals(List.of("aether"), recipe.requiredMods());
            assertFalse(recipe.isHeated());
            assertFalse(recipe.requiresFluidExpansion());
            assertEquals(
                    List.of(new AveraChemicalRecipes.FluidSpec("mhera:sodium_hydroxide", 1_000)),
                    recipe.fluidInputs());
            assertEquals(
                    List.of(
                            AveraChemicalRecipes.ItemSpec.tag(prefix + "shards/anti_gravity", 1),
                            AveraChemicalRecipes.ItemSpec.tag(prefix + "dusts/ambrosium", 1)),
                    recipe.itemInputs());
            assertEquals(
                    List.of(AveraChemicalRecipes.ItemSpec.item("aether:enchanted_gravitite", 2)),
                    recipe.itemOutputs());
            assertTrue(recipe.fluidOutputs().isEmpty());
            assertEquals(160, recipe.durationTicks());
            assertEquals(10_240, recipe.totalFe());
        }
    }

    @Test
    void manaBombMakerConsumes10MbAnd800FePerBombAndScalesWithOverclockers() {
        assertTrue(ManaBombMakerEngine.isAcceptedFluid(AveraConstants.UNSTABLE_MANA_ID));
        assertFalse(ManaBombMakerEngine.isAcceptedFluid(AveraConstants.INORGANIC_MANA_ID));

        ManaBombMakerEngine maker = new ManaBombMakerEngine();
        int totalFe = 0;
        ManaBombMakerEngine.TickResult last = null;
        for (int t = 0; t < 100; t++) {
            last = maker.tick(10, 16_000, 0, 0);
            totalFe += last.feConsumed();
        }
        assertTrue(last.completed());
        assertEquals(800, totalFe);
        assertEquals(10, last.unstableManaConsumedMb());
        assertEquals(1, last.bombsProduced());

        // Output full at stack 16 pauses cleanly
        ManaBombMakerEngine.TickResult full = maker.tick(100, 16_000, 16, 0);
        assertEquals(ManaBombMakerEngine.Status.OUTPUT_FULL, full.status());

        // Overclockers speed up duration and increase FE/t
        assertTrue(
                ManaBombMakerEngine.effectiveDurationTicks(3)
                        < ManaBombMakerEngine.BASE_DURATION_TICKS);
        assertTrue(
                ManaBombMakerEngine.effectiveFePerTick(3) > ManaBombMakerEngine.BASE_FE_PER_TICK);
    }

    @Test
    void bombFalloffMathAndEntityFilteringMatchSpec() {
        assertEquals(30.0, BombFalloffMath.damageAtDistance(0.0), 1e-9);
        assertEquals(18.0, BombFalloffMath.damageAtDistance(2.0), 1e-9);
        assertEquals(6.0, BombFalloffMath.damageAtDistance(4.0), 1e-9);
        assertEquals(0.0, BombFalloffMath.damageAtDistance(4.0001), 1e-9);
        assertEquals(0.0, BombFalloffMath.damageAtDistance(10.0), 1e-9);

        // Configurable center damage
        assertEquals(40.0, BombFalloffMath.damageAtDistance(0.0, 40.0, 4.0), 1e-9);
        assertEquals(8.0, BombFalloffMath.damageAtDistance(4.0, 40.0, 4.0), 1e-9);

        // Pets and armor stands exempt; thrower is NOT exempt
        assertFalse(BombFalloffMath.shouldDamageEntity(true, false));
        assertFalse(BombFalloffMath.shouldDamageEntity(false, true));
        assertTrue(BombFalloffMath.shouldDamageEntity(false, false));
    }

    @Test
    void enchantmentUpgraderForbidsQuenchAndSingleLevelAndAppliesExponentialOvercapCurve() {
        // Always forbids arcane_strike and decay
        EnchantmentUpgraderEngine.UpgradeQuote arcane =
                EnchantmentUpgraderEngine.quote(AveraConstants.ARCANE_STRIKE_ID, 1, 3, Set.of());
        assertFalse(arcane.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_FORBIDDEN, arcane.denyReason());

        EnchantmentUpgraderEngine.UpgradeQuote decay =
                EnchantmentUpgraderEngine.quote(AveraConstants.DECAY_ID, 1, 3, Set.of());
        assertFalse(decay.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_FORBIDDEN, decay.denyReason());

        // Forbids single-level enchantments (vanillaMaxLevel <= 1)
        EnchantmentUpgraderEngine.UpgradeQuote mending =
                EnchantmentUpgraderEngine.quote("minecraft:mending", 1, 1, Set.of());
        assertFalse(mending.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_SINGLE_LEVEL, mending.denyReason());

        // In-cap upgrade (Sharpness IV -> V, k = 0): 500 mB, 4 lapis, 512 FE/t * 250t = 128,000 FE
        EnchantmentUpgraderEngine.UpgradeQuote k0 =
                EnchantmentUpgraderEngine.quote("minecraft:sharpness", 4, 5, Set.of());
        assertTrue(k0.allowed());
        assertEquals(5, k0.targetLevel());
        assertEquals(500, k0.unstableManaMb());
        assertEquals(4, k0.lapisDust());
        assertEquals(512, k0.energyPerTick());
        assertEquals(250, k0.durationTicks());
        assertEquals(128_000, k0.totalFe());

        // Overcap +1 (Sharpness V -> VI, k = 1): 1000 mB, 4 lapis, 1,024 FE/t * 250t = 256,000 FE
        EnchantmentUpgraderEngine.UpgradeQuote k1 =
                EnchantmentUpgraderEngine.quote("minecraft:sharpness", 5, 5, Set.of());
        assertTrue(k1.allowed());
        assertEquals(6, k1.targetLevel());
        assertEquals(1_000, k1.unstableManaMb());
        assertEquals(4, k1.lapisDust());
        assertEquals(1_024, k1.energyPerTick());
        assertEquals(250, k1.durationTicks());
        assertEquals(256_000, k1.totalFe());

        // Overcap +2 (Sharpness VI -> VII, k = 2): 2000 mB, 8 lapis, 1,024 FE/t * 500t = 512,000 FE
        EnchantmentUpgraderEngine.UpgradeQuote k2 =
                EnchantmentUpgraderEngine.quote("minecraft:sharpness", 6, 5, Set.of());
        assertTrue(k2.allowed());
        assertEquals(7, k2.targetLevel());
        assertEquals(2_000, k2.unstableManaMb());
        assertEquals(8, k2.lapisDust());
        assertEquals(500, k2.durationTicks());
        assertEquals(512_000, k2.totalFe());

        // Overcap +3 (Sharpness VII -> VIII, k = 3): 4000 mB, 16 lapis, 1,024 FE/t * 1000t =
        // 1,024,000
        // FE
        EnchantmentUpgraderEngine.UpgradeQuote k3 =
                EnchantmentUpgraderEngine.quote("minecraft:sharpness", 7, 5, Set.of());
        assertTrue(k3.allowed());
        assertEquals(8, k3.targetLevel());
        assertEquals(4_000, k3.unstableManaMb());
        assertEquals(16, k3.lapisDust());
        assertEquals(1_000, k3.durationTicks());
        assertEquals(1_024_000, k3.totalFe());

        // Beyond soft cap (VIII -> IX denied when maxOvercap=3)
        EnchantmentUpgraderEngine.UpgradeQuote atCap =
                EnchantmentUpgraderEngine.quote("minecraft:sharpness", 8, 5, Set.of());
        assertFalse(atCap.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_AT_CAP, atCap.denyReason());

        // Global hard cap enforced (vanillaMax=9 + overcap=3 = 12 -> clamped to globalHardCap=10)
        assertEquals(10, EnchantmentUpgraderEngine.effectiveMaxLevel(9, 3, 10));
        EnchantmentUpgraderEngine.UpgradeQuote hardCapBlocked =
                EnchantmentUpgraderEngine.quote("mod:custom_enchant", 10, 9, Set.of(), 3, 10);
        assertFalse(hardCapBlocked.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_AT_CAP, hardCapBlocked.denyReason());

        // Full tick execution of k1 upgrade
        EnchantmentUpgraderEngine upgrader = new EnchantmentUpgraderEngine();
        EnchantmentUpgraderEngine.TickResult last = null;
        int totalFe = 0;
        for (int t = 0; t < k1.durationTicks(); t++) {
            last = upgrader.tick(k1, 1_000, 4, 500_000);
            totalFe += last.feConsumed();
        }
        assertTrue(last.completed());
        assertEquals(6, last.newLevel());
        assertEquals(256_000, totalFe);
        assertEquals(1_000, last.unstableManaConsumedMb());
        assertEquals(4, last.lapisDustConsumed());
    }

    @Test
    void healingSpringBombRecipeAndNonHostileFilteringMatchSpec() {
        BombMakerRecipeRegistry.resetToDefaults();
        assertTrue(ManaBombMakerEngine.isAcceptedFluid(AveraConstants.HEALING_HOT_SPRING_ID));
        BombMakerRecipe recipe =
                BombMakerRecipeRegistry.findById(
                                BombMakerRecipeRegistry.HEALING_SPRING_BOMB_RECIPE_ID)
                        .orElseThrow();
        assertEquals(AveraConstants.HEALING_HOT_SPRING_ID, recipe.fluidId());
        assertEquals(100, recipe.fluidMb());
        assertEquals(16, recipe.fePerTick());
        assertEquals(100, recipe.durationTicks());
        assertEquals(1_600, recipe.totalFe());
        assertEquals(AveraConstants.HEALING_SPRING_BOMB_ID, recipe.outputItemId());
        assertEquals(1, recipe.outputCount());

        ManaBombMakerEngine maker = new ManaBombMakerEngine();
        int totalFe = 0;
        ManaBombMakerEngine.RecipeTickResult last = null;
        for (int t = 0; t < 100; t++) {
            last = maker.tickRecipe(recipe, 100, 16_000, true, 0);
            totalFe += last.feConsumed();
        }
        assertTrue(last.completed());
        assertEquals(1_600, totalFe);
        assertEquals(100, last.consumedFluidMb());
        assertEquals(AveraConstants.HEALING_SPRING_BOMB_ID, last.outputItemId());

        // Strictly excludes Enemy, #avera:healing_spring_blacklist, ArmorStand, and > 4.0 blocks
        assertTrue(HealingSpringBombMath.shouldHealEntity(false, false, false, 0.0));
        assertTrue(HealingSpringBombMath.shouldHealEntity(false, false, false, 4.0));
        assertFalse(HealingSpringBombMath.shouldHealEntity(false, false, false, 4.0001));
        assertFalse(HealingSpringBombMath.shouldHealEntity(true, false, false, 1.0));
        assertFalse(HealingSpringBombMath.shouldHealEntity(false, true, false, 1.0));
        assertFalse(HealingSpringBombMath.shouldHealEntity(false, false, true, 1.0));
    }

    @Test
    void unstableManaBurnPolicyRespectsSuitTierAnd20TickThrottle() {
        var none =
                UnstableManaBurnPolicy.evaluateBurn(UnstableManaBurnPolicy.SuitProtection.NONE, 20);
        assertFalse(none.cancelDefault());
        assertEquals(0.0f, none.damageAmount(), 1e-6f);

        var immune =
                UnstableManaBurnPolicy.evaluateBurn(
                        UnstableManaBurnPolicy.SuitProtection.IMMUNE, 20);
        assertTrue(immune.cancelDefault());
        assertEquals(0.0f, immune.damageAmount(), 1e-6f);

        var halfOffTick =
                UnstableManaBurnPolicy.evaluateBurn(
                        UnstableManaBurnPolicy.SuitProtection.HALF_DAMAGE, 19);
        assertTrue(halfOffTick.cancelDefault());
        assertEquals(0.0f, halfOffTick.damageAmount(), 1e-6f);

        var halfOnTick =
                UnstableManaBurnPolicy.evaluateBurn(
                        UnstableManaBurnPolicy.SuitProtection.HALF_DAMAGE, 20);
        assertTrue(halfOnTick.cancelDefault());
        assertEquals(1.0f, halfOnTick.damageAmount(), 1e-6f);
        assertEquals(AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_ID, halfOnTick.damageTypeId());
    }

    @Test
    void naturalGasHybridFuelsRespectPriorityAndIdleWithoutMana() {
        ManaFuelRegistry.resetToDefaults();
        try {
            ManaFuelRegistry.registerProgrammatic(
                    ManaGeneratorFuel.dual(
                            "avera:organic_natural_gas_resonance",
                            AveraConstants.ORGANIC_MANA_ID,
                            1,
                            "ecera:natural_gas",
                            4,
                            800,
                            "gui.avera.generator.mode.organic_natural_gas_resonance",
                            "ecera"));
            ManaFuelRegistry.registerProgrammatic(
                    ManaGeneratorFuel.dual(
                            "avera:inorganic_natural_gas_resonance",
                            AveraConstants.INORGANIC_MANA_ID,
                            2,
                            "ecera:natural_gas",
                            4,
                            1120,
                            "gui.avera.generator.mode.inorganic_natural_gas_resonance",
                            "ecera"));

            ManaGeneratorEngine engine = new ManaGeneratorEngine();
            // Natural gas alone never burns in Mana Fluid Generator
            var gasOnly = engine.tickFluids("ecera:natural_gas", 1_000, "", 0, 10_000);
            assertEquals(0, gasOnly.feGenerated());

            // Organic + Natural Gas = 800 FE/t
            var orgGas =
                    engine.tickFluids(
                            AveraConstants.ORGANIC_MANA_ID, 100, "ecera:natural_gas", 100, 10_000);
            assertEquals(800, orgGas.feGenerated());
            assertEquals(1, orgGas.consumedAmountOf(AveraConstants.ORGANIC_MANA_ID));
            assertEquals(4, orgGas.consumedAmountOf("ecera:natural_gas"));

            // Inorganic + Natural Gas = 1,120 FE/t
            var inorgGas =
                    engine.tickFluids(
                            AveraConstants.INORGANIC_MANA_ID,
                            100,
                            "ecera:natural_gas",
                            100,
                            10_000);
            assertEquals(1_120, inorgGas.feGenerated());
            assertEquals(2, inorgGas.consumedAmountOf(AveraConstants.INORGANIC_MANA_ID));
            assertEquals(4, inorgGas.consumedAmountOf("ecera:natural_gas"));

            // Pure dual-mana resonance still beats both hybrid fuels at 1,440 FE/t
            var pureDual =
                    engine.tickFluids(
                            AveraConstants.INORGANIC_MANA_ID,
                            100,
                            AveraConstants.ORGANIC_MANA_ID,
                            100,
                            10_000);
            assertEquals(1_440, pureDual.feGenerated());
        } finally {
            ManaFuelRegistry.resetToDefaults();
        }
    }
}
