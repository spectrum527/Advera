package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Suite 6: Verifies High-Voltage Executioner in both {@link ExecutionMode#FLUID_HARVEST} (kill-only
 * nonlinear fluid yield, drop cancellation, sparing tamed wolf &amp; villager) and {@link
 * ExecutionMode#LOOT_DROP} (internal loot collection &amp; no fluid harvest).
 */
final class Suite6Executioner {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final BlockPos EXEC_POS = new BlockPos(44, Y, 38);

    private int subPhase;
    private int phaseStartTick;
    private Mob fluidZombie;
    private Mob tamedWolf;
    private Mob villager;
    private Mob lootZombie;
    private int organicAfterFluidKill;
    private boolean observedNoKnockbackAndImmobilize;
    private double zombieStartX;
    private double zombieStartZ;
    private double maxHorizontalDriftWhileStruck;

    boolean tick(ServerLevel level, int tick, QaChecks checks) {
        if (subPhase == 0) {
            setupFluidPhase(level);
            subPhase = 1;
            phaseStartTick = tick;
            return false;
        }

        HighVoltageExecutionerBlockEntity exec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(EXEC_POS);
        exec.receive(10_000.0);

        if (subPhase == 1) {
            if (fluidZombie.isAlive()) {
                if (fluidZombie.getHealth() < fluidZombie.getMaxHealth()) {
                    double drift =
                            Math.hypot(
                                    fluidZombie.getX() - zombieStartX,
                                    fluidZombie.getZ() - zombieStartZ);
                    maxHorizontalDriftWhileStruck = Math.max(maxHorizontalDriftWhileStruck, drift);
                    var vel = fluidZombie.getDeltaMovement();
                    if (Math.hypot(vel.x, vel.z) < 0.05 && vel.y <= 0.05) {
                        observedNoKnockbackAndImmobilize = true;
                    }
                }
                if (tick - phaseStartTick > 120) {
                    throw new AssertionError(
                            "Suite 6 fluid harvest zombie still alive: hp="
                                    + fluidZombie.getHealth()
                                    + ", eu="
                                    + exec.storedEu());
                }
                return false;
            }
            checks.check(
                    "s6.exec.no_knockback_and_immobilizes_target",
                    observedNoKnockbackAndImmobilize && maxHorizontalDriftWhileStruck < 0.25,
                    "observed="
                            + observedNoKnockbackAndImmobilize
                            + ", maxDrift="
                            + maxHorizontalDriftWhileStruck);

            int expectedTotal = ExecutionerEngine.computeTotalFluidYieldMb(20.0);
            int expectedInorg = expectedTotal / 2;
            int expectedOrg = expectedTotal - expectedInorg;
            int lootSlotsUsed = countLootItems(exec);
            AABB cageBox =
                    new AABB(
                            EXEC_POS.getX() - 2.0,
                            EXEC_POS.getY(),
                            EXEC_POS.getZ() - 2.0,
                            EXEC_POS.getX() + 3.0,
                            EXEC_POS.getY() + 4.0,
                            EXEC_POS.getZ() + 3.0);
            List<ItemEntity> worldDrops = level.getEntitiesOfClass(ItemEntity.class, cageBox);

            // minecraft:zombie is in #avera:hybrid_mobs -> splits floor(V/2) inorganic + ceil(V/2)
            // organic
            checks.check(
                    "s6.exec.fluid_harvest_nonlinear_yield",
                    exec.inorganicMb() == expectedInorg && exec.organicMb() == expectedOrg,
                    "inorganicMb="
                            + exec.inorganicMb()
                            + ", organicMb="
                            + exec.organicMb()
                            + " (expected="
                            + expectedInorg
                            + "+"
                            + expectedOrg
                            + "="
                            + expectedTotal
                            + ")");
            checks.check(
                    "s6.exec.fluid_harvest_cancels_drops",
                    lootSlotsUsed == 0 && worldDrops.isEmpty(),
                    "lootSlots=" + lootSlotsUsed + ", worldDrops=" + worldDrops.size());
            checks.check(
                    "s6.exec.spares_tamed_wolf_and_villager",
                    tamedWolf.isAlive()
                            && tamedWolf.getHealth() == tamedWolf.getMaxHealth()
                            && villager.isAlive()
                            && villager.getHealth() == villager.getMaxHealth(),
                    "wolfHp=" + tamedWolf.getHealth() + ", villagerHp=" + villager.getHealth());

            organicAfterFluidKill = exec.organicMb();
            tamedWolf.discard();
            villager.discard();

            // Transition to LOOT_DROP mode
            exec.toggleMode();
            exec.setLootingLevel(2);
            checks.check(
                    "s6.exec.switched_to_loot_mode",
                    exec.mode() == ExecutionMode.LOOT_DROP && exec.lootingLevel() == 2,
                    "mode=" + exec.mode() + ", looting=" + exec.lootingLevel());

            lootZombie =
                    QaPlatform.spawnZombie(
                            level, EXEC_POS.getX() + 0.5, Y + 1.1, EXEC_POS.getZ() + 0.5);
            QaPlatform.setGuaranteedMainHandDrop(lootZombie, new ItemStack(Items.IRON_SWORD));
            subPhase = 2;
            phaseStartTick = tick;
            return false;
        }

        if (lootZombie.isAlive()) {
            if (tick - phaseStartTick > 120) {
                throw new AssertionError(
                        "Suite 6 loot drop zombie still alive: hp="
                                + lootZombie.getHealth()
                                + ", eu="
                                + exec.storedEu());
            }
            return false;
        }

        boolean collectedIronSword = false;
        for (int i = HighVoltageExecutionerBlockEntity.SLOT_LOOT_START;
                i < HighVoltageExecutionerBlockEntity.LOOT_COUNT;
                i++) {
            if (exec.getItem(i).is(Items.IRON_SWORD)) {
                collectedIronSword = true;
                break;
            }
        }
        checks.check(
                "s6.exec.loot_drop_collected_into_machine",
                collectedIronSword && exec.organicMb() == organicAfterFluidKill,
                "collectedSword="
                        + collectedIronSword
                        + ", organicUnchanged="
                        + (exec.organicMb() == organicAfterFluidKill));
        return true;
    }

    private void setupFluidPhase(ServerLevel level) {
        // Build stone cage enclosing 3x3x3 above EXEC_POS with roof so zombies never sunburn
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean outer = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                level.setBlock(
                        EXEC_POS.offset(dx, -1, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        EXEC_POS.offset(dx, 0, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                for (int dy = 1; dy <= 3; dy++) {
                    level.setBlock(
                            EXEC_POS.offset(dx, dy, dz),
                            outer
                                    ? Blocks.STONE.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
                level.setBlock(
                        EXEC_POS.offset(dx, 4, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }

        QaChecks.placeBlock(
                level, EXEC_POS, AveraConstants.HIGH_VOLTAGE_EXECUTIONER_ID, Direction.SOUTH);
        HighVoltageExecutionerBlockEntity exec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(EXEC_POS);
        exec.toggleMode(); // LOOT_DROP -> FLUID_HARVEST
        exec.receive(100_000.0);

        var owner = AveraPlatform.getFakePlayer(level);
        tamedWolf =
                QaPlatform.spawnTamedWolf(
                        level, owner, EXEC_POS.getX() - 0.5, Y + 1.1, EXEC_POS.getZ() + 0.5);
        villager =
                QaPlatform.spawnVillager(
                        level, EXEC_POS.getX() + 1.5, Y + 1.1, EXEC_POS.getZ() + 0.5);
        fluidZombie =
                QaPlatform.spawnZombie(
                        level, EXEC_POS.getX() + 0.5, Y + 1.1, EXEC_POS.getZ() + 0.5);
        zombieStartX = fluidZombie.getX();
        zombieStartZ = fluidZombie.getZ();
        maxHorizontalDriftWhileStruck = 0.0;
        observedNoKnockbackAndImmobilize = false;
        QaPlatform.setGuaranteedMainHandDrop(fluidZombie, new ItemStack(Items.GOLDEN_HELMET));
    }

    private static int countLootItems(HighVoltageExecutionerBlockEntity exec) {
        int total = 0;
        for (int i = HighVoltageExecutionerBlockEntity.SLOT_LOOT_START;
                i < HighVoltageExecutionerBlockEntity.LOOT_COUNT;
                i++) {
            total += exec.getItem(i).getCount();
        }
        return total;
    }
}
