package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.RecursionGuard;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Suite 7: Verifies Mana Quencher ({@code arcane_strike} Lv1 + {@code decay} Lv1 coexistence on a
 * single diamond sword) and live combat hooks (bonus magic damage without recursion or i-frame
 * swallow, plus 80-tick Wither I).
 */
final class Suite7QuencherAndCombat {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final BlockPos QUENCH_POS = new BlockPos(8, Y, 50);
    private static final BlockPos ARENA_ORIGIN = new BlockPos(18, Y, 48);

    private int subPhase;
    private int phaseStartTick;

    boolean tick(ServerLevel level, int tick, QaChecks checks) {
        if (subPhase == 0) {
            setup(level, checks);
            subPhase = 1;
            phaseStartTick = tick;
            return false;
        }

        ManaQuencherBlockEntity quencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(QUENCH_POS);
        quencher.receive(50_000.0);

        ItemStack sword = quencher.getItem(ManaQuencherBlockEntity.SLOT_WEAPON);

        if (subPhase == 1) {
            int arcaneLv =
                    AveraPlatform.enchantmentLevel(level, sword, AveraConstants.ARCANE_STRIKE_ID);
            if (arcaneLv < 1) {
                if (tick - phaseStartTick > 260) {
                    throw new AssertionError(
                            "Suite 7 Arcane Strike Lv1 quench timed out: progress="
                                    + quencher.progressTicks()
                                    + ", inorg="
                                    + quencher.inorganicMb()
                                    + ", org="
                                    + quencher.organicMb()
                                    + ", fe="
                                    + quencher.storedFe());
                }
                return false;
            }
            checks.check(
                    "s7.quencher.arcane_strike_lv1_applied",
                    arcaneLv == 1
                            && quencher.inorganicMb() == 6_000
                            && quencher.organicMb() == 6_000,
                    "arcaneLv="
                            + arcaneLv
                            + ", inorg="
                            + quencher.inorganicMb()
                            + ", org="
                            + quencher.organicMb());

            // Switch to DECAY and quench the SAME sword to prove coexistence
            quencher.toggleTargetKind();
            checks.check(
                    "s7.quencher.toggled_to_decay",
                    quencher.targetKind() == QuenchEnchantmentKind.DECAY,
                    quencher.targetKind().name());
            subPhase = 2;
            phaseStartTick = tick;
            return false;
        }

        int decayLv = AveraPlatform.enchantmentLevel(level, sword, AveraConstants.DECAY_ID);
        if (decayLv < 1) {
            if (tick - phaseStartTick > 260) {
                throw new AssertionError(
                        "Suite 7 Decay Lv1 quench timed out: progress="
                                + quencher.progressTicks()
                                + ", inorg="
                                + quencher.inorganicMb()
                                + ", org="
                                + quencher.organicMb());
            }
            return false;
        }

        // Exercise the host saber on the same tick as its native standby drain.
        if (QaChecks.hasItem("mhera:quantum_saber") && level.getGameTime() % 16 != 0) return false;
        int arcaneLv =
                AveraPlatform.enchantmentLevel(level, sword, AveraConstants.ARCANE_STRIKE_ID);
        checks.check(
                "s7.quencher.arcane_and_decay_coexist",
                arcaneLv == 1
                        && decayLv == 1
                        && quencher.inorganicMb() == 4_000
                        && quencher.organicMb() == 4_000,
                "arcane=" + arcaneLv + ", decay=" + decayLv);

        // Live combat test: compare baseline unenchanted diamond sword vs quenched sword
        var attacker = AveraPlatform.getFakePlayer(level);
        attacker.setPos(ARENA_ORIGIN.getX() + 2.0, Y, ARENA_ORIGIN.getZ() + 2.0);

        Mob baselineMob =
                QaPlatform.spawnZombie(
                        level, ARENA_ORIGIN.getX() + 1.5, Y + 0.1, ARENA_ORIGIN.getZ() + 2.5);
        Mob quenchedMob =
                QaPlatform.spawnZombie(
                        level, ARENA_ORIGIN.getX() + 3.5, Y + 0.1, ARENA_ORIGIN.getZ() + 2.5);

        float baseBefore = baselineMob.getHealth();
        attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        AveraPlatform.hurtEntity(
                baselineMob, level, level.damageSources().playerAttack(attacker), 7.0F);
        float baseDamage = baseBefore - baselineMob.getHealth();

        float quenchedBefore = quenchedMob.getHealth();
        attacker.setItemInHand(InteractionHand.MAIN_HAND, sword.copy());
        AveraPlatform.hurtEntity(
                quenchedMob, level, level.damageSources().playerAttack(attacker), 7.0F);
        float quenchedDamage = quenchedBefore - quenchedMob.getHealth();
        attacker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        MobEffectInstance wither = quenchedMob.getEffect(MobEffects.WITHER);
        checks.check(
                "s7.combat.arcane_strike_bonus_magic_damage",
                quenchedDamage > baseDamage + 1.0F && !RecursionGuard.ARCANE_STRIKE.isActive(),
                "baseDmg=" + baseDamage + ", quenchedDmg=" + quenchedDamage);
        checks.check(
                "s7.combat.decay_applies_80t_wither_I",
                wither != null && wither.getAmplifier() == 0 && wither.getDuration() >= 75,
                wither == null
                        ? "none"
                        : "amp=" + wither.getAmplifier() + ", dur=" + wither.getDuration());

        baselineMob.discard();
        quenchedMob.discard();
        GearChecks.run(level,checks);
        return true;
    }

    private void setup(ServerLevel level, QaChecks checks) {
        QaChecks.placeBlock(level, QUENCH_POS, AveraConstants.MANA_QUENCHER_ID, Direction.SOUTH);
        ManaQuencherBlockEntity quencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(QUENCH_POS);

        int inorg =
                AveraPlatform.pushFluidToNeighbor(
                        level, QUENCH_POS, Direction.UP, AveraConstants.INORGANIC_MANA_ID, 8_000);
        int org =
                AveraPlatform.pushFluidToNeighbor(
                        level, QUENCH_POS, Direction.UP, AveraConstants.ORGANIC_MANA_ID, 8_000);
        checks.check(
                "s7.quencher.fluids_loaded",
                inorg == 8_000 && org == 8_000,
                "inorg=" + inorg + ", org=" + org);

        quencher.setItem(ManaQuencherBlockEntity.SLOT_WEAPON, new ItemStack(Items.DIAMOND_SWORD));
        quencher.receive(500_000.0);

        // Roofed combat pen so zombies never burn in daylight
        for (int dx = 0; dx <= 4; dx++) {
            for (int dz = 0; dz <= 4; dz++) {
                level.setBlock(
                        ARENA_ORIGIN.offset(dx, -1, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        ARENA_ORIGIN.offset(dx, 4, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
    }
}
