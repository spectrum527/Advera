package com.advera.avera.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Platform-agnostic telemetry contract implemented by Advera machines (and optionally by addon
 * machines) to supply Jade, WTHIT, and The One Probe tooltips without centralized {@code
 * instanceof} dispatch chains.
 */
public interface AveraTelemetryProvider {

    /**
     * Snapshot of a single fluid tank exposed in telemetry.
     *
     * @param fluidId full fluid registry ID (empty if tank is empty)
     * @param displayName pre-resolved localized fluid display name (empty if tank is empty or
     *     client should resolve from {@code fluidId})
     * @param amountMb current volume in millibuckets
     * @param capacityMb tank capacity in millibuckets
     */
    record TankSnapshot(String fluidId, String displayName, int amountMb, int capacityMb) {
        public TankSnapshot {
            fluidId = fluidId == null ? "" : fluidId;
            displayName = displayName == null ? "" : displayName;
            amountMb = Math.max(0, amountMb);
            capacityMb = Math.max(0, capacityMb);
        }
    }

    /**
     * One localized status line shown in machine tooltips (mode, active fuel, quench target, etc.).
     *
     * @param translationKey i18n translation key
     * @param args optional formatting arguments
     * @param argsAreTranslationKeys when {@code true}, each entry in {@code args} is resolved as a
     *     translatable component before formatting
     */
    record StatusLine(String translationKey, List<String> args, boolean argsAreTranslationKeys) {
        public StatusLine {
            Objects.requireNonNull(translationKey, "translationKey");
            args = args == null ? List.of() : List.copyOf(args);
        }

        public StatusLine(String translationKey, String... args) {
            this(translationKey, args == null ? List.of() : List.of(args), false);
        }
    }

    /** Immutable structured telemetry snapshot collected from a machine. */
    record TelemetryData(
            boolean hasEnergy,
            long storedEu,
            long capacityEu,
            boolean hasHeat,
            int heatBuffer,
            int maxHeatBuffer,
            List<TankSnapshot> tanks,
            List<StatusLine> statusLines) {

        public TelemetryData {
            tanks = tanks == null ? List.of() : List.copyOf(tanks);
            statusLines = statusLines == null ? List.of() : List.copyOf(statusLines);
        }
    }

    /** Mutable collector passed into {@link #collectAveraTelemetry(Collector)}. */
    final class Collector {
        private boolean hasEnergy;
        private long storedEu;
        private long capacityEu;
        private boolean hasHeat;
        private int heatBuffer;
        private int maxHeatBuffer;
        private final List<TankSnapshot> tanks = new ArrayList<>();
        private final List<StatusLine> statusLines = new ArrayList<>();

        public Collector energy(long storedEu, long capacityEu) {
            if (capacityEu > 0) {
                this.hasEnergy = true;
                this.storedEu = Math.max(0L, storedEu);
                this.capacityEu = capacityEu;
            }
            return this;
        }

        public Collector heat(int heatBuffer, int maxHeatBuffer) {
            if (maxHeatBuffer > 0) {
                this.hasHeat = true;
                this.heatBuffer = Math.max(0, heatBuffer);
                this.maxHeatBuffer = maxHeatBuffer;
            }
            return this;
        }

        public Collector tank(String fluidId, String displayName, int amountMb, int capacityMb) {
            if (capacityMb > 0) {
                this.tanks.add(new TankSnapshot(fluidId, displayName, amountMb, capacityMb));
            }
            return this;
        }

        public Collector statusLine(String translationKey, String... args) {
            if (translationKey != null && !translationKey.isBlank()) {
                this.statusLines.add(new StatusLine(translationKey, args));
            }
            return this;
        }

        public Collector statusLineWithTranslatedArgs(
                String translationKey, String... argTranslationKeys) {
            if (translationKey != null && !translationKey.isBlank()) {
                this.statusLines.add(
                        new StatusLine(
                                translationKey,
                                argTranslationKeys == null
                                        ? List.of()
                                        : List.of(argTranslationKeys),
                                true));
            }
            return this;
        }

        public TelemetryData build() {
            return new TelemetryData(
                    hasEnergy,
                    storedEu,
                    capacityEu,
                    hasHeat,
                    heatBuffer,
                    maxHeatBuffer,
                    tanks,
                    statusLines);
        }
    }

    /**
     * Populates {@code collector} with this machine's current energy, heat, fluid tanks, and status
     * lines.
     */
    void collectAveraTelemetry(Collector collector);

    /** Convenience helper returning a built {@link TelemetryData} snapshot. */
    default TelemetryData snapshotAveraTelemetry() {
        Collector collector = new Collector();
        collectAveraTelemetry(collector);
        return collector.build();
    }
}
