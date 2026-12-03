package com.advera.avera.bridge;

import com.machinera.mhera.wrench.WrenchTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Third-party wrench compatibility recognizing {@code #forge:tools/wrench}, {@code
 * #forge:tools/wrenches}, and {@code #forge:wrenches} on Advera blocks while deferring Machinera's
 * own wrenches to {@link WrenchTarget}.
 */
public final class AveraWrenchHelper {

    private AveraWrenchHelper() {}

    public static boolean isThirdPartyWrench(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String id = AveraBridgePlatform.itemId(stack);
        if ("mhera:wrench".equals(id) || "mhera:electric_wrench".equals(id)) {
            return false;
        }
        return AveraBridgePlatform.hasItemTag(stack, "forge:tools/wrench")
                || AveraBridgePlatform.hasItemTag(stack, "forge:tools/wrenches")
                || AveraBridgePlatform.hasItemTag(stack, "forge:wrenches");
    }

    public static boolean isAveraWrenchTarget(Block block) {
        return block instanceof WrenchTarget
                && block.getClass().getName().startsWith("com.advera.avera.");
    }

    public static boolean tryHandleThirdPartyWrench(
            Block block,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            Direction hitFace) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isThirdPartyWrench(stack) || !isAveraWrenchTarget(block)) {
            return false;
        }
        if (block instanceof WrenchTarget target) {
            if (!target.wrenchable(state) || !target.wrenchPermits(level, pos, player)) {
                return false;
            }
        }
        if (!(level instanceof ServerLevel server)) {
            return true;
        }
        if (player.isShiftKeyDown()) {
            Block.popResource(server, pos, new ItemStack(block));
            server.playSound(
                    null,
                    pos,
                    state.getSoundType().getBreakSound(),
                    SoundSource.BLOCKS,
                    0.8F,
                    1.0F);
            server.removeBlock(pos, false);
            if (!player.isCreative() && stack.isDamageableItem()) {
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            }
            return true;
        }
        BlockState rotated = rotateForWrench(state, hitFace);
        if (!rotated.equals(state)) {
            server.setBlock(pos, rotated, Block.UPDATE_ALL);
            server.playSound(
                    null,
                    pos,
                    state.getSoundType().getPlaceSound(),
                    SoundSource.BLOCKS,
                    0.6F,
                    1.2F);
        }
        return true;
    }

    private static BlockState rotateForWrench(BlockState state, Direction hitFace) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction current = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if (hitFace != null && hitFace.getAxis().isHorizontal() && hitFace != current) {
                return state.setValue(BlockStateProperties.HORIZONTAL_FACING, hitFace);
            }
            return state.rotate(Rotation.CLOCKWISE_90);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction current = state.getValue(BlockStateProperties.FACING);
            Direction next =
                    (hitFace != null && hitFace != current) ? hitFace : current.getOpposite();
            return state.setValue(BlockStateProperties.FACING, next);
        }
        return state;
    }
}
