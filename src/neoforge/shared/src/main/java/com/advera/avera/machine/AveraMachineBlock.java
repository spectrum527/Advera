package com.advera.avera.machine;

import com.advera.avera.platform.AveraBlockBase;
import com.advera.avera.platform.AveraPlatform;
import com.advera.avera.platform.AveraPowerConnectable;
import com.machinera.mhera.wrench.WrenchTarget;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared block class for all 10 Advera machines: horizontal {@code facing}, {@code lit}, {@link
 * WrenchTarget}, optional EU cable connectivity ({@link AveraPowerConnectable}), and optional 12px
 * pedestal shape for {@code avera:mana_enchantment_upgrader}.
 */
public final class AveraMachineBlock extends AveraBlockBase
        implements EntityBlock, WrenchTarget, AveraPowerConnectable {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape PEDESTAL_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

    private final BlockEntityType.BlockEntitySupplier<? extends AveraMachineBlockEntityBase>
            factory;
    private final Supplier<? extends BlockEntityType<? extends AveraMachineBlockEntityBase>>
            typeSupplier;
    private final boolean electric;
    private final boolean pedestal;

    public AveraMachineBlock(
            BlockBehaviour.Properties properties,
            BlockEntityType.BlockEntitySupplier<? extends AveraMachineBlockEntityBase> factory,
            Supplier<? extends BlockEntityType<? extends AveraMachineBlockEntityBase>> typeSupplier,
            boolean electric,
            boolean pedestal) {
        super(properties);
        this.factory = factory;
        this.typeSupplier = typeSupplier;
        this.electric = electric;
        this.pedestal = pedestal;
        registerDefaultState(
                stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public static BlockBehaviour.Properties defaultProperties() {
        return BlockBehaviour.Properties.of()
                .strength(4.0F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    public static BlockBehaviour.Properties pedestalProperties() {
        return defaultProperties().noOcclusion();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LIT, false);
    }

    @Override
    protected VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return pedestal ? PEDESTAL_SHAPE : Shapes.block();
    }

    @Override
    public boolean averaAcceptsCable(BlockState state, Direction side) {
        return electric;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.create(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != typeSupplier.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof AveraMachineBlockEntityBase m) {
                m.serverTick(server, st);
            }
        };
    }

    @Override
    protected boolean onUseBlock(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            Direction hitFace) {
        if (!(level.getBlockEntity(pos) instanceof AveraMachineBlockEntityBase machine)) {
            return false;
        }
        // Try fluid bucket/cell direct exchange first (supports MachineAccessTarget on tank
        // machines)
        if (machine.exchangeHeldFluid(player, hand, hitFace)) {
            return true;
        }
        if (level.isClientSide()) {
            return true;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            AveraPlatform.openMenu(serverPlayer, machine, pos);
        }
        return true;
    }
}
