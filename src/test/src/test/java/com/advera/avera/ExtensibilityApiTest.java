package com.advera.avera;

import static org.junit.jupiter.api.Assertions.*;

import com.advera.avera.api.AveraApi;
import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.api.BossSealDefinition;
import com.advera.avera.api.BossSealRegistry;
import com.advera.avera.api.BossSpawnHook;
import com.advera.avera.api.ExecutionerHook;
import com.advera.avera.api.FluidContactEffect;
import com.advera.avera.api.FluidContactEffectRegistry;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombFalloffMath;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.BombMakerRecipeRegistry;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine;
import com.advera.avera.common.alchemy.ManaBombMakerEngine;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.alchemy.UpgraderOverrideRegistry;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.RecipeCatalogPruner;
import com.advera.avera.common.catalog.WipBlacklist;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionTarget;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.ManaAmount;
import com.advera.avera.common.mana.ManaFuelRegistry;
import com.advera.avera.common.mana.ManaGeneratorEngine;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.common.mana.SolarConverterEngine;
import com.advera.avera.common.mana.ThermalConverterEngine;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.ManaFabricatorEngine;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.mold.MoldPressEngine;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.mold.MoldTypeRegistry;
import com.advera.avera.common.quench.QuenchRecipe;
import com.advera.avera.common.quench.QuenchRecipeRegistry;
import com.advera.avera.common.quench.QuencherEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Comprehensive unit test suite verifying Advera Phase 2B extensibility across ServiceLoader SPI,
 * programmatic API persistence across datapack reloads, custom generator fuels, custom quench
 * recipes, custom bomb recipes, custom mold types/rules/fabricator fluids, executioner hooks and
 * custom fluids, converter custom fluids/heat, upgrader overrides, fluid contact effects, boss
 * seals, WIP blacklist policies, and polymorphic telemetry.
 */
class ExtensibilityApiTest {

    @BeforeEach
    void setUp() {
        AveraApi.resetForTesting();
    }

    @AfterEach
    void tearDown() {
        AveraApi.resetForTesting();
    }

    @Test
    void serviceLoaderSpiDiscoversProviderAndSurvivesDatapackReloads() {
        int discovered = AveraApi.discoverProviders();
        assertEquals(1, discovered);
        // Re-running discovery must be idempotent
        assertEquals(0, AveraApi.discoverProviders());
        assertEquals(1, AveraApi.providers().size());

        assertTrue(ManaFuelRegistry.findById(TestSpiExtensionProvider.FUEL_ID).isPresent());
        assertTrue(
                QuenchRecipeRegistry.findByEnchantmentId(TestSpiExtensionProvider.QUENCH_ENCHANT_ID)
                        .isPresent());
        assertTrue(
                BombMakerRecipeRegistry.findById(TestSpiExtensionProvider.BOMB_RECIPE_ID)
                        .isPresent());
        assertTrue(MoldTypeRegistry.findById(TestSpiExtensionProvider.MOLD_TYPE_ID).isPresent());
        assertTrue(
                UpgraderOverrideRegistry.find(TestSpiExtensionProvider.OVERRIDE_ENCHANT_ID)
                        .isPresent());
        assertTrue(
                BossSealRegistry.findBySealItemId(TestSpiExtensionProvider.BOSS_SEAL_ITEM_ID)
                        .isPresent());

        // Simulate datapack reload overriding a fuel while retaining SPI programmatic entries
        ManaGeneratorFuel datapackOverride =
                ManaGeneratorFuel.dual(
                        TestSpiExtensionProvider.FUEL_ID,
                        "testaddon:plasma_mana",
                        2,
                        AveraConstants.ORGANIC_MANA_ID,
                        1,
                        750,
                        "gui.testaddon.generator.plasma",
                        null);
        ManaFuelRegistry.replaceDatapack(List.of(datapackOverride));
        assertEquals(
                750,
                ManaFuelRegistry.findById(TestSpiExtensionProvider.FUEL_ID)
                        .orElseThrow()
                        .fePerTick());

        // Clearing datapack layer restores SPI programmatic registration
        ManaFuelRegistry.replaceDatapack(List.of());
        assertEquals(
                600,
                ManaFuelRegistry.findById(TestSpiExtensionProvider.FUEL_ID)
                        .orElseThrow()
                        .fePerTick());

        // Built-in defaults always remain present
        assertTrue(ManaFuelRegistry.findById(ManaFuelRegistry.DUAL_RESONANCE_ID).isPresent());
        assertTrue(
                QuenchRecipeRegistry.findByEnchantmentId(AveraConstants.ARCANE_STRIKE_ID)
                        .isPresent());
        assertTrue(
                BombMakerRecipeRegistry.findById(
                                BombMakerRecipeRegistry.UNSTABLE_MANA_BOMB_RECIPE_ID)
                        .isPresent());
    }

    @Test
    void customGeneratorFuelsSupportSingleDualOrderIndependenceAndLosslessBackpressure() {
        AveraApi.registerGeneratorFuel(
                ManaGeneratorFuel.single(
                        "addon:void_single", "addon:void_mana", 1, 220, "gui.addon.void", null));
        AveraApi.registerGeneratorFuel(
                ManaGeneratorFuel.dual(
                        "addon:void_resonance",
                        "addon:void_mana",
                        2,
                        AveraConstants.INORGANIC_MANA_ID,
                        1,
                        500,
                        "gui.addon.void_res",
                        null));

        assertTrue(ManaGeneratorEngine.isFuelFluid("addon:void_mana"));
        assertFalse(ManaGeneratorEngine.isFuelFluid(AveraConstants.UNSTABLE_MANA_ID));
        assertFalse(ManaGeneratorEngine.isFuelFluid(AveraConstants.HEALING_HOT_SPRING_ID));

        // Dual resonance beats single-fluid fuel regardless of tank ordering
        ManaGeneratorEngine engine = new ManaGeneratorEngine();
        var tick1 =
                engine.tickFluids(
                        AveraConstants.INORGANIC_MANA_ID, 100, "addon:void_mana", 100, 10_000);
        assertEquals("addon:void_resonance", tick1.activeFuel().id());
        assertEquals(500, tick1.feGenerated());
        assertEquals(2, tick1.consumedAmountOf("addon:void_mana"));
        assertEquals(1, tick1.consumedAmountOf(AveraConstants.INORGANIC_MANA_ID));

        // Backpressure stores pendingFe without losing energy across ticks
        var tick2 = engine.tickFluids("addon:void_mana", 100, "", 0, 100);
        assertEquals(100, tick2.feGenerated());
        assertEquals(120, engine.getPendingFe());
        assertEquals(1, tick2.consumedAmountOf("addon:void_mana"));

        // Drain remainder from pendingFe with zero additional fluid consumed
        var tick3 = engine.tickFluids("", 0, "", 0, 500);
        assertEquals(120, tick3.feGenerated());
        assertEquals(0, engine.getPendingFe());
        assertTrue(tick3.consumedFluids().isEmpty());

        // Built-in standard mana fuel path retains exact 1,440 FE/t dual resonance
        ManaGeneratorEngine standard = new ManaGeneratorEngine();
        var stdTick =
                standard.tickFluids(
                        AveraConstants.ORGANIC_MANA_ID,
                        10,
                        AveraConstants.INORGANIC_MANA_ID,
                        10,
                        10_000);
        assertEquals(ManaGeneratorMode.DUAL_RESONANCE, stdTick.mode());
        assertEquals(1440, stdTick.feGenerated());
        assertEquals(2, stdTick.consumedAmountOf(AveraConstants.INORGANIC_MANA_ID));
        assertEquals(1, stdTick.consumedAmountOf(AveraConstants.ORGANIC_MANA_ID));
    }

    @Test
    void customQuenchRecipeSupportsFourLevelsConflictsAndCycling() {
        QuenchRecipe custom =
                new QuenchRecipe(
                        "addon:astral_edge",
                        4,
                        List.of(
                                new ManaAmount(1000, 500),
                                new ManaAmount(2000, 1000),
                                new ManaAmount(3000, 1500),
                                new ManaAmount(5000, 2500)),
                        List.of(50_000, 100_000, 200_000, 400_000),
                        List.of(10, 10, 10, 10),
                        Set.of("minecraft:smite"),
                        "enchantment.addon.astral_edge",
                        null);
        AveraApi.registerQuenchRecipe(custom);

        // Cycling covers built-in Arcane Strike -> Decay -> custom -> Arcane Strike
        assertEquals(
                AveraConstants.DECAY_ID,
                QuenchRecipeRegistry.nextAfter(AveraConstants.ARCANE_STRIKE_ID)
                        .orElseThrow()
                        .enchantmentId());
        assertEquals(
                "addon:astral_edge",
                QuenchRecipeRegistry.nextAfter(AveraConstants.DECAY_ID)
                        .orElseThrow()
                        .enchantmentId());
        assertEquals(
                AveraConstants.ARCANE_STRIKE_ID,
                QuenchRecipeRegistry.nextAfter("addon:astral_edge").orElseThrow().enchantmentId());

        // Incompatible enchantment blocks quenching
        QuencherEngine engine = new QuencherEngine();
        var blocked =
                engine.tickRecipe(
                        true, custom, 0, List.of("minecraft:smite"), 10_000, 10_000, 1_000_000);
        assertEquals(QuencherEngine.Status.IDLE, blocked.status());

        // Advance from level 3 -> level 4 (beyond built-in 3-level cap!)
        QuencherEngine.RecipeTickResult last = null;
        for (int t = 0; t < 10; t++) {
            last =
                    engine.tickRecipe(
                            true,
                            custom,
                            3,
                            List.of(AveraConstants.ARCANE_STRIKE_ID),
                            10_000,
                            10_000,
                            1_000_000);
        }
        assertNotNull(last);
        assertTrue(last.completed());
        assertEquals("addon:astral_edge", last.enchantmentId());
        assertEquals(4, last.newLevel());
        assertEquals(5000, last.inorganicConsumedMb());
        assertEquals(2500, last.organicConsumedMb());
    }

    @Test
    void customBombRecipeAndBombImmuneTag() {
        BombMakerRecipe custom =
                new BombMakerRecipe(
                        "addon:void_bomb",
                        "addon:void_fluid",
                        25,
                        10,
                        5,
                        "addon:void_bomb_item",
                        3,
                        null);
        AveraApi.registerBombMakerRecipe(custom);

        assertTrue(ManaBombMakerEngine.isAcceptedFluid("addon:void_fluid"));
        assertTrue(ManaBombMakerEngine.isAcceptedFluid(AveraConstants.UNSTABLE_MANA_ID));

        ManaBombMakerEngine engine = new ManaBombMakerEngine();
        ManaBombMakerEngine.RecipeTickResult last = null;
        for (int t = 0; t < 5; t++) {
            last = engine.tickRecipe(custom, 100, 1000, true, 0);
        }
        assertNotNull(last);
        assertTrue(last.completed());
        assertEquals("addon:void_bomb_item", last.outputItemId());
        assertEquals(3, last.outputCount());
        assertEquals(25, last.consumedFluidMb());

        // #avera:bomb_immune suppresses bomb damage alongside pets & armor stands
        assertTrue(BombFalloffMath.shouldDamageEntity(false, false, false));
        assertFalse(BombFalloffMath.shouldDamageEntity(false, false, true));
        assertFalse(BombFalloffMath.shouldDamageEntity(true, false, false));
        assertFalse(BombFalloffMath.shouldDamageEntity(false, true, false));
    }

    @Test
    void customMoldTypeRuleOverridesAndGenericFabricatorFluids() {
        MoldType forgeType =
                new MoldType(
                        "addon:forging",
                        "addon:mana_forge",
                        "addon:forge_mold",
                        "addon:fragile_forge_mold",
                        "minecraft:gold_ingot",
                        3,
                        6);
        AveraApi.registerMoldType(forgeType);

        MoldRule rule =
                new MoldRule(
                        "addon:mythril_blade",
                        MoldCategory.CASTING,
                        MoldDurabilityKind.FRAGILE_ARTIFACT,
                        8,
                        0,
                        null,
                        "addon:forging",
                        "minecraft:diamond",
                        20,
                        5);
        assertEquals("minecraft:diamond", rule.effectiveConsumableItemId());
        assertEquals(6, MoldPressEngine.requiredClayFor(rule));
        assertEquals("addon:fragile_forge_mold", rule.toBlueprint().moldItemId());

        // Rejects clay when custom consumable is diamond
        var denied =
                MoldPressEngine.validate(
                        "addon:mythril_blade",
                        "minecraft:clay_ball",
                        64,
                        Map.of(rule.targetItemId(), rule),
                        Set.of(),
                        false);
        assertFalse(denied.allowed());

        // Accepts diamond and produces custom moldTypeId blueprint without consuming template
        var allowed =
                MoldPressEngine.validate(
                        "addon:mythril_blade",
                        "minecraft:diamond",
                        6,
                        Map.of(rule.targetItemId(), rule),
                        Set.of(),
                        false);
        assertTrue(allowed.allowed());
        MoldPressEngine press = new MoldPressEngine();
        MoldPressEngine.TickResult pressRes = null;
        for (int t = 0; t < 5; t++) {
            pressRes = press.tick(allowed, true, 1000, rule.fePerTick(), rule.durationTicks());
        }
        assertNotNull(pressRes);
        assertTrue(pressRes.completed());
        assertFalse(pressRes.originalItemConsumed());
        assertEquals("addon:forging", pressRes.producedBlueprint().moldTypeId());
        assertEquals("addon:fragile_forge_mold", pressRes.producedBlueprint().moldItemId());

        // Generic fabricator recipe using custom machine and custom fluidInputs
        FabricatorRecipe fabRecipe =
                new FabricatorRecipe(
                        "addon:forge_blade",
                        "addon:mana_forge",
                        true,
                        "addon:mythril_blade",
                        List.of(new FabricatorIngredient("minecraft:netherite_ingot", 1)),
                        0,
                        0,
                        100,
                        4,
                        "addon:mythril_blade",
                        1,
                        null,
                        List.of(
                                new FluidAmount("addon:molten_mythril", 500),
                                new FluidAmount(AveraConstants.INORGANIC_MANA_ID, 250)));

        ManaFabricatorEngine fabEngine = new ManaFabricatorEngine("addon:mana_forge");
        ManaFabricatorEngine.FluidInventory fluids =
                ManaFabricatorEngine.FluidInventory.fromMap(
                        Map.of(
                                "addon:molten_mythril",
                                1000,
                                AveraConstants.INORGANIC_MANA_ID,
                                1000));
        var matched =
                fabEngine.findMatchingRecipe(
                        List.of(fabRecipe),
                        pressRes.producedBlueprint(),
                        (id, count) -> "minecraft:netherite_ingot".equals(id) && count <= 1,
                        fluids);
        assertTrue(matched.isPresent());

        ManaFabricatorEngine.TickResult fabRes = null;
        for (int t = 0; t < 4; t++) {
            fabRes =
                    fabEngine.tick(
                            matched.get(), pressRes.producedBlueprint(), true, 10_000, 100, 4);
        }
        assertNotNull(fabRes);
        assertTrue(fabRes.completed());
        assertEquals(2, fabRes.consumedFluids().size());
        assertEquals(7, fabRes.updatedMold().orElseThrow().remainingUses());
    }

    @Test
    void executionerCustomFluidYieldsAndHooksAndConverterCustomFluids() {
        // Creature rule with custom fluid outputs + yield multiplier
        CreatureCategoryRule rule =
                new CreatureCategoryRule(
                        "addon:star_drake",
                        CreatureCategory.HYBRID,
                        0.5,
                        0.5,
                        null,
                        List.of(new FluidAmount("addon:astral_ichor", 100)),
                        1.5);
        ExecutionTarget target = ExecutionTarget.fromRule("addon:star_drake", 200.0, rule);
        List<FluidAmount> baseFluids = ExecutionerEngine.computeKillFluids(target, Set.of(), 0.5);
        assertEquals(1, baseFluids.size());
        assertEquals("addon:astral_ichor", baseFluids.get(0).fluidId());
        assertEquals(150, baseFluids.get(0).amountMb());

        // Register ExecutionerHook: veto a protected mob, double yield for star_drake, track
        // postKill
        AtomicBoolean postKillFired = new AtomicBoolean(false);
        AveraApi.registerExecutionerHook(
                new ExecutionerHook() {
                    @Override
                    public boolean canExecute(ExecutionerContext ctx) {
                        return !"addon:protected_npc".equals(ctx.entityId());
                    }

                    @Override
                    public List<FluidAmount> modifyFluidYield(
                            ExecutionerContext ctx, List<FluidAmount> currentYields) {
                        List<FluidAmount> out = new ArrayList<>();
                        for (FluidAmount fa : currentYields) {
                            out.add(fa.scale(2.0));
                        }
                        return out;
                    }

                    @Override
                    public void onPostKill(
                            ExecutionerContext ctx, List<FluidAmount> producedFluids) {
                        postKillFired.set(!producedFluids.isEmpty());
                    }
                });

        var vetoCtx =
                new ExecutionerHook.ExecutionerContext(
                        "addon:protected_npc",
                        20.0,
                        CreatureCategory.ORGANIC,
                        ExecutionMode.LOOT_DROP,
                        0);
        assertFalse(AveraApi.allowExecution(vetoCtx));

        var drakeCtx =
                new ExecutionerHook.ExecutionerContext(
                        "addon:star_drake",
                        200.0,
                        CreatureCategory.HYBRID,
                        ExecutionMode.FLUID_HARVEST,
                        0);
        assertTrue(AveraApi.allowExecution(drakeCtx));
        List<FluidAmount> hooked = AveraApi.applyExecutionerFluidHooks(drakeCtx, baseFluids);
        assertEquals(300, hooked.get(0).amountMb());
        AveraApi.fireExecutionerPostKill(drakeCtx, hooked);
        assertTrue(postKillFired.get());

        // ConversionInput custom fluidOutputs + custom heatCost in Solar & Thermal converters
        ConversionInput customConv =
                new ConversionInput(
                        "addon:astral_shard",
                        1,
                        ManaAmount.ZERO,
                        3,
                        3,
                        1.5,
                        null,
                        null,
                        List.of(new FluidAmount("addon:astral_ichor", 100)),
                        200);
        SolarConverterEngine solar = new SolarConverterEngine();
        for (int t = 0; t < 2; t++) {
            assertEquals(
                    ConverterStatus.RUNNING,
                    solar.tick(customConv, 1, true, outs -> true).status());
        }
        var solarDone = solar.tick(customConv, 1, true, outs -> true);
        assertTrue(solarDone.completed());
        assertEquals(1, solarDone.producedFluids().size());
        assertEquals("addon:astral_ichor", solarDone.producedFluids().get(0).fluidId());
        assertEquals(100, solarDone.producedFluids().get(0).amountMb());

        ThermalConverterEngine thermal = new ThermalConverterEngine();
        thermal.receiveHeat(200);
        // ThermalConverterEngine draws up to 100 HU/tick, so 200 HU completes on tick 2
        assertEquals(ConverterStatus.RUNNING, thermal.tick(customConv, 1, outs -> true).status());
        var thermDone = thermal.tick(customConv, 1, outs -> true);
        assertTrue(thermDone.completed());
        assertEquals(150, thermDone.producedFluids().get(0).amountMb());
    }

    @Test
    void upgraderOverridesRespectHardInvariantsAndCustomizeCosts() {
        // Attempting to un-forbid arcane_strike or decay must NEVER succeed
        AveraApi.registerUpgraderOverride(
                new UpgraderOverride(AveraConstants.ARCANE_STRIKE_ID, false, 5, 0.5, null, null));
        AveraApi.registerUpgraderOverride(
                new UpgraderOverride("minecraft:mending", false, 5, 0.5, null, null));

        var arcaneQuote =
                EnchantmentUpgraderEngine.quote(AveraConstants.ARCANE_STRIKE_ID, 1, 3, Set.of());
        assertFalse(arcaneQuote.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_FORBIDDEN, arcaneQuote.denyReason());

        var mendingQuote = EnchantmentUpgraderEngine.quote("minecraft:mending", 1, 1, Set.of());
        assertFalse(mendingQuote.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_SINGLE_LEVEL, mendingQuote.denyReason());

        // Custom override: forbid sharpness, raise protection overcap + custom cost & catalyst
        AveraApi.registerUpgraderOverride(UpgraderOverride.forbid("minecraft:sharpness", null));
        AveraApi.registerUpgraderOverride(
                new UpgraderOverride(
                        "minecraft:protection", false, 4, 2.0, "#addon:star_dust", null));

        var sharpQuote = EnchantmentUpgraderEngine.quote("minecraft:sharpness", 1, 5, Set.of());
        assertFalse(sharpQuote.allowed());
        assertEquals(EnchantmentUpgraderEngine.DENY_FORBIDDEN, sharpQuote.denyReason());

        // Protection 7 -> 8 allowed because override raised maxOvercap to 4 (vanillaMax 4 + 4 = 8)
        var protQuote = EnchantmentUpgraderEngine.quote("minecraft:protection", 7, 4, Set.of());
        assertTrue(protQuote.allowed());
        assertEquals(8, protQuote.targetLevel());
        assertEquals("#addon:star_dust", protQuote.catalystTag());
        assertTrue(protQuote.hasCustomCatalyst());
        // Cost multiplier 2.0x applied to overcap step 4 (1000 * 2^3 = 8000 mB * 2 = 16000 mB)
        assertEquals(16_000, protQuote.unstableManaMb());
    }

    @Test
    void wipPolicyFluidContactBossSealsPrunerAndPolymorphicTelemetry() {
        // WipBlacklist.Policy: ALLOW overrides default block; BLOCK forbids a vanilla item
        assertTrue(WipBlacklist.isBlockedTarget("twilightforest:cube_of_annihilation", false));
        AveraApi.registerWipBlacklistPolicy(
                (id, dragonEgg) ->
                        "twilightforest:cube_of_annihilation".equals(id)
                                ? WipBlacklist.Decision.ALLOW
                                : ("minecraft:bedrock".equals(id)
                                        ? WipBlacklist.Decision.BLOCK
                                        : WipBlacklist.Decision.DEFAULT));
        assertFalse(WipBlacklist.isBlockedTarget("twilightforest:cube_of_annihilation", false));
        assertTrue(WipBlacklist.isBlockedTarget("minecraft:bedrock", false));

        // FluidContactEffectRegistry: specific + wildcard "*"
        AveraApi.registerFluidContactEffect(
                AveraConstants.HEALING_HOT_SPRING_ID,
                ctx ->
                        new FluidContactEffect.FluidContactOutcome(
                                false,
                                0.0f,
                                null,
                                2.0f,
                                List.of(
                                        new FluidContactEffect.StatusEffectSpec(
                                                "minecraft:speed", 40, 0, true, false))));
        AveraApi.registerFluidContactEffect(
                "*", ctx -> FluidContactEffect.FluidContactOutcome.PASS);
        var effects = FluidContactEffectRegistry.effectsFor(AveraConstants.HEALING_HOT_SPRING_ID);
        assertEquals(2, effects.size());

        // BossSealRegistry & BossSpawnHook
        assertTrue(BossSealRegistry.findBySealItemId("avera:tf_naga_seal").isPresent());
        AtomicReference<String> spawnedRef = new AtomicReference<>();
        AveraApi.registerBossSeal(new BossSealDefinition("addon:custom_seal", null, "addon:boss"));
        AveraApi.registerBossSpawnHook(
                new BossSpawnHook() {
                    @Override
                    public boolean canSpawn(BossSpawnContext ctx) {
                        return !"minecraft:the_end".equals(ctx.dimensionId());
                    }

                    @Override
                    public void onPostSpawn(BossSpawnContext ctx, Object spawnedEntity) {
                        spawnedRef.set(ctx.entityId());
                    }
                });
        var blockedBossCtx =
                new BossSpawnHook.BossSpawnContext(
                        "addon:custom_seal",
                        "addon:boss",
                        null,
                        "minecraft:the_end",
                        0,
                        64,
                        0,
                        null,
                        null);
        assertFalse(BossSealRegistry.allowSpawn(blockedBossCtx));
        var okBossCtx =
                new BossSpawnHook.BossSpawnContext(
                        "addon:custom_seal",
                        "addon:boss",
                        null,
                        "minecraft:overworld",
                        0,
                        64,
                        0,
                        null,
                        null);
        assertTrue(BossSealRegistry.allowSpawn(okBossCtx));
        BossSealRegistry.firePostSpawn(okBossCtx, "entityStub");
        assertEquals("addon:boss", spawnedRef.get());

        // RecipeCatalogPruner prunes new registries against PresenceFilter
        PresenceFilter filter =
                new PresenceFilter() {
                    @Override
                    public boolean isModLoaded(String modId) {
                        return "addon".equals(modId);
                    }

                    @Override
                    public boolean itemExists(String itemId) {
                        return "addon:bomb".equals(itemId);
                    }

                    @Override
                    public boolean entityExists(String entityId) {
                        return true;
                    }

                    @Override
                    public boolean fluidExists(String fluidId) {
                        return "addon:good_fluid".equals(fluidId);
                    }

                    @Override
                    public boolean enchantmentExists(String enchantmentId) {
                        return "addon:good_ench".equals(enchantmentId);
                    }
                };
        assertEquals(
                1,
                RecipeCatalogPruner.pruneGeneratorFuels(
                                List.of(
                                        ManaGeneratorFuel.single(
                                                "addon:ok",
                                                "addon:good_fluid",
                                                1,
                                                100,
                                                null,
                                                "addon"),
                                        ManaGeneratorFuel.single(
                                                "addon:bad",
                                                "addon:missing_fluid",
                                                1,
                                                100,
                                                null,
                                                null)),
                                filter)
                        .size());
        assertEquals(
                1,
                RecipeCatalogPruner.pruneQuenchRecipes(
                                List.of(
                                        QuenchRecipe.symmetric(
                                                "addon:good_ench",
                                                1,
                                                List.of(1000),
                                                List.of(1000),
                                                List.of(10),
                                                List.of(),
                                                null,
                                                "addon"),
                                        QuenchRecipe.symmetric(
                                                "addon:missing_ench",
                                                1,
                                                List.of(1000),
                                                List.of(1000),
                                                List.of(10),
                                                List.of(),
                                                null,
                                                null)),
                                filter)
                        .size());
        assertEquals(
                1,
                RecipeCatalogPruner.pruneBombMakerRecipes(
                                List.of(
                                        new BombMakerRecipe(
                                                "addon:ok",
                                                "addon:good_fluid",
                                                10,
                                                2,
                                                20,
                                                "addon:bomb",
                                                1,
                                                "addon"),
                                        new BombMakerRecipe(
                                                "addon:bad",
                                                "addon:good_fluid",
                                                10,
                                                2,
                                                20,
                                                "addon:missing_item",
                                                1,
                                                null)),
                                filter)
                        .size());

        // Polymorphic AveraTelemetryProvider snapshot
        AveraTelemetryProvider provider =
                collector ->
                        collector
                                .energy(12_500, 50_000)
                                .heat(300, 1_000)
                                .tank("addon:plasma", "Plasma", 4_000, 16_000)
                                .statusLine("gui.addon.status", "42");
        AveraTelemetryProvider.TelemetryData data = provider.snapshotAveraTelemetry();
        assertTrue(data.hasEnergy());
        assertEquals(12_500L, data.storedFe());
        assertTrue(data.hasHeat());
        assertEquals(300, data.heatBuffer());
        assertEquals(1, data.tanks().size());
        assertEquals("Plasma", data.tanks().get(0).displayName());
        assertEquals(1, data.statusLines().size());
        assertEquals("42", data.statusLines().get(0).args().get(0));
    }
}
