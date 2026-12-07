package com.advera.avera.machine;

import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.logistics.FluidContents;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Deterministic fluid tank used inside Advera machines, supporting both fixed-fluid tanks and
 * dynamic filtered tanks (for extensible generator fuels, converters, fabricators, and executioner
 * outputs), paired with helpers to build single- or multi-tank {@link AveraFluidTankView}
 * capability adapters.
 */
public class SimpleManaTank {

    private final String fixedFluidId;
    private final String legacyFallbackFluidId;
    private final Predicate<String> filter;
    private final int capacity;
    private String storedFluidId;
    private int amount;

    /** Creates a fixed single-fluid tank accepting only {@code fixedFluidId}. */
    public SimpleManaTank(String fixedFluidId, int capacity) {
        this.fixedFluidId = fixedFluidId;
        this.legacyFallbackFluidId = fixedFluidId;
        this.filter = fixedFluidId::equals;
        this.capacity = Math.max(1, capacity);
        this.storedFluidId = "";
    }

    /**
     * Creates a dynamic filtered tank accepting any fluid satisfying {@code filter}, falling back
     * to {@code legacyFallbackFluidId} when loading legacy saves that lack a stored fluid ID tag.
     */
    protected SimpleManaTank(Predicate<String> filter, int capacity, String legacyFallbackFluidId) {
        this.fixedFluidId = null;
        this.legacyFallbackFluidId = legacyFallbackFluidId == null ? "" : legacyFallbackFluidId;
        this.filter = filter != null ? filter : id -> true;
        this.capacity = Math.max(1, capacity);
        this.storedFluidId = "";
    }

    /** Factory creating a dynamic filtered tank. */
    public static SimpleManaTank filtered(
            Predicate<String> filter, int capacity, String legacyFallbackFluidId) {
        return new SimpleManaTank(filter, capacity, legacyFallbackFluidId);
    }

    public boolean isDynamic() {
        return fixedFluidId == null;
    }

    public String expectedFluidId() {
        return fixedFluidId != null ? fixedFluidId : legacyFallbackFluidId;
    }

    public String fluidId() {
        if (amount <= 0) {
            return "";
        }
        return fixedFluidId != null ? fixedFluidId : (storedFluidId == null ? "" : storedFluidId);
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
        if (id == null || id.isEmpty()) {
            return false;
        }
        if (fixedFluidId != null) {
            return fixedFluidId.equals(id);
        }
        if (!filter.test(id)) {
            return false;
        }
        return amount <= 0 || id.equals(storedFluidId);
    }

    public int fill(String id, int incoming, boolean simulate) {
        if (!accepts(id) || incoming <= 0) {
            return 0;
        }
        int accepted = Math.min(incoming, freeSpace());
        if (!simulate && accepted > 0) {
            if (fixedFluidId == null && amount <= 0) {
                storedFluidId = id;
            }
            amount += accepted;
        }
        return accepted;
    }

    public int drain(String id, int requested, boolean simulate) {
        if (requested <= 0 || amount <= 0) {
            return 0;
        }
        String current = fluidId();
        if (id != null && !id.isEmpty() && !current.equals(id)) {
            return 0;
        }
        int drained = Math.min(requested, amount);
        if (!simulate && drained > 0) {
            amount -= drained;
            if (amount <= 0 && fixedFluidId == null) {
                storedFluidId = "";
            }
        }
        return drained;
    }

    public void setAmount(int value) {
        this.amount = Math.max(0, Math.min(capacity, value));
        if (this.amount <= 0) {
            if (fixedFluidId == null) {
                this.storedFluidId = "";
            }
        } else if (fixedFluidId == null
                && (this.storedFluidId == null || this.storedFluidId.isEmpty())) {
            this.storedFluidId = legacyFallbackFluidId;
        }
    }

    public void setFluid(String fluidId, int value) {
        int clamped = Math.max(0, Math.min(capacity, value));
        if (clamped <= 0) {
            this.amount = 0;
            if (fixedFluidId == null) {
                this.storedFluidId = "";
            }
            return;
        }
        if (fixedFluidId != null) {
            this.amount = clamped;
            return;
        }
        String id = (fluidId == null || fluidId.isBlank()) ? legacyFallbackFluidId : fluidId;
        this.storedFluidId = id;
        this.amount = id.isEmpty() ? 0 : clamped;
    }

    public void save(AveraDataWriter out, String key) {
        out.putInt(key, amount);
        if (fixedFluidId == null) {
            out.putString(key + "_id", amount > 0 ? fluidId() : "");
        }
    }

    public void load(AveraDataReader in, String key) {
        int loadedAmount = in.getInt(key, 0);
        if (fixedFluidId != null) {
            setAmount(loadedAmount);
        } else {
            String loadedId = in.getString(key + "_id", "");
            setFluid(loadedId, loadedAmount);
        }
    }

    public FluidContents toFluidContents() {
        String current = fluidId();
        return amount > 0 && !current.isEmpty()
                ? new FluidContents(AveraPlatform.fluidDisplayName(current), amount, capacity)
                : FluidContents.empty(capacity);
    }

    /** Returns total stored volume of {@code fluidId} across all supplied tanks. */
    public static int amountOf(String fluidId, SimpleManaTank... tanks) {
        if (fluidId == null || fluidId.isEmpty() || tanks == null) {
            return 0;
        }
        int total = 0;
        for (SimpleManaTank t : tanks) {
            if (t != null && fluidId.equals(t.fluidId())) {
                total += t.amount();
            }
        }
        return total;
    }

    /**
     * Fills {@code fluidId} into the best tank among {@code tanks}: prefers an existing tank
     * holding {@code fluidId}, then an empty tank whose legacy fallback matches {@code fluidId},
     * then the first empty tank that accepts {@code fluidId}.
     */
    public static int fillAcross(
            String fluidId, int incoming, boolean simulate, SimpleManaTank... tanks) {
        if (fluidId == null || fluidId.isEmpty() || incoming <= 0 || tanks == null) {
            return 0;
        }
        for (SimpleManaTank t : tanks) {
            if (t != null && t.amount() > 0 && fluidId.equals(t.fluidId())) {
                return t.fill(fluidId, incoming, simulate);
            }
        }
        for (SimpleManaTank t : tanks) {
            if (t != null
                    && t.amount() == 0
                    && fluidId.equals(t.expectedFluidId())
                    && t.accepts(fluidId)) {
                return t.fill(fluidId, incoming, simulate);
            }
        }
        for (SimpleManaTank t : tanks) {
            if (t != null && t.amount() == 0 && t.accepts(fluidId)) {
                return t.fill(fluidId, incoming, simulate);
            }
        }
        return 0;
    }

    /** Drains up to {@code requested} mB of {@code fluidId} across {@code tanks}. */
    public static int drainAcross(
            String fluidId, int requested, boolean simulate, SimpleManaTank... tanks) {
        if (fluidId == null || fluidId.isEmpty() || requested <= 0 || tanks == null) {
            return 0;
        }
        int remaining = requested;
        for (SimpleManaTank t : tanks) {
            if (t != null && fluidId.equals(t.fluidId())) {
                int drained = t.drain(fluidId, remaining, simulate);
                remaining -= drained;
                if (remaining <= 0) {
                    break;
                }
            }
        }
        return requested - remaining;
    }

    /**
     * Checks whether all {@code outputs} can simultaneously fit into {@code tanks} without loss.
     */
    public static boolean canFitAll(List<FluidAmount> outputs, SimpleManaTank... tanks) {
        if (outputs == null || outputs.isEmpty()) {
            return true;
        }
        if (tanks == null || tanks.length == 0) {
            return false;
        }
        String[] simIds = new String[tanks.length];
        int[] simAmts = new int[tanks.length];
        for (int i = 0; i < tanks.length; i++) {
            simIds[i] = tanks[i] == null ? "" : tanks[i].fluidId();
            simAmts[i] = tanks[i] == null ? 0 : tanks[i].amount();
        }
        for (FluidAmount out : outputs) {
            if (out == null || out.amountMb() <= 0) {
                continue;
            }
            int placed = -1;
            boolean foundExisting = false;
            for (int i = 0; i < tanks.length; i++) {
                if (tanks[i] != null && simAmts[i] > 0 && out.fluidId().equals(simIds[i])) {
                    foundExisting = true;
                    if (tanks[i].capacity() - simAmts[i] >= out.amountMb()) {
                        simAmts[i] += out.amountMb();
                        placed = i;
                    }
                    break;
                }
            }
            if (foundExisting && placed < 0) {
                return false;
            }
            if (placed < 0) {
                for (int i = 0; i < tanks.length; i++) {
                    if (tanks[i] != null
                            && simAmts[i] == 0
                            && out.fluidId().equals(tanks[i].expectedFluidId())
                            && tanks[i].accepts(out.fluidId())
                            && tanks[i].capacity() >= out.amountMb()) {
                        simIds[i] = out.fluidId();
                        simAmts[i] = out.amountMb();
                        placed = i;
                        break;
                    }
                }
            }
            if (placed < 0) {
                for (int i = 0; i < tanks.length; i++) {
                    if (tanks[i] != null
                            && simAmts[i] == 0
                            && tanks[i].accepts(out.fluidId())
                            && tanks[i].capacity() >= out.amountMb()) {
                        simIds[i] = out.fluidId();
                        simAmts[i] = out.amountMb();
                        placed = i;
                        break;
                    }
                }
            }
            if (placed < 0) {
                return false;
            }
        }
        return true;
    }

    /** Returns a map of stored {@code fluidId -> amountMb} across {@code tanks}. */
    public static Map<String, Integer> fluidMap(SimpleManaTank... tanks) {
        Map<String, Integer> map = new LinkedHashMap<>();
        if (tanks != null) {
            for (SimpleManaTank t : tanks) {
                if (t != null && t.amount() > 0 && !t.fluidId().isEmpty()) {
                    map.merge(t.fluidId(), t.amount(), Integer::sum);
                }
            }
        }
        return map;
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
                if (!allowInput || tank < 0 || tank >= tanks.length) {
                    return false;
                }
                if (!tanks[tank].accepts(fluidId)) {
                    return false;
                }
                // Avoid splitting the same fluid across two dynamic tanks.
                if (tanks[tank].isDynamic() && tanks[tank].amount() == 0) {
                    for (int i = 0; i < tanks.length; i++) {
                        if (i != tank
                                && tanks[i].amount() > 0
                                && fluidId.equals(tanks[i].fluidId())) {
                            return false;
                        }
                    }
                }
                return true;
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
                    if (!acceptsFluid(tank, fluidId)) {
                        return 0;
                    }
                    return tanks[tank].fill(fluidId, amount, simulate);
                }
                return fillAcross(fluidId, amount, simulate, tanks);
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
                    String fid =
                            snapshot.fluidIds() != null && i < snapshot.fluidIds().length
                                    ? snapshot.fluidIds()[i]
                                    : "";
                    tanks[i].setFluid(fid, snapshot.amounts()[i]);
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
