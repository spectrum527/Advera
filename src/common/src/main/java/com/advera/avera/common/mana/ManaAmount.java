package com.advera.avera.common.mana;

/**
 * Immutable pair of Inorganic Mana and Organic Mana fluid volumes in millibuckets.
 *
 * @param inorganicMb volume of {@code avera:inorganic_mana} in mB (non-negative)
 * @param organicMb volume of {@code avera:organic_mana} in mB (non-negative)
 */
public record ManaAmount(int inorganicMb, int organicMb) {

    public static final ManaAmount ZERO = new ManaAmount(0, 0);

    public ManaAmount {
        if (inorganicMb < 0 || organicMb < 0) {
            throw new IllegalArgumentException(
                    "Mana amounts must be non-negative: inorganic="
                            + inorganicMb
                            + ", organic="
                            + organicMb);
        }
    }

    /**
     * Creates a pure inorganic mana amount.
     *
     * @param mb millibuckets of inorganic mana
     * @return mana amount
     */
    public static ManaAmount ofInorganic(int mb) {
        return new ManaAmount(mb, 0);
    }

    /**
     * Creates a pure organic mana amount.
     *
     * @param mb millibuckets of organic mana
     * @return mana amount
     */
    public static ManaAmount ofOrganic(int mb) {
        return new ManaAmount(0, mb);
    }

    /**
     * Splits a total volume using {@code floor(V / 2)} inorganic and {@code ceil(V / 2)} organic.
     *
     * @param totalMb total millibuckets (non-negative)
     * @return split mana amount whose sum equals {@code totalMb}
     */
    public static ManaAmount splitHalf(int totalMb) {
        if (totalMb < 0) {
            throw new IllegalArgumentException("totalMb must be non-negative: " + totalMb);
        }
        int inorganic = totalMb / 2;
        int organic = totalMb - inorganic;
        return new ManaAmount(inorganic, organic);
    }

    /**
     * Adds another mana amount component-wise.
     *
     * @param other other amount
     * @return sum of both amounts
     */
    public ManaAmount add(ManaAmount other) {
        return new ManaAmount(
                this.inorganicMb + other.inorganicMb, this.organicMb + other.organicMb);
    }

    /**
     * Scales both channels by {@code multiplier} using {@link Math#round(double)}.
     *
     * @param multiplier non-negative scaling factor
     * @return scaled mana amount
     */
    public ManaAmount scale(double multiplier) {
        if (multiplier < 0.0 || Double.isNaN(multiplier) || Double.isInfinite(multiplier)) {
            throw new IllegalArgumentException("multiplier must be finite and >= 0: " + multiplier);
        }
        int scaledInorganic = (int) Math.round(this.inorganicMb * multiplier);
        int scaledOrganic = (int) Math.round(this.organicMb * multiplier);
        return new ManaAmount(scaledInorganic, scaledOrganic);
    }

    /**
     * Returns whether both channels are zero.
     *
     * @return {@code true} if empty
     */
    public boolean isEmpty() {
        return inorganicMb == 0 && organicMb == 0;
    }

    /**
     * Returns the combined volume across both channels.
     *
     * @return {@code inorganicMb + organicMb}
     */
    public int totalMb() {
        return inorganicMb + organicMb;
    }

    /**
     * Classifies this amount into {@link ManaKind}.
     *
     * @return kind of mana present
     */
    public ManaKind kind() {
        if (inorganicMb > 0 && organicMb == 0) {
            return ManaKind.INORGANIC;
        }
        if (organicMb > 0 && inorganicMb == 0) {
            return ManaKind.ORGANIC;
        }
        return ManaKind.MIXED;
    }

    /**
     * Checks whether both channels fit inside the remaining tank free space without loss.
     *
     * @param inorganicFreeMb free space in inorganic tank
     * @param organicFreeMb free space in organic tank
     * @return {@code true} if both channels fit completely
     */
    public boolean fitsInto(int inorganicFreeMb, int organicFreeMb) {
        return this.inorganicMb <= inorganicFreeMb && this.organicMb <= organicFreeMb;
    }
}
