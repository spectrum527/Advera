package com.advera.avera.machine;

import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.logistics.FluidContents;
import java.util.List;
import java.util.function.Predicate;

/**
 * Simple deterministic single-fluid tank used inside Advera machines, paired with helpers to build
 * single- or dual-tank {@link AveraFluidTankView} capability adapters.
 */
public final class SimpleManaTank {

    private final String fixedFluidId;
    private final Predicate<String> filter;
    private final int capacity;
    private int amount;

    public SimpleManaTank(String fixedFluidId, int capacity) {
        this.fixedFluidId = fixedFluidId;
        this.filter = fixedFluidId::equals;
        this.capacity = Math.max(1, capacity);
    }

    public String expectedFluidId() {
        return fixedFluidId;
    }

    public String fluidId() {
        return amount > 0 ? fixedFluidId : "";
    }

    public int amount() {
        return amount;
    }

    public int capacity() {
        return capacity;
    }

    public int freeSpace() {
        return Math.max(0, capacity - amount);
    }

    public boolean accepts(String id) {
        return id != null && filter.test(id);
    }

    public int fill(String id, int incoming, boolean simulate) {
        if (!accepts(id) || incoming <= 0) {
            return 0;
        }
        int accepted = Math.min(incoming, freeSpace());
        if (!simulate && accepted > 0) {
            amount += accepted;
        }
        return accepted;
    }

    public int drain(String id, int requested, boolean simulate) {
        if (requested <= 0 || amount <= 0) {
            return 0;
        }
        if (id != null && !id.isEmpty() && !fixedFluidId.equals(id)) {
            return 0;
        }
        int drained = Math.min(requested, amount);
        if (!simulate && drained > 0) {
            amount -= drained;
        }
        return drained;
    }

    public void setAmount(int value) {
        this.amount = Math.max(0, Math.min(capacity, value));
    }

    public void save(AveraDataWriter out, String key) {
        out.putInt(key, amount);
    }

    public void load(AveraDataReader in, String key) {
        setAmount(in.getInt(key, 0));
    }

    public FluidContents toFluidContents() {
        return amount > 0
                ? new FluidContents(AveraPlatform.fluidDisplayName(fixedFluidId), amount, capacity)
                : FluidContents.empty(capacity);
    }

    public static AveraFluidTankView viewOf(
            Runnable markChanged,
            boolean allowInput,
            boolean allowOutput,
            SimpleManaTank... tanks) {
        return new AveraFluidTankView() {
            @Override
            public int tankCount() {
                return tanks.length;
            }

            @Override
            public String fluidId(int tank) {
                return tank >= 0 && tank < tanks.length ? tanks[tank].fluidId() : "";
            }

            @Override
            public int fluidAmount(int tank) {
                return tank >= 0 && tank < tanks.length ? tanks[tank].amount() : 0;
            }

            @Override
            public int tankCapacity(int tank) {
                return tank >= 0 && tank < tanks.length ? tanks[tank].capacity() : 0;
            }

            @Override
            public boolean acceptsFluid(int tank, String fluidId) {
                return allowInput
                        && tank >= 0
                        && tank < tanks.length
                        && tanks[tank].accepts(fluidId);
            }

            @Override
            public boolean allowsInput() {
                return allowInput;
            }

            @Override
            public boolean allowsOutput() {
                return allowOutput;
            }

            @Override
            public int fillFluid(int tank, String fluidId, int amount, boolean simulate) {
                if (!allowInput || amount <= 0) {
                    return 0;
                }
                if (tank >= 0 && tank < tanks.length) {
                    return tanks[tank].fill(fluidId, amount, simulate);
                }
                for (SimpleManaTank t : tanks) {
                    int filled = t.fill(fluidId, amount, simulate);
                    if (filled > 0) {
                        return filled;
                    }
                }
                return 0;
            }

            @Override
            public int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate) {
                if (!allowOutput || maxDrain <= 0) {
                    return 0;
                }
                if (tank >= 0 && tank < tanks.length) {
                    return tanks[tank].drain(fluidId, maxDrain, simulate);
                }
                for (SimpleManaTank t : tanks) {
                    int drained = t.drain(fluidId, maxDrain, simulate);
                    if (drained > 0) {
                        return drained;
                    }
                }
                return 0;
            }

            @Override
            public void restoreSnapshot(Snapshot snapshot) {
                int n = Math.min(tanks.length, snapshot.amounts().length);
                for (int i = 0; i < n; i++) {
                    tanks[i].setAmount(snapshot.amounts()[i]);
                }
            }

            @Override
            public void markChanged() {
                markChanged.run();
            }
        };
    }

    public static List<FluidContents> contentsList(SimpleManaTank... tanks) {
        var list = new java.util.ArrayList<FluidContents>(tanks.length);
        for (SimpleManaTank t : tanks) {
            list.add(t.toFluidContents());
        }
        return list;
    }
}
