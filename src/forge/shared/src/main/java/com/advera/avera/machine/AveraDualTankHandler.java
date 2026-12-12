package com.advera.avera.machine;

import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.common.mana.FluidAmount;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;

/**
 * Dual-tank {@link IFluidHandler} wrapper exposing Tank 0 and Tank 1 with configurable external
 * fill/drain permissions and duplicate-fluid prevention when tanks accept dynamic fluid filters.
 */
public class AveraDualTankHandler implements IFluidHandler {

    private final FluidTank firstTank;
    private final FluidTank secondTank;
    private final boolean allowFill;
    private final boolean allowDrain;

    public AveraDualTankHandler(
            FluidTank firstTank, FluidTank secondTank, boolean allowFill, boolean allowDrain) {
        this.firstTank = firstTank;
        this.secondTank = secondTank;
        this.allowFill = allowFill;
        this.allowDrain = allowDrain;
    }

    @Override
    public int getTanks() {
        return 2;
    }

    @Override
    public @NotNull FluidStack getFluidInTank(int tank) {
        return tank == 0 ? firstTank.getFluid() : secondTank.getFluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return tank == 0 ? firstTank.getCapacity() : secondTank.getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
        return tank == 0 ? firstTank.isFluidValid(stack) : secondTank.isFluidValid(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (!allowFill || resource == null || resource.isEmpty()) {
            return 0;
        }
        return fillAcross(firstTank, secondTank, resource, action);
    }

    @Override
    public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
        if (!allowDrain || resource == null || resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        if (!firstTank.isEmpty() && firstTank.getFluid().isFluidEqual(resource)) {
            return firstTank.drain(resource, action);
        }
        if (!secondTank.isEmpty() && secondTank.getFluid().isFluidEqual(resource)) {
            return secondTank.drain(resource, action);
        }
        return FluidStack.EMPTY;
    }

    @Override
    public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
        if (!allowDrain || maxDrain <= 0) {
            return FluidStack.EMPTY;
        }
        if (!firstTank.isEmpty()) {
            return firstTank.drain(maxDrain, action);
        }
        if (!secondTank.isEmpty()) {
            return secondTank.drain(maxDrain, action);
        }
        return FluidStack.EMPTY;
    }

    /**
     * Fills a {@link FluidStack} across a pair of tanks, routing to whichever tank already holds
     * the same fluid (preventing duplicate fluids across both tanks), or into the first empty tank
     * accepting the fluid.
     */
    public static int fillAcross(
            FluidTank first, FluidTank second, FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) {
            return 0;
        }
        if (!first.isEmpty() && first.getFluid().isFluidEqual(resource)) {
            return first.fill(resource, action);
        }
        if (!second.isEmpty() && second.getFluid().isFluidEqual(resource)) {
            return second.fill(resource, action);
        }
        boolean preferSecond =
                com.advera.avera.common.AveraConstants.ORGANIC_MANA_ID.equals(
                        AveraBridgePlatform.fluidId(resource));
        FluidTank primary = preferSecond ? second : first;
        FluidTank fallback = preferSecond ? first : second;
        if (primary.isEmpty() && primary.isFluidValid(resource)) {
            return primary.fill(resource, action);
        }
        if (fallback.isEmpty() && fallback.isFluidValid(resource)) {
            return fallback.fill(resource, action);
        }
        return 0;
    }

    /** Fills a fluid specified by registry ID and amount across a pair of tanks. */
    public static int fillAcross(
            FluidTank first, FluidTank second, String fluidId, int amountMb, FluidAction action) {
        if (fluidId == null || fluidId.isBlank() || amountMb <= 0) {
            return 0;
        }
        Fluid fluid = AveraBridgePlatform.findFluid(fluidId);
        if (fluid == Fluids.EMPTY) {
            return 0;
        }
        return fillAcross(first, second, new FluidStack(fluid, amountMb), action);
    }

    /** Drains up to {@code amountMb} of {@code fluidId} from whichever tank holds it. */
    public static int drainAcross(
            FluidTank first, FluidTank second, String fluidId, int amountMb, FluidAction action) {
        if (fluidId == null || fluidId.isBlank() || amountMb <= 0) {
            return 0;
        }
        int drained = 0;
        if (fluidId.equals(AveraBridgePlatform.fluidId(first.getFluid()))) {
            drained += first.drain(amountMb, action).getAmount();
        }
        if (drained < amountMb && fluidId.equals(AveraBridgePlatform.fluidId(second.getFluid()))) {
            drained += second.drain(amountMb - drained, action).getAmount();
        }
        return drained;
    }

    /** Returns the combined millibuckets of {@code fluidId} stored across both tanks. */
    public static int amountOf(FluidTank first, FluidTank second, String fluidId) {
        if (fluidId == null || fluidId.isBlank()) {
            return 0;
        }
        int total = 0;
        if (fluidId.equals(AveraBridgePlatform.fluidId(first.getFluid()))) {
            total += first.getFluidAmount();
        }
        if (fluidId.equals(AveraBridgePlatform.fluidId(second.getFluid()))) {
            total += second.getFluidAmount();
        }
        return total;
    }

    /**
     * Checks whether all listed fluid outputs can simultaneously fit into the two tanks without
     * losing fluid.
     */
    public static boolean canFitAll(FluidTank first, FluidTank second, List<FluidAmount> outputs) {
        if (outputs == null || outputs.isEmpty()) {
            return true;
        }
        Map<String, Integer> needed = new LinkedHashMap<>();
        for (FluidAmount fa : outputs) {
            if (fa != null && fa.amountMb() > 0) {
                needed.merge(fa.fluidId(), fa.amountMb(), Integer::sum);
            }
        }
        if (needed.isEmpty()) {
            return true;
        }
        String f0 = AveraBridgePlatform.fluidId(first.getFluid());
        int a0 = first.getFluidAmount();
        int c0 = first.getCapacity();
        String f1 = AveraBridgePlatform.fluidId(second.getFluid());
        int a1 = second.getFluidAmount();
        int c1 = second.getCapacity();

        for (Map.Entry<String, Integer> entry : needed.entrySet()) {
            String id = entry.getKey();
            int amt = entry.getValue();
            Fluid fluid = AveraBridgePlatform.findFluid(id);
            if (fluid == Fluids.EMPTY) {
                return false;
            }
            FluidStack probe = new FluidStack(fluid, amt);
            if (id.equals(f0)) {
                if (a0 + amt > c0) {
                    return false;
                }
                a0 += amt;
            } else if (id.equals(f1)) {
                if (a1 + amt > c1) {
                    return false;
                }
                a1 += amt;
            } else {
                boolean preferSecond =
                        com.advera.avera.common.AveraConstants.ORGANIC_MANA_ID.equals(id);
                if (preferSecond) {
                    if (f1.isEmpty() && second.isFluidValid(probe) && amt <= c1) {
                        f1 = id;
                        a1 = amt;
                    } else if (f0.isEmpty() && first.isFluidValid(probe) && amt <= c0) {
                        f0 = id;
                        a0 = amt;
                    } else {
                        return false;
                    }
                } else {
                    if (f0.isEmpty() && first.isFluidValid(probe) && amt <= c0) {
                        f0 = id;
                        a0 = amt;
                    } else if (f1.isEmpty() && second.isFluidValid(probe) && amt <= c1) {
                        f1 = id;
                        a1 = amt;
                    } else {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Wraps a single {@link IFluidHandler} to allow external filling while rejecting external
     * draining, matching NeoForge's input-only tank capability contract.
     */
    public static IFluidHandler inputOnly(IFluidHandler delegate) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return delegate.getTanks();
            }

            @Override
            public @NotNull FluidStack getFluidInTank(int tank) {
                return delegate.getFluidInTank(tank);
            }

            @Override
            public int getTankCapacity(int tank) {
                return delegate.getTankCapacity(tank);
            }

            @Override
            public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
                return delegate.isFluidValid(tank, stack);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return delegate.fill(resource, action);
            }

            @Override
            public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
                return FluidStack.EMPTY;
            }

            @Override
            public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
                return FluidStack.EMPTY;
            }
        };
    }

    /**
     * Wraps a single {@link IFluidHandler} to allow external draining while rejecting external
     * filling, matching NeoForge's output-only tank capability contract.
     */
    public static IFluidHandler outputOnly(IFluidHandler delegate) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return delegate.getTanks();
            }

            @Override
            public @NotNull FluidStack getFluidInTank(int tank) {
                return delegate.getFluidInTank(tank);
            }

            @Override
            public int getTankCapacity(int tank) {
                return delegate.getTankCapacity(tank);
            }

            @Override
            public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
                return false;
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return 0;
            }

            @Override
            public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
                return delegate.drain(resource, action);
            }

            @Override
            public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
                return delegate.drain(maxDrain, action);
            }
        };
    }
}
