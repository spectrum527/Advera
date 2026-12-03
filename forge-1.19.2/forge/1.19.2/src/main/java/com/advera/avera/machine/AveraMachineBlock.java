package com.advera.avera.machine;

import com.advera.avera.bridge.AveraPowerConnectable;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.wrench.WrenchTarget;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/**
 * Unified horizontal-facing, {@code lit}-supporting Advera machine block implementing {@link
 * WrenchTarget} and {@link AveraPowerConnectable}. Supports custom {@link VoxelShape} (e.g. the
 * 12px pedestal {@code mana_enchantment_upgrader}).
 */
public final class AveraMachineBlock<T extends AveraBaseMachineBlockEntity> extends Block
        implements EntityBlock, WrenchTarget, AveraPowerConnectable {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public static final VoxelShape PEDESTAL_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

    private final Supplier<BlockEntityType<T>> blockEntityType;
    private final BiFunction<BlockPos, BlockState, T> factory;
    private final boolean acceptsEuCable;
    private final VoxelShape customShape;

    public AveraMachineBlock(
            Supplier<BlockEntityType<T>> blockEntityType,
            BiFunction<BlockPos, BlockState, T> factory,
            boolean acceptsEuCable,
            @Nullable VoxelShape customShape) {
        super(
                Properties.of(Material.METAL)
                        .strength(3.5F, 8.0F)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops()
                        .lightLevel(s -> s.getValue(LIT) ? 7 : 0));
        this.blockEntityType = blockEntityType;
        this.factory = factory;
        this.acceptsEuCable = acceptsEuCable;
        this.customShape = customShape;
        registerDefaultState(
                stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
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
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return customShape != null ? customShape : Shapes.block();
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return customShape != null;
    }

    @Override
    public boolean averaAcceptsCable(BlockState state, Direction side) {
        return acceptsEuCable;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.apply(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends BlockEntity> BlockEntityTicker<E> getTicker(
            Level level, BlockState state, BlockEntityType<E> type) {
        if (level.isClientSide || type != blockEntityType.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ((AveraBaseMachineBlockEntity) be).serverTick();
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MachineAccessTarget accessTarget
                && accessTarget.exchangeHeldFluid(player, hand, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer
                && be instanceof MenuProvider provider) {
            NetworkHooks.openScreen(serverPlayer, provider, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(
            BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof AveraBaseMachineBlockEntity machine) {
                machine.dropAllInventory(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
