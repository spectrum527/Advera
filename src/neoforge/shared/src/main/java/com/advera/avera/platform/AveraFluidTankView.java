package com.advera.avera.platform;

/** Version-independent multi-tank fluid capability view for Advera machines. */
public interface AveraFluidTankView {

    int tankCount();

    String fluidId(int tank);

    int fluidAmount(int tank);

    int tankCapacity(int tank);

    boolean acceptsFluid(int tank, String fluidId);

    boolean allowsInput();

    boolean allowsOutput();

    int fillFluid(int tank, String fluidId, int amount, boolean simulate);

    int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate);

    default String defaultDrainFluidId() {
        for (int i = 0; i < tankCount(); i++) {
            if (fluidAmount(i) > 0 && !fluidId(i).isEmpty()) {
                return fluidId(i);
            }
        }
        return "";
    }

    default Snapshot captureSnapshot() {
        int n = tankCount();
        String[] ids = new String[n];
        int[] amts = new int[n];
        for (int i = 0; i < n; i++) {
            ids[i] = fluidId(i);
            amts[i] = fluidAmount(i);
        }
        return new Snapshot(ids, amts);
    }

    void restoreSnapshot(Snapshot snapshot);

    void markChanged();

    record Snapshot(String[] fluidIds, int[] amounts) {}
}
