package com.advera.avera.platform;

import com.machinera.mhera.wrench.WrenchTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Third-party wrench compatibility helper recognizing {@code #c:tools/wrench}, {@code
 * #c:tools/wrenches}, and {@code #c:wrenches} across all Advera machines while deferring
 * Machinera's own wrenches to Machinera's native {@link WrenchTarget} handler.
 */
public final class AveraWrenchHelper {

    private AveraWrenchHelper() {}

    public static boolean isThirdPartyWrench(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String id = AveraPlatform.itemId(stack);
        if ("mhera:wrench".equals(id) || "mhera:electric_wrench".equals(id)) {
            return false;
        }
        return AveraPlatform.hasItemTag(stack, "c:tools/wrench")
                || AveraPlatform.hasItemTag(stack, "c:tools/wrenches")
                || AveraPlatform.hasItemTag(stack, "c:wrenches");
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
        if (!isThirdPartyWrench(stack)) {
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
                EquipmentSlot slot =
                        hand == InteractionHand.MAIN_HAND
                                ? EquipmentSlot.MAINHAND
                                : EquipmentSlot.OFFHAND;
                stack.hurtAndBreak(1, player, slot);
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
