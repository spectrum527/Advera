package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterStatus;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.common.mana.SolarConverterEngine;
import com.advera.avera.gui.SolarManaConverterMenu;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.logistics.FluidContents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Solar Mana Converter ({@code avera:solar_mana_converter}): EU-free sunlight-driven mob material
 * converter with fixed 1.0x yield and dual 8,000 mB dynamic output tanks.
 */
public class SolarManaConverterBlockEntity extends AveraMachineBlockEntityBase {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_INORGANIC_CONTAINER = 1;
    public static final int SLOT_ORGANIC_CONTAINER = 2;
    public static final int INVENTORY_SIZE = 3;

    private static final int[] AUTOMATED_SLOTS = {SLOT_INPUT};

    private final SolarConverterEngine engine = new SolarConverterEngine();
    private final ConverterFluidRouting fluidRouting = new ConverterFluidRouting();
    private final SimpleManaTank inorganicTank =
            SimpleManaTank.filtered(
                    id -> true,
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                    AveraConstants.INORGANIC_MANA_ID);
    private final SimpleManaTank organicTank =
            SimpleManaTank.filtered(
                    id -> true,
                    AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY,
                    AveraConstants.ORGANIC_MANA_ID);

    private boolean lastHasSunlight;
    private boolean lastSkyVisible;
    private int lastTotalTicks = 200;

    public SolarManaConverterBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.SOLAR_MANA_CONVERTER_BE.get(), pos, state);
    }

    protected SolarManaConverterBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        changed |= fillSingleContainerSlot(SLOT_INORGANIC_CONTAINER, inorganicTank);
        changed |= fillSingleContainerSlot(SLOT_ORGANIC_CONTAINER, organicTank);

        boolean skyVisible =
                level.dimensionType().hasSkyLight() && level.canSeeSky(worldPosition.above());
        boolean hasSunlight = skyVisible && AveraPlatform.isDaytime(level) && !level.isRaining();
        lastSkyVisible = skyVisible;
        lastHasSunlight = hasSunlight;

        ItemStack inputStack = items.get(SLOT_INPUT);
        ConversionInput recipe = lookupConversion(inputStack);
        lastTotalTicks = recipe != null ? recipe.baseTicks() : 200;

        var result =
                engine.tick(
                        recipe,
                        inputStack.getCount(),
                        hasSunlight,
                        outputs -> SimpleManaTank.canFitAll(outputs, inorganicTank, organicTank));

        if (result.completed()) {
            for (FluidAmount fa : result.producedFluids()) {
                SimpleManaTank.fillAcross(
                        fa.fluidId(), fa.amountMb(), false, inorganicTank, organicTank);
            }
            inputStack.shrink(result.inputConsumed());
            if (result.remainderItemId() != null && !result.remainderItemId().isBlank()) {
                ItemStack rem = AveraPlatform.itemStack(result.remainderItemId(), 1);
                if (!rem.isEmpty()) {
                    if (inputStack.isEmpty()) {
                        items.set(SLOT_INPUT, rem);
                    } else {
                        Block.popResource(level, worldPosition.above(), rem);
                    }
                }
            }
            changed = true;
        } else if (result.status() == ConverterStatus.RUNNING) {
            changed = true;
        }

        syncLitState(level, state, result.status() == ConverterStatus.RUNNING);
        if (changed) {
            setChanged();
        }
    }

    public static ConversionInput lookupConversion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        var catalog = AveraExternalRecipes.catalog();
        String id = AveraPlatform.itemId(stack);
        var exact = catalog.findConversionByItem(id);
        if (exact.isPresent()) {
            return exact.get();
        }
        for (ConversionInput tagConv : catalog.tagManaConversions()) {
            if (AveraPlatform.hasItemTag(stack, tagConv.itemId())) {
                return tagConv;
            }
        }
        return null;
    }

    @Override
    public AveraFluidTankView fluidCapabilityTank(Direction side) {
        if (side == null) {
            return SimpleManaTank.viewOf(this::setChanged, false, true, inorganicTank, organicTank);
        }
        return switch (fluidRouting.mode(relativeFace(side))) {
            case BOTH ->
                    SimpleManaTank.viewOf(
                            this::setChanged, false, true, inorganicTank, organicTank);
            case INORGANIC -> SimpleManaTank.viewOf(this::setChanged, false, true, inorganicTank);
            case ORGANIC -> SimpleManaTank.viewOf(this::setChanged, false, true, organicTank);
            case NONE -> null;
        };
    }

    public ConverterFluidRouting fluidRouting() {
        return fluidRouting.copy();
    }

    public int packedFluidRouting() {
        return fluidRouting.pack();
    }

    public boolean cycleFaceFluidOutput(int relativeFace, int delta) {
        if (!fluidRouting.cycleMode(relativeFace, delta)) {
            return false;
        }
        notifyRoutingChanged();
        return true;
    }

    public boolean setFaceFluidOutput(int relativeFace, ConverterFluidRouting.OutputMode mode) {
        if (!fluidRouting.setMode(relativeFace, mode)) {
            return false;
        }
        notifyRoutingChanged();
        return true;
    }

    public boolean resetFluidRouting() {
        if (!fluidRouting.resetDefaults()) {
            return false;
        }
        notifyRoutingChanged();
        return true;
    }

    @Override
    public List<FluidContents> fluidContents() {
        return SimpleManaTank.contentsList(inorganicTank, organicTank);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? AUTOMATED_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_INPUT -> lookupConversion(stack) != null;
            case SLOT_INORGANIC_CONTAINER -> {
                String fid =
                        inorganicTank.amount() > 0
                                ? inorganicTank.fluidId()
                                : AveraConstants.INORGANIC_MANA_ID;
                yield AveraPlatform.isFillableContainer(stack, fid);
            }
            case SLOT_ORGANIC_CONTAINER -> {
                String fid =
                        organicTank.amount() > 0
                                ? organicTank.fluidId()
                                : AveraConstants.ORGANIC_MANA_ID;
                yield AveraPlatform.isFillableContainer(stack, fid);
            }
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_INPUT
                && MachineAccess.allowsInput(this, side)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.solar_mana_converter");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new SolarManaConverterMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        inorganicTank.save(out, "avera_inorg");
        organicTank.save(out, "avera_org");
        out.putInt("avera_progress", engine.getProgressTicks());
        out.putString(
                "avera_active_item",
                engine.getActiveItemId() == null ? "" : engine.getActiveItemId());
        out.putInt("avera_fluid_routing", fluidRouting.pack());
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        engine.setProgressTicks(in.getInt("avera_progress", 0));
        String active = in.getString("avera_active_item", "");
        engine.setActiveItemId(active.isEmpty() ? null : active);
        fluidRouting.unpack(in.getInt("avera_fluid_routing", ConverterFluidRouting.DEFAULT_PACKED));
    }

    public int inorganicMb() {
        return inorganicTank.amount();
    }

    public int organicMb() {
        return organicTank.amount();
    }

    public String tank0FluidId() {
        return inorganicTank.fluidId();
    }

    public String tank1FluidId() {
        return organicTank.fluidId();
    }

    public int progressTicks() {
        return engine.getProgressTicks();
    }

    public int totalTicks() {
        return Math.max(1, lastTotalTicks);
    }

    public int sunState() {
        if (!lastSkyVisible) return 2;
        return lastHasSunlight ? 1 : 0;
    }
}
