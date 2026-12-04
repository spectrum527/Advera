package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Suite 2: Verifies 4-fluid world behaviors:
 *
 * <ul>
 *   <li>None of the 4 fluids convert to an infinite 2x2 source.
 *   <li>{@code avera:unstable_mana} damages living entities inside.
 *   <li>{@code avera:healing_hot_spring} heals friendly entities and clears Poison &amp; Wither,
 *       while NEVER healing hostile Zombies.
 * </ul>
 */
final class Suite2FluidsBehavior {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final int WAIT_TICKS = 45;

    private boolean initialized;
    private int startTick;

    private final List<BlockPos> basinOrigins = new ArrayList<>();
    private Mob unstableVictim;
    private float unstableInitialHp;
    private Mob friendlyPatient;
    private Mob hostilePatient;

    boolean tick(ServerLevel level, int tick, QaChecks checks) {
        if (!initialized) {
            setup(level);
            initialized = true;
            startTick = tick;
            return false;
        }
        if (tick - startTick < WAIT_TICKS) {
            return false;
        }

        // 1. Verify zero 2x2 infinite source conversion for all 4 fluids
        for (int i = 0; i < AveraConstants.ALL_FLUIDS.size(); i++) {
            var fp = AveraConstants.ALL_FLUIDS.get(i);
            BlockPos origin = basinOrigins.get(i);
            boolean emptyAIsSource = level.getFluidState(origin.offset(1, 0, 0)).isSource();
            boolean emptyBIsSource = level.getFluidState(origin.offset(0, 0, 1)).isSource();
            var fluid = QaChecks.fluid(fp.id());
            boolean canConvert =
                    fluid.getFluidType()
                            .canConvertToSource(fluid.defaultFluidState(), level, origin);
            checks.check(
                    "s2.fluid.no_infinite_source." + fp.path(),
                    !emptyAIsSource && !emptyBIsSource && !canConvert,
                    "cornerA="
                            + emptyAIsSource
                            + ", cornerB="
                            + emptyBIsSource
                            + ", canConvert="
                            + canConvert);
        }

        // 2. Verify unstable_mana damaged the living entity inside (must have actually ticked & lost HP)
        boolean damaged =
                unstableVictim.tickCount >= 20
                        && (unstableVictim.getHealth() < unstableInitialHp
                                || unstableVictim.isDeadOrDying());
        checks.check(
                "s2.fluid.unstable_mana_damages_entity",
                damaged,
                "initialHp="
                        + unstableInitialHp
                        + ", nowHp="
                        + unstableVictim.getHealth()
                        + ", tickCount="
                        + unstableVictim.tickCount
                        + ", alive="
                        + unstableVictim.isAlive()
                        + ", removal="
                        + unstableVictim.getRemovalReason());

        // 3. Verify healing_hot_spring healed friendly Villager, extinguished fire & cleared Poison + Wither
        boolean friendlyHealed =
                friendlyPatient.isAlive()
                        && friendlyPatient.tickCount >= 20
                        && friendlyPatient.getHealth() > 10.0F;
        boolean poisonCleared = !friendlyPatient.hasEffect(MobEffects.POISON);
        boolean witherCleared = !friendlyPatient.hasEffect(MobEffects.WITHER);
        var healingFluid = QaChecks.fluid(AveraConstants.HEALING_HOT_SPRING_ID);
        boolean fireExtinguished =
                !friendlyPatient.isOnFire()
                        && healingFluid.getFluidType().canExtinguish(friendlyPatient);
        checks.check(
                "s2.fluid.healing_spring_extinguishes_fire",
                fireExtinguished,
                "onFire="
                        + friendlyPatient.isOnFire()
                        + ", canExtinguish="
                        + healingFluid.getFluidType().canExtinguish(friendlyPatient));
        checks.check(
                "s2.fluid.healing_spring_heals_friendly",
                friendlyHealed,
                "villagerHp="
                        + friendlyPatient.getHealth()
                        + ", tickCount="
                        + friendlyPatient.tickCount
                        + ", alive="
                        + friendlyPatient.isAlive()
                        + ", removal="
                        + friendlyPatient.getRemovalReason());
        checks.check(
                "s2.fluid.healing_spring_clears_poison_wither",
                poisonCleared && witherCleared,
                "poison=" + !poisonCleared + ", wither=" + !witherCleared);

        // 4. Verify healing_hot_spring NEVER heals hostile Zombie
        boolean zombieNotHealed =
                hostilePatient.isAlive()
                        && hostilePatient.tickCount >= 20
                        && hostilePatient.getHealth() <= 10.0F
                        && !hostilePatient.hasEffect(MobEffects.REGENERATION);
        checks.check(
                "s2.fluid.healing_spring_never_heals_hostile",
                zombieNotHealed,
                "zombieHp="
                        + hostilePatient.getHealth()
                        + ", tickCount="
                        + hostilePatient.tickCount
                        + ", hasRegen="
                        + hostilePatient.hasEffect(MobEffects.REGENERATION));

        // 5. Regression: all 4 custom FluidTypes implement swim movement (never freeze player/mob)
        for (var fp : AveraConstants.ALL_FLUIDS) {
            var fluid = QaChecks.fluid(fp.id());
            double beforeZ = friendlyPatient.getZ();
            friendlyPatient.setDeltaMovement(0.0, 0.0, 0.15);
            boolean handled =
                    fluid.getFluidType()
                            .move(
                                    fluid.defaultFluidState(),
                                    friendlyPatient,
                                    new Vec3(0.0, 0.0, 1.0),
                                    0.08);
            double movedDist = Math.abs(friendlyPatient.getZ() - beforeZ);
            checks.check(
                    "s2.fluid.swim_physics_moves_entity." + fp.path(),
                    handled && movedDist > 0.01,
                    "handled=" + handled + ", movedDist=" + movedDist);
        }

        // Cleanup entities so they don't wander or interfere
        if (unstableVictim.isAlive()) {
            unstableVictim.discard();
        }
        if (friendlyPatient.isAlive()) {
            friendlyPatient.discard();
        }
        if (hostilePatient.isAlive()) {
            hostilePatient.discard();
        }
        return true;
    }

    private void setup(ServerLevel level) {
        // Build 4 stone-walled 2x2 basins at x = 4, 10, 16, 22, z = 4
        for (int i = 0; i < AveraConstants.ALL_FLUIDS.size(); i++) {
            var fp = AveraConstants.ALL_FLUIDS.get(i);
            BlockPos origin = new BlockPos(4 + i * 6, Y, 4);
            basinOrigins.add(origin);
            buildStoneBasin(level, origin, 2, 2, false);
            BlockState fluidBlock = QaChecks.block(fp.id()).defaultBlockState();
            level.setBlockAndUpdate(origin.offset(0, 0, 0), fluidBlock);
            level.setBlockAndUpdate(origin.offset(1, 0, 1), fluidBlock);
            level.setBlockAndUpdate(origin.offset(1, 0, 0), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(0, 0, 1), Blocks.AIR.defaultBlockState());
        }

        // Unstable mana burn pit at (30, Y, 4) size 3x3
        BlockPos unstableOrigin = new BlockPos(30, Y, 4);
        buildStoneBasin(level, unstableOrigin, 3, 3, true);
        BlockState unstableState =
                QaChecks.block(AveraConstants.UNSTABLE_MANA_ID).defaultBlockState();
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                level.setBlockAndUpdate(unstableOrigin.offset(dx, 0, dz), unstableState);
            }
        }
        unstableVictim =
                QaPlatform.spawnCow(
                        level, unstableOrigin.getX() + 1.5, Y + 0.1, unstableOrigin.getZ() + 1.5);
        unstableVictim.setNoAi(false);
        unstableInitialHp = unstableVictim.getHealth();

        // Healing hot spring pit A (friendly Villager) at (38, Y, 4) size 3x3
        BlockPos healingFriendlyOrigin = new BlockPos(38, Y, 4);
        buildStoneBasin(level, healingFriendlyOrigin, 3, 3, true);
        BlockState healingState =
                QaChecks.block(AveraConstants.HEALING_HOT_SPRING_ID).defaultBlockState();
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                level.setBlockAndUpdate(healingFriendlyOrigin.offset(dx, 0, dz), healingState);
            }
        }
        friendlyPatient =
                QaPlatform.spawnVillager(
                        level,
                        healingFriendlyOrigin.getX() + 1.5,
                        Y + 0.1,
                        healingFriendlyOrigin.getZ() + 1.5);
        friendlyPatient.setNoAi(false);
        friendlyPatient.setHealth(10.0F);
        friendlyPatient.setRemainingFireTicks(200);
        friendlyPatient.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        friendlyPatient.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));

        // Healing hot spring pit B (hostile Zombie, isolated & roofed) at (44, Y, 4) size 3x3
        BlockPos healingHostileOrigin = new BlockPos(44, Y, 4);
        buildStoneBasin(level, healingHostileOrigin, 3, 3, true);
        for (int dx = 0; dx < 3; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                level.setBlockAndUpdate(healingHostileOrigin.offset(dx, 0, dz), healingState);
            }
        }
        hostilePatient =
                QaPlatform.spawnZombie(
                        level,
                        healingHostileOrigin.getX() + 1.5,
                        Y + 0.1,
                        healingHostileOrigin.getZ() + 1.5);
        hostilePatient.setNoAi(false);
        hostilePatient.setHealth(10.0F);
    }

    private static void buildStoneBasin(
            ServerLevel level, BlockPos origin, int widthX, int widthZ, boolean withRoof) {
        for (int dx = -1; dx <= widthX; dx++) {
            for (int dz = -1; dz <= widthZ; dz++) {
                boolean wall = dx == -1 || dx == widthX || dz == -1 || dz == widthZ;
                level.setBlock(
                        origin.offset(dx, -1, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                if (wall) {
                    level.setBlock(
                            origin.offset(dx, 0, dz),
                            Blocks.STONE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                    if (withRoof) {
                        level.setBlock(
                                origin.offset(dx, 1, dz),
                                Blocks.STONE.defaultBlockState(),
                                Block.UPDATE_CLIENTS);
                        level.setBlock(
                                origin.offset(dx, 2, dz),
                                Blocks.STONE.defaultBlockState(),
                                Block.UPDATE_CLIENTS);
                    }
                } else {
                    level.setBlock(
                            origin.offset(dx, 0, dz),
                            Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                    level.setBlock(
                            origin.offset(dx, 1, dz),
                            Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                    level.setBlock(
                            origin.offset(dx, 2, dz),
                            Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
                if (withRoof) {
                    level.setBlock(
                            origin.offset(dx, 3, dz),
                            Blocks.STONE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
