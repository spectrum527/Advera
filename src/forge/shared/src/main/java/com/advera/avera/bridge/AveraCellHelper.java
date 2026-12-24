package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellPlatform;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/**
 * Bridge helper connecting the Advera named universal fluid cells ({@code inorganic_mana_cell},
 * {@code organic_mana_cell}, {@code unstable_mana_cell}, {@code healing_hot_spring_cell}, {@code
 * radiant_copper_solution_cell}) with Machinera &gt;= 4.0.0's public {@link CellFamily} and {@link
 * CellPlatform} APIs (zero Mixins, zero private reflection).
 */
public final class AveraCellHelper {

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

    private AveraCellHelper() {}

    public static boolean isNamedCell(String itemId) {
        return itemId != null && CELL_TO_FLUID.containsKey(itemId);
    }

    public static String fluidForNamedCell(String cellItemId) {
        if (cellItemId == null) {
            return null;
        }
        String local = CELL_TO_FLUID.get(cellItemId);
        return local != null ? local : CellFamily.fluidForNamedCell(cellItemId);
    }

    public static String namedCellForFluid(String fluidId) {
        if (fluidId == null) {
            return null;
        }
        String local = FLUID_TO_CELL.get(fluidId);
        return local != null
                ? local
                : CellFamily.namedCellIdForFluid(CellFamily.UNIVERSAL, fluidId);
    }

    public static FluidStack readContents(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        CellFamily.Contents contents = CellPlatform.contents(stack);
        if (contents == null
                || contents.amount() <= 0
                || contents.id() == null
                || contents.id().isEmpty()) {
            return FluidStack.EMPTY;
        }
        return AveraBridgePlatform.fluidStack(contents.id(), contents.amount());
    }

    public static ItemStack withContents(ItemStack stack, FluidStack fluid) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (fluid == null || fluid.isEmpty()) {
            return CellPlatform.withContents(stack, "", 0);
        }
        return CellPlatform.withContents(
                stack, AveraBridgePlatform.fluidId(fluid), fluid.getAmount());
    }

    public static boolean cellAdmits(ItemStack cellStack, FluidStack fluid) {
        if (cellStack == null || cellStack.isEmpty() || fluid == null || fluid.isEmpty()) {
            return false;
        }
        return CellPlatform.admits(cellStack, AveraBridgePlatform.fluidId(fluid));
    }
}
