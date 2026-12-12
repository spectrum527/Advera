package com.advera.avera.gui;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.platform.AveraMenuBase;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Menu for {@code avera:solar_mana_converter} aligned with gui_coordinates.json. */
public final class SolarManaConverterMenu extends AveraMenuBase {

    private static final int DATA_COUNT = 9;
    private final BlockPos machinePos;
    private final Container container;
    private final ContainerData data;

    public SolarManaConverterMenu(
            int containerId, Inventory playerInv, SolarManaConverterBlockEntity be) {
        this(
                containerId,
                playerInv,
                be.getBlockPos(),
                be,
                new ContainerData() {
                    @Override
                    public int get(int i) {
                        return switch (i) {
                            case 0 -> be.inorganicMb();
                            case 1 -> be.organicMb();
                            case 2 -> be.progressTicks();
                            case 3 -> be.totalTicks();
                            case 4 -> be.sunState();
                            case 5 -> AveraPlatform.fluidRegistryId(be.tank0FluidId());
                            case 6 -> AveraPlatform.fluidRegistryId(be.tank1FluidId());
                            case 7 -> be.packedFluidRouting();
                            case 8 -> be.machineFacing().get3DDataValue();
                            default -> 0;
                        };
                    }

                    @Override
                    public void set(int i, int value) {}

                    @Override
                    public int getCount() {
                        return DATA_COUNT;
                    }
                });
    }

    public static SolarManaConverterMenu fromNetwork(
            int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        Container container =
                playerInv.player.level().getBlockEntity(pos)
                                instanceof SolarManaConverterBlockEntity be
                        ? be
                        : new SimpleContainer(SolarManaConverterBlockEntity.INVENTORY_SIZE);
        return new SolarManaConverterMenu(
                containerId, playerInv, pos, container, new SimpleContainerData(DATA_COUNT));
    }

    private SolarManaConverterMenu(
            int containerId,
            Inventory playerInv,
            BlockPos machinePos,
            Container container,
            ContainerData data) {
        super(AveraRegistries.SOLAR_MANA_CONVERTER_MENU.get(), containerId);
        this.machinePos = machinePos;
        this.container = container;
        this.data = data;

        // Exact coordinates from assets-gen/gui_coordinates.json
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 0, 12, 24));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 1, 98, 23));
        addSlot(new AveraGuiHelper.ValidatedSlot(container, 2, 98, 53));
        AveraGuiHelper.addPlayerInventorySlots(this::addSlot, playerInv, 8, 84, 8, 142);
        addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return AveraGuiHelper.quickMove(
                this,
                player,
                index,
                SolarManaConverterBlockEntity.INVENTORY_SIZE,
                (stack, range) -> moveItemStackTo(stack, range[0], range[1], range[2] == 1));
    }

    public BlockPos machinePos() {
        return machinePos;
    }

    public ConverterFluidRouting fluidRouting() {
        return ConverterFluidRouting.fromPacked(data.get(7));
    }

    public Direction facing() {
        int raw = data.get(8);
        return raw >= 2 && raw <= 5 ? Direction.from3DDataValue(raw) : Direction.NORTH;
    }

    public int inorganicMb() {
        return data.get(0);
    }

    public int organicMb() {
        return data.get(1);
    }

    public int progressTicks() {
        return data.get(2);
    }

    public int totalTicks() {
        return Math.max(1, data.get(3));
    }

    public int sunState() {
        return data.get(4);
    }

    public String tank0FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(5));
        return resolved.isEmpty() ? AveraConstants.INORGANIC_MANA_ID : resolved;
    }

    public String tank1FluidId() {
        String resolved = AveraPlatform.fluidIdByRegistryId(data.get(6));
        return resolved.isEmpty() ? AveraConstants.ORGANIC_MANA_ID : resolved;
    }
}
