package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants;
import com.machinera.mhera.api.MachineraExtensionProvider;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.reactor.ReactorComponent;
import com.machinera.mhera.reactor.ReactorComponentRegistry;

/**
 * {@link MachineraExtensionProvider} SPI implementation discovered by Machinera &gt;= 3.0.0 via
 * {@code META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider}. Registers all four
 * Advera named fluid cells on {@link CellFamily#UNIVERSAL} before capability attachment so
 * Machinera automatically binds item fluid capabilities and universal cell retyping with zero
 * Mixins.
 */
public final class AveraMachineraExtension implements MachineraExtensionProvider {

    public AveraMachineraExtension() {}

    @Override
    public String id() {
        return AveraConstants.MOD_ID;
    }

    @Override
    public void register() {
        registerNamedCells();
        registerReactorComponents();
    }

    /** Idempotently registers all four Advera named fluid cells with {@link CellFamily}. */
    public static void registerNamedCells() {
        for (var fluid : AveraConstants.ALL_FLUIDS) {
            CellFamily.registerNamedCell(CellFamily.UNIVERSAL, fluid.cellId(), fluid.id());
        }
    }

    /**
     * Idempotently registers Advera's reactor components (including the 60k Mana Spring Coolant
     * Cell) with {@link ReactorComponentRegistry}.
     */
    public static void registerReactorComponents() {
        ReactorComponentRegistry.register(
                AveraConstants.MANA_COOLANT_CELL_60K_ID,
                ReactorComponent.coolantCell(AveraConstants.MANA_COOLANT_CELL_60K_HEAT_CAPACITY));
    }
}
