package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionTarget;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.common.mana.ManaAmount;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ExecutionerEngineTest {

    @Test
    void safetyExemptionsAlwaysExcludePlayersTamedArmorStandsAndBlacklist() {
        Set<String> blacklist = Set.of("minecraft:villager", "twilightforest:quest_ram");

        assertEquals(
                CreatureCategory.EXCLUDED,
                ExecutionerEngine.classifyTarget(ExecutionTarget.player(20.0), blacklist));
        assertEquals(
                CreatureCategory.EXCLUDED,
                ExecutionerEngine.classifyTarget(
                        ExecutionTarget.tamed("minecraft:wolf", 20.0), blacklist));
        assertEquals(
                CreatureCategory.EXCLUDED,
                ExecutionerEngine.classifyTarget(ExecutionTarget.armorStand(), blacklist));
        assertEquals(
                CreatureCategory.EXCLUDED,
                ExecutionerEngine.classifyTarget(
                        ExecutionTarget.mob("minecraft:villager", 20.0, CreatureCategory.ORGANIC),
                        blacklist));

        // Excluded targets yield zero fluid
        assertEquals(
                ManaAmount.ZERO,
                ExecutionerEngine.computeKillFluidYield(ExecutionTarget.player(20.0), blacklist));
        assertEquals(
                ManaAmount.ZERO,
                ExecutionerEngine.computeKillFluidYield(
                        ExecutionTarget.tamed("iceandfire:fire_dragon", 500.0), blacklist));
    }

    @Test
    void pulseIntervalAndEnergyPricingMatchSpec() {
        assertEquals(10, ExecutionerEngine.pulseIntervalTicks(0));
        assertEquals(7, ExecutionerEngine.pulseIntervalTicks(1));
        assertEquals(5, ExecutionerEngine.pulseIntervalTicks(2));
        assertEquals(3, ExecutionerEngine.pulseIntervalTicks(3));
        assertEquals(2, ExecutionerEngine.pulseIntervalTicks(4));
        assertEquals(2, ExecutionerEngine.pulseIntervalTicks(10));

        // LOOT_DROP: 64 * 2^L
        assertEquals(256, ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, 0));
        assertEquals(512, ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, 1));
        assertEquals(1_024, ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, 2));
        assertEquals(2_048, ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, 3));
        assertEquals(2_048, ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.LOOT_DROP, 99));

        // FLUID_HARVEST: always 256 FE regardless of looting slider
        for (int looting = 0; looting <= 3; looting++) {
            assertEquals(
                    256,
                    ExecutionerEngine.strikeEnergyPerTarget(ExecutionMode.FLUID_HARVEST, looting));
        }
    }

    @Test
    void nonlinearFluidYieldFormulaMatchesAllDesignBenchmarks() {
        assertEquals(40, ExecutionerEngine.computeTotalFluidYieldMb(1.0));
        assertEquals(216, ExecutionerEngine.computeTotalFluidYieldMb(20.0));
        assertEquals(356, ExecutionerEngine.computeTotalFluidYieldMb(40.0));
        assertEquals(418, ExecutionerEngine.computeTotalFluidYieldMb(50.0));
        assertEquals(689, ExecutionerEngine.computeTotalFluidYieldMb(100.0));
        assertEquals(922, ExecutionerEngine.computeTotalFluidYieldMb(150.0));
        assertEquals(1_134, ExecutionerEngine.computeTotalFluidYieldMb(200.0));
        assertEquals(1_519, ExecutionerEngine.computeTotalFluidYieldMb(300.0));
        assertEquals(2_194, ExecutionerEngine.computeTotalFluidYieldMb(500.0));
        assertEquals(2_500, ExecutionerEngine.computeTotalFluidYieldMb(600.0));
        assertEquals(2_500, ExecutionerEngine.computeTotalFluidYieldMb(2_000.0));
    }

    @Test
    void hybridSplitIronGolemMultiplierAndMax8TargetsPerPulse() {
        // Hybrid 100 HP -> 689 mB -> floor(689/2)=344 inorganic + ceil(689/2)=345 organic
        ExecutionTarget skeletonBoss =
                ExecutionTarget.mob("minecraft:wither_skeleton", 100.0, CreatureCategory.HYBRID);
        ManaAmount hybridYield = ExecutionerEngine.computeKillFluidYield(skeletonBoss, Set.of());
        assertEquals(new ManaAmount(344, 345), hybridYield);

        // Custom weighted hybrid (e.g. cataclysm:ignis 0.65 / 0.35 on 500 HP = 2194 mB)
        ExecutionTarget ignis =
                ExecutionTarget.weightedHybrid("cataclysm:ignis", 500.0, 0.65, 0.35);
        ManaAmount ignisYield = ExecutionerEngine.computeKillFluidYield(ignis, Set.of());
        assertEquals(2_194, ignisYield.totalMb());
        assertTrue(ignisYield.inorganicMb() > ignisYield.organicMb());

        // Player-created iron golem (100 HP -> 689 mB * 0.5 = 345 mB inorganic)
        ExecutionTarget ironGolem = ExecutionTarget.playerCreatedIronGolem(100.0);
        assertEquals(
                ManaAmount.ofInorganic(345),
                ExecutionerEngine.computeKillFluidYield(ironGolem, Set.of(), 0.5));
        assertEquals(
                ManaAmount.ZERO, ExecutionerEngine.computeKillFluidYield(ironGolem, Set.of(), 0.0));

        // Pulse planning caps at 8 non-excluded targets
        List<ExecutionTarget> candidates = new ArrayList<>();
        candidates.add(ExecutionTarget.player(20.0));
        for (int i = 0; i < 12; i++) {
            candidates.add(ExecutionTarget.mob("minecraft:zombie", 20.0, CreatureCategory.HYBRID));
        }

        ExecutionerEngine.PulsePlan plan =
                ExecutionerEngine.planPulse(
                        candidates, Set.of(), ExecutionMode.LOOT_DROP, 2, 10_000, 8.0);
        assertEquals(8, plan.selectedTargets().size());
        assertEquals(1_024, plan.fePerTarget());
        assertEquals(8 * 1_024, plan.totalFeRequired());
        assertEquals(8.0, plan.damagePerTarget(), 1e-9);
        assertFalse(plan.selectedTargets().stream().anyMatch(ExecutionTarget::isPlayer));
    }
}
