package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridge helper connecting all 4 Advera named universal fluid cells ({@code inorganic_mana_cell},
 * {@code organic_mana_cell}, {@code unstable_mana_cell}, {@code healing_hot_spring_cell}) with
 * Machinera's {@link CellItem} and {@link CellFamily}.
 */
public final class AveraCellHelper {

    private static final Logger LOG = LoggerFactory.getLogger(AveraCellHelper.class);

    private static final Map<String, String> CELL_TO_FLUID;
    private static final Map<String, String> FLUID_TO_CELL;

    static {
        Map<String, String> c2f = new LinkedHashMap<>();
        Map<String, String> f2c = new LinkedHashMap<>();
        for (FluidProperties props : AveraConstants.ALL_FLUIDS) {
            c2f.put(props.cellId(), props.id());
            f2c.put(props.id(), props.cellId());
        }
        CELL_TO_FLUID = Map.copyOf(c2f);
        FLUID_TO_CELL = Map.copyOf(f2c);
    }

    private static volatile MethodHandle contentsHandle;
    private static volatile MethodHandle withContentsHandle;
    private static volatile MethodHandle familyOfHandle;
    private static volatile MethodHandle familyAdmitsHandle;
    private static volatile boolean bound;
    private static volatile boolean failed;

    private AveraCellHelper() {}

    public static boolean isNamedCell(String itemId) {
        return itemId != null && CELL_TO_FLUID.containsKey(itemId);
    }

    public static String fluidForNamedCell(String cellItemId) {
        return cellItemId == null ? null : CELL_TO_FLUID.get(cellItemId);
    }

    public static String namedCellForFluid(String fluidId) {
        return fluidId == null ? null : FLUID_TO_CELL.get(fluidId);
    }

    public static FluidStack readContents(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        if (ensureBound()) {
            try {
                return (FluidStack) contentsHandle.invoke(stack);
            } catch (Throwable failure) {
                LOG.error("Failed to invoke Machinera CellItem.contents", failure);
            }
        }
        String fluidId = fluidForNamedCell(AveraBridgePlatform.itemId(stack));
        return fluidId == null
                ? FluidStack.EMPTY
                : AveraBridgePlatform.fluidStack(fluidId, CellFamily.CAPACITY);
    }

    public static ItemStack withContents(ItemStack stack, FluidStack fluid) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (ensureBound()) {
            try {
                return (ItemStack) withContentsHandle.invoke(stack, fluid);
            } catch (Throwable failure) {
                LOG.error("Failed to invoke Machinera CellItem.withContents", failure);
            }
        }
        return stack.copy();
    }

    public static boolean cellAdmits(ItemStack cellStack, FluidStack fluid) {
        if (cellStack == null || cellStack.isEmpty() || fluid == null || fluid.isEmpty()) {
            return false;
        }
        String itemId = AveraBridgePlatform.itemId(cellStack);
        String fluidId = AveraBridgePlatform.fluidId(fluid);
        if (ensureBound()) {
            try {
                CellFamily family = (CellFamily) familyOfHandle.invoke(itemId);
                return (boolean) familyAdmitsHandle.invoke(family, fluidId);
            } catch (Throwable failure) {
                LOG.error("Failed to invoke Machinera CellFamily admission check", failure);
            }
        }
        return true;
    }

    private static boolean ensureBound() {
        if (bound) {
            return true;
        }
        if (failed) {
            return false;
        }
        try {
            var base = MethodHandles.lookup();
            var cellLookup = MethodHandles.privateLookupIn(CellItem.class, base);
            contentsHandle =
                    cellLookup.findStatic(
                            CellItem.class,
                            "contents",
                            MethodType.methodType(FluidStack.class, ItemStack.class));
            withContentsHandle =
                    cellLookup.findStatic(
                            CellItem.class,
                            "withContents",
                            MethodType.methodType(
                                    ItemStack.class, ItemStack.class, FluidStack.class));
            var familyLookup = MethodHandles.privateLookupIn(CellFamily.class, base);
            familyOfHandle =
                    familyLookup.findStatic(
                            CellFamily.class,
                            "of",
                            MethodType.methodType(CellFamily.class, String.class));
            familyAdmitsHandle =
                    familyLookup.findVirtual(
                            CellFamily.class,
                            "admits",
                            MethodType.methodType(boolean.class, String.class));
            bound = true;
            return true;
        } catch (Throwable failure) {
            failed = true;
            LOG.error("Failed to bind Machinera CellItem/CellFamily handles", failure);
            return false;
        }
    }
}
