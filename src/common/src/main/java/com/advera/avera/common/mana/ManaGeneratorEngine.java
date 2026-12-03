package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;

/**
 * Pure Java state machine for the Mana Fluid Generator ({@code avera:mana_fluid_generator}).
 *
 * <p>Operates at HV ({@value #VOLTAGE} EU/pkt, {@value #DEFAULT_EU_BUFFER} EU buffer, {@value
 * #TANK_CAPACITY_MB} mB per tank) across three active modes:
 *
 * <ul>
 *   <li>{@link ManaGeneratorMode#INORGANIC_BURST}: {@code 2 mB/t -> 160 EU/t} (80 EU/mB)
 *   <li>{@link ManaGeneratorMode#ORGANIC_ENDURANCE}: {@code 1 mB/t -> 100 EU/t} (100 EU/mB)
 *   <li>{@link ManaGeneratorMode#DUAL_RESONANCE}: {@code 2 + 1 mB/t -> 360 EU/t} (120 EU/mB)
 * </ul>
 *
 * <p>Uses an exact integer fractional ledger ({@code pendingEu} and {@code organicHalfMbReserve})
 * so zero EU and zero millibuckets are ever lost across partial tanks or near-full EU buffers.
 * Explicitly rejects {@code avera:unstable_mana} and {@code avera:healing_hot_spring}.
 */
public final class ManaGeneratorEngine {

    public static final int VOLTAGE = AveraConstants.GENERATOR_VOLTAGE;
    public static final int DEFAULT_EU_BUFFER = AveraConstants.GENERATOR_EU_BUFFER;
    public static final int TANK_CAPACITY_MB = AveraConstants.GENERATOR_TANK_CAPACITY;

    public static final int INORGANIC_RATE_MB = 2;
    public static final int INORGANIC_EU_PER_MB = 80;
    public static final int INORGANIC_EU_PER_TICK = 160;

    public static final int ORGANIC_RATE_MB = 1;
    public static final int ORGANIC_EU_PER_MB = 100;
    public static final int ORGANIC_EU_PER_TICK = 100;

    public static final int DUAL_INORGANIC_RATE_MB = 2;
    public static final int DUAL_ORGANIC_RATE_MB = 1;
    public static final int DUAL_EU_PER_TICK = 360;
    public static final int DUAL_HALF_BATCH_EU = 180;

    private int pendingEu;
    private int organicHalfMbReserve;
    private ManaGeneratorMode pendingMode = ManaGeneratorMode.IDLE;
    private ManaGeneratorMode activeMode = ManaGeneratorMode.IDLE;

    /**
     * Checks whether a fluid ID is accepted by the inorganic fuel tank.
     *
     * @param fluidId full fluid ID
     * @return {@code true} only for {@code avera:inorganic_mana}
     */
    public static boolean isAcceptedInorganicFluid(String fluidId) {
        return AveraConstants.INORGANIC_MANA_ID.equals(fluidId);
    }

    /**
     * Checks whether a fluid ID is accepted by the organic fuel tank.
     *
     * @param fluidId full fluid ID
     * @return {@code true} only for {@code avera:organic_mana}
     */
    public static boolean isAcceptedOrganicFluid(String fluidId) {
        return AveraConstants.ORGANIC_MANA_ID.equals(fluidId);
    }

    /**
     * Checks whether a fluid ID is burnable in the Mana Fluid Generator. Explicitly rejects {@code
     * avera:unstable_mana} and {@code avera:healing_hot_spring}.
     *
     * @param fluidId full fluid ID
     * @return {@code true} only for {@code avera:inorganic_mana} or {@code avera:organic_mana}
     */
    public static boolean isFuelFluid(String fluidId) {
        return isAcceptedInorganicFluid(fluidId) || isAcceptedOrganicFluid(fluidId);
    }

    /**
     * Advances the generator by one server tick.
     *
     * @param inorganicTankMb current volume of {@code avera:inorganic_mana} in mB
     * @param organicTankMb current volume of {@code avera:organic_mana} in mB
     * @param freeEuSpace remaining free space in the internal EU buffer
     * @return tick result specifying mode, fluid consumed, and exact EU emitted
     */
    public ManaGeneratorTickResult tick(int inorganicTankMb, int organicTankMb, int freeEuSpace) {
        if (freeEuSpace <= 0) {
            activeMode = ManaGeneratorMode.IDLE;
            return ManaGeneratorTickResult.idle();
        }

        int availInorg = Math.max(0, inorganicTankMb);
        int availOrg = Math.max(0, organicTankMb);

        int inorgPulled = 0;
        int orgPulled = 0;
        ManaGeneratorMode tickMode =
                pendingEu > 0
                        ? (pendingMode != ManaGeneratorMode.IDLE
                                ? pendingMode
                                : ManaGeneratorMode.ORGANIC_ENDURANCE)
                        : ManaGeneratorMode.IDLE;

        boolean needFuel =
                pendingEu == 0 || (pendingEu < tickMode.maxEuPerTick() && freeEuSpace > pendingEu);

        if (needFuel) {
            int totalOrgHalf = availOrg * 2 + organicHalfMbReserve;
            ManaGeneratorMode drawnMode = ManaGeneratorMode.IDLE;

            if (availInorg >= DUAL_INORGANIC_RATE_MB && totalOrgHalf >= 2) {
                inorgPulled = DUAL_INORGANIC_RATE_MB;
                orgPulled = consumeOrganicHalfUnits(2);
                pendingEu += DUAL_EU_PER_TICK;
                drawnMode = ManaGeneratorMode.DUAL_RESONANCE;
            } else if (availInorg >= 1 && totalOrgHalf >= 1) {
                inorgPulled = 1;
                orgPulled = consumeOrganicHalfUnits(1);
                pendingEu += DUAL_HALF_BATCH_EU;
                drawnMode = ManaGeneratorMode.DUAL_RESONANCE;
            } else if (availInorg >= 1) {
                inorgPulled = Math.min(INORGANIC_RATE_MB, availInorg);
                pendingEu += inorgPulled * INORGANIC_EU_PER_MB;
                drawnMode = ManaGeneratorMode.INORGANIC_BURST;
            } else if (totalOrgHalf >= 2) {
                orgPulled = consumeOrganicHalfUnits(2);
                pendingEu += ORGANIC_EU_PER_TICK;
                drawnMode = ManaGeneratorMode.ORGANIC_ENDURANCE;
            } else if (totalOrgHalf == 1) {
                orgPulled = consumeOrganicHalfUnits(1);
                pendingEu += ORGANIC_EU_PER_MB / 2;
                drawnMode = ManaGeneratorMode.ORGANIC_ENDURANCE;
            }

            if (drawnMode != ManaGeneratorMode.IDLE) {
                if (tickMode == ManaGeneratorMode.IDLE
                        || drawnMode.maxEuPerTick() > tickMode.maxEuPerTick()) {
                    tickMode = drawnMode;
                }
            }
        }

        if (pendingEu <= 0 || tickMode == ManaGeneratorMode.IDLE) {
            pendingMode = ManaGeneratorMode.IDLE;
            activeMode = ManaGeneratorMode.IDLE;
            return ManaGeneratorTickResult.idle();
        }

        int emit = Math.min(freeEuSpace, Math.min(pendingEu, tickMode.maxEuPerTick()));
        pendingEu -= emit;
        pendingMode = pendingEu > 0 ? tickMode : ManaGeneratorMode.IDLE;
        activeMode = tickMode;
        return new ManaGeneratorTickResult(tickMode, inorgPulled, orgPulled, emit);
    }

    private int consumeOrganicHalfUnits(int halfUnitsNeeded) {
        if (organicHalfMbReserve >= halfUnitsNeeded) {
            organicHalfMbReserve -= halfUnitsNeeded;
            return 0;
        }
        int remainingHalf = halfUnitsNeeded - organicHalfMbReserve;
        organicHalfMbReserve = 0;
        int wholeToPull = (remainingHalf + 1) / 2;
        organicHalfMbReserve = wholeToPull * 2 - remainingHalf;
        return wholeToPull;
    }

    public int getPendingEu() {
        return pendingEu;
    }

    public void setPendingEu(int pendingEu) {
        this.pendingEu = Math.max(0, pendingEu);
    }

    public int getOrganicHalfMbReserve() {
        return organicHalfMbReserve;
    }

    public void setOrganicHalfMbReserve(int organicHalfMbReserve) {
        this.organicHalfMbReserve = Math.max(0, Math.min(1, organicHalfMbReserve));
    }

    public ManaGeneratorMode getActiveMode() {
        return activeMode;
    }

    public void setActiveMode(ManaGeneratorMode activeMode) {
        this.activeMode = activeMode != null ? activeMode : ManaGeneratorMode.IDLE;
        if (this.pendingEu > 0 && this.pendingMode == ManaGeneratorMode.IDLE) {
            this.pendingMode = this.activeMode;
        }
    }

    public ManaGeneratorMode getPendingMode() {
        return pendingMode;
    }

    public void setPendingMode(ManaGeneratorMode pendingMode) {
        this.pendingMode = pendingMode != null ? pendingMode : ManaGeneratorMode.IDLE;
    }
}
