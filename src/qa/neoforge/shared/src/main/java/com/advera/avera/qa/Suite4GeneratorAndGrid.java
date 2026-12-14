package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.power.EuBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Suite 4: Verifies Dual-Resonance Mana Fluid Generator (1,440 FE/t output, FE export over Machinera
 * cable into Machinera MFE storage, and strict rejection of {@code unstable_mana} and {@code
 * healing_hot_spring}).
 */
final class Suite4GeneratorAndGrid {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final BlockPos GEN_POS = new BlockPos(32, Y, 24);
    private static final BlockPos CABLE_POS = new BlockPos(33, Y, 24);
    private static final BlockPos MFE_POS = new BlockPos(34, Y, 24);

    private boolean initialized;
    private int startTick;
    private boolean sawDualResonance360;

    boolean tick(ServerLevel level, int tick, QaChecks checks) {
        if (!initialized) {
            setup(level, checks);
            initialized = true;
            startTick = tick;
            return false;
        }

        ManaFluidGeneratorBlockEntity gen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(GEN_POS);
        if (gen.activeMode() == ManaGeneratorMode.DUAL_RESONANCE
                && gen.lastOutputFePerTick() == 1440) {
            sawDualResonance360 = true;
        }

        if (tick - startTick < 40) {
            return false;
        }

        BlockEntity mfeBe = level.getBlockEntity(MFE_POS);
        double mfeStored = (mfeBe instanceof EuBuffer buf) ? buf.bufferedEu().stored() : -1.0;

        checks.check(
                "s4.gen.dual_resonance_360_eu_t",
                sawDualResonance360,
                "mode=" + gen.activeMode() + ", lastFe/t=" + gen.lastOutputFePerTick());
        checks.check(
                "s4.gen.consumed_both_mana_fluids",
                gen.inorganicMb() < 2_000 && gen.organicMb() < 2_000,
                "inorg=" + gen.inorganicMb() + ", org=" + gen.organicMb());
        checks.check(
                "s4.gen.exported_fe_over_mhera_grid",
                mfeStored > 0.0,
                "mfeStoredFe=" + mfeStored + ", genBufferedFe=" + gen.storedFe());

        return true;
    }

    private void setup(ServerLevel level, QaChecks checks) {
        QaChecks.placeBlock(
                level, GEN_POS, AveraConstants.MANA_FLUID_GENERATOR_ID, Direction.SOUTH);
        QaChecks.placeBlock(level, CABLE_POS, "mhera:glass_fibre_cable");
        // MFE output face points EAST (away from cable on WEST), so WEST accepts HV input
        QaChecks.placeBlock(level, MFE_POS, "mhera:mfe", Direction.EAST);

        // Verify unstable_mana and healing_hot_spring are rejected by fluid capability
        int rejectedUnstable =
                AveraPlatform.pushFluidToNeighbor(
                        level, GEN_POS, Direction.UP, AveraConstants.UNSTABLE_MANA_ID, 1_000);
        int rejectedHealing =
                AveraPlatform.pushFluidToNeighbor(
                        level, GEN_POS, Direction.UP, AveraConstants.HEALING_HOT_SPRING_ID, 1_000);
        checks.check(
                "s4.gen.rejects_unstable_and_healing",
                rejectedUnstable == 0 && rejectedHealing == 0,
                "unstableAccepted=" + rejectedUnstable + ", healingAccepted=" + rejectedHealing);

        // Fill inorganic + organic mana via real NeoForge block fluid capability
        int filledInorg =
                AveraPlatform.pushFluidToNeighbor(
                        level, GEN_POS, Direction.UP, AveraConstants.INORGANIC_MANA_ID, 2_000);
        int filledOrg =
                AveraPlatform.pushFluidToNeighbor(
                        level, GEN_POS, Direction.UP, AveraConstants.ORGANIC_MANA_ID, 2_000);
        checks.check(
                "s4.gen.accepts_inorganic_and_organic",
                filledInorg == 2_000 && filledOrg == 2_000,
                "inorg=" + filledInorg + ", org=" + filledOrg);
    }
}
