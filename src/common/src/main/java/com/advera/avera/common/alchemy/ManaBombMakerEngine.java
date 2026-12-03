package com.advera.avera.common.alchemy;

import com.advera.avera.common.AveraConstants;

/**
 * Pure Java state machine for the Mana Bomb Maker ({@code avera:mana_bomb_maker}).
 *
 * <p>Condenses {@value #FLUID_COST_MB} mB of {@code avera:unstable_mana} at {@value
 * #BASE_EU_PER_TICK} EU/t for {@value #BASE_DURATION_TICKS} ticks ({@value #BASE_TOTAL_EU} EU) into
 * {@code 1x avera:unstable_mana_bomb} (max stack {@value #BOMB_MAX_STACK}), supporting overclocker
 * speed and energy scaling.
 */
public final class ManaBombMakerEngine {

    public static final int FLUID_COST_MB = 10;
    public static final int BASE_EU_PER_TICK = 2;
    public static final int BASE_DURATION_TICKS = 100;
    public static final int BASE_TOTAL_EU = BASE_EU_PER_TICK * BASE_DURATION_TICKS;
    public static final int BOMB_MAX_STACK = 16;

    /** Operational status on a given tick. */
    public enum Status {
        IDLE,
        OUTPUT_FULL,
        NO_POWER,
        RUNNING
    }

    /** Outcome of ticking {@link ManaBombMakerEngine}. */
    public record TickResult(
            Status status,
            boolean completed,
            int euConsumed,
            int unstableManaConsumedMb,
            int bombsProduced) {

        public static TickResult idle() {
            return new TickResult(Status.IDLE, false, 0, 0, 0);
        }

        public static TickResult outputFull() {
            return new TickResult(Status.OUTPUT_FULL, false, 0, 0, 0);
        }

        public static TickResult noPower() {
            return new TickResult(Status.NO_POWER, false, 0, 0, 0);
        }

        public static TickResult running(int euConsumed) {
            return new TickResult(Status.RUNNING, false, euConsumed, 0, 0);
        }

        public static TickResult completed(int euConsumed) {
            return new TickResult(Status.RUNNING, true, euConsumed, FLUID_COST_MB, 1);
        }
    }

    private int progressTicks;

    /**
     * Checks whether a fluid ID is accepted by the Mana Bomb Maker input tank.
     *
     * @param fluidId full fluid registry ID
     * @return {@code true} only for {@code avera:unstable_mana}
     */
    public static boolean isAcceptedFluid(String fluidId) {
        return AveraConstants.UNSTABLE_MANA_ID.equals(fluidId);
    }

    /**
     * Computes effective crafting duration in ticks with Machinera overclocker scaling ({@code
     * 0.7^n}).
     *
     * @param overclockerCount number of installed overclocker upgrades
     * @return effective ticks ({@code >= 1})
     */
    public static int effectiveDurationTicks(int overclockerCount) {
        int n = Math.max(0, overclockerCount);
        return Math.max(1, (int) Math.round(BASE_DURATION_TICKS * Math.pow(0.7, n)));
    }

    /**
     * Computes effective EU/t draw with Machinera overclocker scaling ({@code 1.6^n}).
     *
     * @param overclockerCount number of installed overclocker upgrades
     * @return effective EU/t ({@code >= 1})
     */
    public static int effectiveEuPerTick(int overclockerCount) {
        int n = Math.max(0, overclockerCount);
        return Math.max(1, (int) Math.round(BASE_EU_PER_TICK * Math.pow(1.6, n)));
    }

    /**
     * Advances the Mana Bomb Maker by one tick using explicit EU/t and duration values.
     *
     * @param availableUnstableManaMb current {@code avera:unstable_mana} in tank (mB)
     * @param availableEu stored EU in buffer
     * @param currentOutputCount current bomb count in output slot
     * @param euPerTick effective EU/t
     * @param durationTicks effective duration in ticks
     * @return tick outcome
     */
    public TickResult tickWithParameters(
            int availableUnstableManaMb,
            int availableEu,
            int currentOutputCount,
            int euPerTick,
            int durationTicks) {
        if (availableUnstableManaMb < FLUID_COST_MB) {
            progressTicks = 0;
            return TickResult.idle();
        }
        if (currentOutputCount >= BOMB_MAX_STACK) {
            return TickResult.outputFull();
        }

        int effectiveEu = Math.max(1, euPerTick);
        int effectiveDuration = Math.max(1, durationTicks);
        if (availableEu < effectiveEu) {
            return TickResult.noPower();
        }

        progressTicks++;
        if (progressTicks >= effectiveDuration) {
            progressTicks = 0;
            return TickResult.completed(effectiveEu);
        }
        return TickResult.running(effectiveEu);
    }

    /**
     * Advances the Mana Bomb Maker by one tick using overclocker count scaling.
     *
     * @param availableUnstableManaMb current {@code avera:unstable_mana} in tank (mB)
     * @param availableEu stored EU in buffer
     * @param currentOutputCount current bomb count in output slot
     * @param overclockerCount installed overclocker count
     * @return tick outcome
     */
    public TickResult tick(
            int availableUnstableManaMb,
            int availableEu,
            int currentOutputCount,
            int overclockerCount) {
        return tickWithParameters(
                availableUnstableManaMb,
                availableEu,
                currentOutputCount,
                effectiveEuPerTick(overclockerCount),
                effectiveDurationTicks(overclockerCount));
    }

    public void resetProgress() {
        progressTicks = 0;
    }

    public int getProgressTicks() {
        return progressTicks;
    }

    public void setProgressTicks(int progressTicks) {
        this.progressTicks = Math.max(0, progressTicks);
    }
}
