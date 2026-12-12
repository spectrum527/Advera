package com.advera.avera.common.mana;

import java.util.Arrays;

/**
 * Six-face relative fluid output routing configuration shared by the Solar Mana Converter ({@code
 * avera:solar_mana_converter}) and Thermal Mana Converter ({@code avera:thermal_mana_converter}).
 *
 * <p>Relative face indices align with Machinera's {@code MachineAccess}: {@code 0=UP}, {@code
 * 1=DOWN}, {@code 2=LEFT}, {@code 3=RIGHT}, {@code 4=FRONT}, {@code 5=BACK} (viewed from in front
 * of the machine). Each face stores a 2-bit {@link OutputMode} packed into a 12-bit integer ({@code
 * 0x000..0xFFF}), where {@code 0} means all six faces output both fluids for backwards
 * compatibility with existing saves.
 */
public final class ConverterFluidRouting {

    /** Number of machine-relative faces. */
    public static final int FACE_COUNT = 6;

    /** Relative face index for the top face. */
    public static final int FACE_UP = 0;

    /** Relative face index for the bottom face. */
    public static final int FACE_DOWN = 1;

    /** Relative face index for the left face (viewed from the front). */
    public static final int FACE_LEFT = 2;

    /** Relative face index for the right face (viewed from the front). */
    public static final int FACE_RIGHT = 3;

    /** Relative face index for the front face. */
    public static final int FACE_FRONT = 4;

    /** Relative face index for the back face. */
    public static final int FACE_BACK = 5;

    /** Bitmask covering all 12 serialized routing bits. */
    public static final int PACKED_MASK = 0x0FFF;

    /**
     * Packed value representing default configuration (all six faces set to {@link
     * OutputMode#BOTH}).
     */
    public static final int DEFAULT_PACKED = 0;

    /** Per-face fluid output filter encoded in 2 bits ({@code 0..3}). */
    public enum OutputMode {
        /** Exposes both Tank 0 (inorganic) and Tank 1 (organic). */
        BOTH,
        /** Exposes only Tank 0 (inorganic mana tank). */
        INORGANIC,
        /** Exposes only Tank 1 (organic mana tank). */
        ORGANIC,
        /** Disables fluid output on this face (item input and heat intake are unaffected). */
        NONE;

        private static final OutputMode[] VALUES = values();

        /**
         * Returns whether this mode allows extracting or pushing from {@code tankIndex} (0 or 1).
         */
        public boolean allowsTank(int tankIndex) {
            return switch (this) {
                case BOTH -> tankIndex == 0 || tankIndex == 1;
                case INORGANIC -> tankIndex == 0;
                case ORGANIC -> tankIndex == 1;
                case NONE -> false;
            };
        }

        /** Returns whether this mode exposes at least one fluid tank for output. */
        public boolean allowsAnyOutput() {
            return this != NONE;
        }

        /** Returns the mode obtained by cycling {@code delta} steps forward or backward. */
        public OutputMode step(int delta) {
            return VALUES[Math.floorMod(ordinal() + delta, VALUES.length)];
        }

        /** Decodes a 2-bit ordinal safely, falling back to {@link #BOTH} for out-of-range codes. */
        public static OutputMode fromCode(int code) {
            return code >= 0 && code < VALUES.length ? VALUES[code] : BOTH;
        }
    }

    private final OutputMode[] modes = new OutputMode[FACE_COUNT];

    /** Creates a new routing table with all six faces defaulting to {@link OutputMode#BOTH}. */
    public ConverterFluidRouting() {
        Arrays.fill(modes, OutputMode.BOTH);
    }

    /** Creates a routing table decoded from a 12-bit packed integer. */
    public static ConverterFluidRouting fromPacked(int packed) {
        ConverterFluidRouting routing = new ConverterFluidRouting();
        routing.unpack(packed);
        return routing;
    }

    /** Packs all six 2-bit face modes into a 12-bit integer ({@code 0..0x0FFF}). */
    public int pack() {
        int packed = 0;
        for (int face = 0; face < FACE_COUNT; face++) {
            OutputMode mode = modes[face] == null ? OutputMode.BOTH : modes[face];
            packed |= (mode.ordinal() & 0x3) << (face * 2);
        }
        return packed;
    }

    /** Loads all six face modes from a 12-bit packed integer, ignoring bits above bit 11. */
    public void unpack(int packed) {
        int masked = packed & PACKED_MASK;
        for (int face = 0; face < FACE_COUNT; face++) {
            int code = (masked >>> (face * 2)) & 0x3;
            modes[face] = OutputMode.fromCode(code);
        }
    }

    /**
     * Returns the configured {@link OutputMode} for {@code face}, or {@link OutputMode#NONE} if
     * invalid.
     */
    public OutputMode mode(int face) {
        return validFace(face) ? modes[face] : OutputMode.NONE;
    }

    /**
     * Sets the fluid output mode for {@code face}. Returns {@code true} if the routing state
     * changed.
     */
    public boolean setMode(int face, OutputMode mode) {
        if (!validFace(face)) {
            return false;
        }
        OutputMode next = mode == null ? OutputMode.BOTH : mode;
        if (modes[face] == next) {
            return false;
        }
        modes[face] = next;
        return true;
    }

    /**
     * Cycles the fluid output mode of {@code face} by {@code delta} steps. Returns {@code true} if
     * the routing state changed.
     */
    public boolean cycleMode(int face, int delta) {
        if (!validFace(face)) {
            return false;
        }
        OutputMode next = modes[face].step(delta);
        if (next == modes[face]) {
            return false;
        }
        modes[face] = next;
        return true;
    }

    /**
     * Resets all six faces to {@link OutputMode#BOTH}. Returns {@code true} if any face changed.
     */
    public boolean resetDefaults() {
        if (isDefault()) {
            return false;
        }
        Arrays.fill(modes, OutputMode.BOTH);
        return true;
    }

    /** Returns whether all six faces currently match {@link #DEFAULT_PACKED}. */
    public boolean isDefault() {
        return pack() == DEFAULT_PACKED;
    }

    /** Returns whether {@code face} allows outputting tank {@code tankIndex} (0 or 1). */
    public boolean allowsTank(int face, int tankIndex) {
        return validFace(face) && modes[face].allowsTank(tankIndex);
    }

    /** Returns whether {@code face} exposes any fluid output tank. */
    public boolean allowsAnyOutput(int face) {
        return validFace(face) && modes[face].allowsAnyOutput();
    }

    /** Returns an independent copy of this routing configuration. */
    public ConverterFluidRouting copy() {
        return fromPacked(pack());
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ConverterFluidRouting that)) {
            return false;
        }
        return Arrays.equals(modes, that.modes);
    }

    @Override
    public int hashCode() {
        return pack();
    }

    @Override
    public String toString() {
        return "ConverterFluidRouting{modes=" + Arrays.toString(modes) + "}";
    }

    private static boolean validFace(int face) {
        return face >= 0 && face < FACE_COUNT;
    }
}
