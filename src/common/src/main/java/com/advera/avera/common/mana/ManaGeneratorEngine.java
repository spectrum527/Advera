package com.advera.avera.common.mana;

import com.advera.avera.common.AveraConstants;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Java state machine for the Mana Fluid Generator ({@code avera:mana_fluid_generator}).
 *
 * <p>Operates at HV ({@value #VOLTAGE} EU/pkt, {@value #DEFAULT_EU_BUFFER} EU buffer, {@value
 * #TANK_CAPACITY_MB} mB per tank). Supports built-in inorganic/organic/dual-resonance combustion
 * with exact integer fractional accounting ({@code pendingEu} and {@code organicHalfMbReserve}) as
 * well as any data-driven or programmatically registered {@link ManaGeneratorFuel} in {@link
 * ManaFuelRegistry}.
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

    /**
     * Generalized tick outcome for {@link #tickFluids}, supporting arbitrary registered single- and
     * dual-fluid fuels alongside legacy {@link ManaGeneratorMode}.
     *
     * @param activeFuel active fuel recipe for this tick (nullable when idle)
     * @param mode legacy mode projection
     * @param consumedFluids fluids drained on this tick
     * @param euGenerated EU generated and ready to insert into the internal buffer
     */
    public record FuelTickResult(
            ManaGeneratorFuel activeFuel,
            ManaGeneratorMode mode,
            List<FluidAmount> consumedFluids,
            int euGenerated) {

        public FuelTickResult {
            mode = mode == null ? ManaGeneratorMode.IDLE : mode;
            consumedFluids = consumedFluids == null ? List.of() : List.copyOf(consumedFluids);
        }

        public static FuelTickResult idle() {
            return new FuelTickResult(null, ManaGeneratorMode.IDLE, List.of(), 0);
        }

        public int consumedAmountOf(String fluidId) {
            if (fluidId == null || consumedFluids.isEmpty()) {
                return 0;
            }
            int total = 0;
            for (FluidAmount fa : consumedFluids) {
                if (fluidId.equals(fa.fluidId())) {
                    total += fa.amountMb();
                }
            }
            return total;
        }
    }

    private int pendingEu;
    private int organicHalfMbReserve;
    private ManaGeneratorMode pendingMode = ManaGeneratorMode.IDLE;
    private ManaGeneratorMode activeMode = ManaGeneratorMode.IDLE;
    private String pendingFuelId = "";
    private int pendingFuelMaxEuPerTick;
    private String activeFuelId = "";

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
     * Checks whether a fluid ID is burnable in the Mana Fluid Generator according to {@link
     * ManaFuelRegistry}. With built-in defaults, accepts only {@code avera:inorganic_mana} and
     * {@code avera:organic_mana} and rejects {@code avera:unstable_mana} and {@code
     * avera:healing_hot_spring}.
     *
     * @param fluidId full fluid ID
     * @return {@code true} if referenced by at least one registered fuel recipe
     */
    public static boolean isFuelFluid(String fluidId) {
        return ManaFuelRegistry.isRegisteredFuelFluid(fluidId);
    }

    /**
     * Advances the generator by one server tick using the built-in inorganic/organic dual-tank
     * state machine.
     *
     * @param inorganicTankMb current volume of {@code avera:inorganic_mana} in mB
     * @param organicTankMb current volume of {@code avera:organic_mana} in mB
     * @param freeEuSpace remaining free space in the internal EU buffer
     * @return tick result specifying mode, fluid consumed, and exact EU emitted
     */
    public ManaGeneratorTickResult tick(int inorganicTankMb, int organicTankMb, int freeEuSpace) {
        if (freeEuSpace <= 0) {
            activeMode = ManaGeneratorMode.IDLE;
            activeFuelId = "";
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
            pendingFuelId = "";
            pendingFuelMaxEuPerTick = 0;
            activeMode = ManaGeneratorMode.IDLE;
            activeFuelId = "";
            return ManaGeneratorTickResult.idle();
        }

        int emit = Math.min(freeEuSpace, Math.min(pendingEu, tickMode.maxEuPerTick()));
        pendingEu -= emit;
        String resolvedId = builtInFuelIdFor(tickMode);
        pendingMode = pendingEu > 0 ? tickMode : ManaGeneratorMode.IDLE;
        pendingFuelId = pendingEu > 0 ? resolvedId : "";
        pendingFuelMaxEuPerTick = pendingEu > 0 ? tickMode.maxEuPerTick() : 0;
        activeMode = tickMode;
        activeFuelId = resolvedId;
        return new ManaGeneratorTickResult(tickMode, inorgPulled, orgPulled, emit);
    }

    /**
     * Generalized tick accepting up to two dynamic fluid tanks and consulting {@link
     * ManaFuelRegistry}.
     */
    public FuelTickResult tickFluids(
            String tank0FluidId, int tank0Mb, String tank1FluidId, int tank1Mb, int freeEuSpace) {
        Map<String, Integer> available = new LinkedHashMap<>();
        if (tank0FluidId != null && !tank0FluidId.isBlank() && tank0Mb > 0) {
            available.merge(tank0FluidId, tank0Mb, Integer::sum);
        }
        if (tank1FluidId != null && !tank1FluidId.isBlank() && tank1Mb > 0) {
            available.merge(tank1FluidId, tank1Mb, Integer::sum);
        }
        return tickFluids(available, freeEuSpace, ManaFuelRegistry.all());
    }

    /**
     * Generalized tick operating against an arbitrary fluid availability map and ordered fuel list.
     *
     * <p>When only unmodified built-in inorganic/organic mana fuels are active and eligible,
     * delegates to the exact integer fractional-ledger path ({@link #tick(int, int, int)}) so
     * partial-millibucket resonance conservation remains 100% identical.
     */
    public FuelTickResult tickFluids(
            Map<String, Integer> availableFluids,
            int freeEuSpace,
            List<ManaGeneratorFuel> registeredFuels) {
        if (freeEuSpace <= 0) {
            activeMode = ManaGeneratorMode.IDLE;
            activeFuelId = "";
            return FuelTickResult.idle();
        }

        if (canDelegateToBuiltInLedger(availableFluids, registeredFuels)) {
            int inorg =
                    availableFluids == null
                            ? 0
                            : availableFluids.getOrDefault(AveraConstants.INORGANIC_MANA_ID, 0);
            int org =
                    availableFluids == null
                            ? 0
                            : availableFluids.getOrDefault(AveraConstants.ORGANIC_MANA_ID, 0);
            ManaGeneratorTickResult legacy = tick(inorg, org, freeEuSpace);
            if (legacy.mode() == ManaGeneratorMode.IDLE && legacy.euGenerated() <= 0) {
                return FuelTickResult.idle();
            }
            List<FluidAmount> consumed = new java.util.ArrayList<>(2);
            if (legacy.inorganicConsumedMb() > 0) {
                consumed.add(
                        new FluidAmount(
                                AveraConstants.INORGANIC_MANA_ID, legacy.inorganicConsumedMb()));
            }
            if (legacy.organicConsumedMb() > 0) {
                consumed.add(
                        new FluidAmount(
                                AveraConstants.ORGANIC_MANA_ID, legacy.organicConsumedMb()));
            }
            ManaGeneratorFuel matchedFuel =
                    ManaFuelRegistry.findById(builtInFuelIdFor(legacy.mode())).orElse(null);
            return new FuelTickResult(matchedFuel, legacy.mode(), consumed, legacy.euGenerated());
        }

        ManaGeneratorFuel tickFuel =
                pendingEu > 0 && pendingFuelId != null && !pendingFuelId.isBlank()
                        ? findFuelInList(pendingFuelId, registeredFuels).orElse(null)
                        : null;
        int tickMaxEu =
                tickFuel != null
                        ? tickFuel.euPerTick()
                        : (pendingEu > 0
                                ? Math.max(
                                        1,
                                        pendingFuelMaxEuPerTick > 0
                                                ? pendingFuelMaxEuPerTick
                                                : pendingMode.maxEuPerTick())
                                : 0);

        boolean needFuel =
                pendingEu == 0
                        || (tickMaxEu > 0 && pendingEu < tickMaxEu && freeEuSpace > pendingEu);

        List<FluidAmount> consumed = List.of();
        if (needFuel) {
            Optional<ManaGeneratorFuel> maybeFuel =
                    ManaFuelRegistry.findBestMatch(availableFluids, registeredFuels);
            if (maybeFuel.isPresent()) {
                ManaGeneratorFuel drawn = maybeFuel.get();
                pendingEu += drawn.euPerTick();
                if (drawn.isDualFluid()) {
                    consumed =
                            List.of(
                                    new FluidAmount(drawn.fluidA(), drawn.rateA()),
                                    new FluidAmount(drawn.fluidB(), drawn.rateB()));
                } else {
                    consumed = List.of(new FluidAmount(drawn.fluidA(), drawn.rateA()));
                }
                if (tickFuel == null || drawn.euPerTick() >= tickMaxEu) {
                    tickFuel = drawn;
                    tickMaxEu = drawn.euPerTick();
                }
            }
        }

        if (pendingEu <= 0 || tickMaxEu <= 0) {
            pendingMode = ManaGeneratorMode.IDLE;
            pendingFuelId = "";
            pendingFuelMaxEuPerTick = 0;
            activeMode = ManaGeneratorMode.IDLE;
            activeFuelId = "";
            return FuelTickResult.idle();
        }

        int emit = Math.min(freeEuSpace, Math.min(pendingEu, tickMaxEu));
        pendingEu -= emit;
        ManaGeneratorMode mode =
                tickFuel != null
                        ? tickFuel.toLegacyMode()
                        : (pendingMode != ManaGeneratorMode.IDLE
                                ? pendingMode
                                : ManaGeneratorMode.INORGANIC_BURST);
        String resolvedFuelId = tickFuel != null ? tickFuel.id() : pendingFuelId;
        pendingMode = pendingEu > 0 ? mode : ManaGeneratorMode.IDLE;
        pendingFuelId = pendingEu > 0 ? resolvedFuelId : "";
        pendingFuelMaxEuPerTick = pendingEu > 0 ? tickMaxEu : 0;
        activeMode = mode;
        activeFuelId = resolvedFuelId != null ? resolvedFuelId : "";
        return new FuelTickResult(tickFuel, mode, consumed, emit);
    }

    private boolean canDelegateToBuiltInLedger(
            Map<String, Integer> availableFluids, List<ManaGeneratorFuel> registeredFuels) {
        if (pendingEu > 0
                && pendingFuelId != null
                && !pendingFuelId.isBlank()
                && !isBuiltInFuelId(pendingFuelId)) {
            return false;
        }
        if (registeredFuels != null) {
            // If any non-standard fuel matches available fluids or overrides a built-in ID with
            // custom parameters, use the generalized path.
            for (ManaGeneratorFuel fuel : registeredFuels) {
                if (fuel == null) {
                    continue;
                }
                if (isBuiltInFuelId(fuel.id()) && !fuel.isBuiltInStandardManaFuel()) {
                    return false;
                }
            }
            Optional<ManaGeneratorFuel> best =
                    ManaFuelRegistry.findBestMatch(availableFluids, registeredFuels);
            if (best.isPresent() && !best.get().isBuiltInStandardManaFuel()) {
                return false;
            }
        }
        if (availableFluids != null) {
            for (Map.Entry<String, Integer> entry : availableFluids.entrySet()) {
                if (entry.getValue() != null && entry.getValue() > 0) {
                    String fid = entry.getKey();
                    if (!AveraConstants.INORGANIC_MANA_ID.equals(fid)
                            && !AveraConstants.ORGANIC_MANA_ID.equals(fid)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static Optional<ManaGeneratorFuel> findFuelInList(
            String fuelId, List<ManaGeneratorFuel> fuels) {
        if (fuels != null) {
            for (ManaGeneratorFuel fuel : fuels) {
                if (fuel != null && fuelId.equals(fuel.id())) {
                    return Optional.of(fuel);
                }
            }
        }
        return ManaFuelRegistry.findById(fuelId);
    }

    private static boolean isBuiltInFuelId(String fuelId) {
        return ManaFuelRegistry.DUAL_RESONANCE_ID.equals(fuelId)
                || ManaFuelRegistry.INORGANIC_BURST_ID.equals(fuelId)
                || ManaFuelRegistry.ORGANIC_ENDURANCE_ID.equals(fuelId);
    }

    private static String builtInFuelIdFor(ManaGeneratorMode mode) {
        if (mode == null) {
            return "";
        }
        return switch (mode) {
            case DUAL_RESONANCE -> ManaFuelRegistry.DUAL_RESONANCE_ID;
            case INORGANIC_BURST -> ManaFuelRegistry.INORGANIC_BURST_ID;
            case ORGANIC_ENDURANCE -> ManaFuelRegistry.ORGANIC_ENDURANCE_ID;
            case IDLE -> "";
        };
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

    public String getActiveFuelId() {
        return activeFuelId;
    }

    public void setActiveFuelId(String activeFuelId) {
        this.activeFuelId = activeFuelId == null ? "" : activeFuelId;
    }

    public String getPendingFuelId() {
        return pendingFuelId;
    }

    public void setPendingFuelId(String pendingFuelId) {
        this.pendingFuelId = pendingFuelId == null ? "" : pendingFuelId;
    }

    public int getPendingFuelMaxEuPerTick() {
        return pendingFuelMaxEuPerTick;
    }

    public void setPendingFuelMaxEuPerTick(int pendingFuelMaxEuPerTick) {
        this.pendingFuelMaxEuPerTick = Math.max(0, pendingFuelMaxEuPerTick);
    }
}
