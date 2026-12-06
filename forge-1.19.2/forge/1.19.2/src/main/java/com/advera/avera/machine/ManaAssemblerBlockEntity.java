package com.advera.avera.machine;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mana Assembler ({@code avera:mana_assembler}) BlockEntity (1 mold + 4 inputs + 1 output + 4
 * upgrades).
 */
public class ManaAssemblerBlockEntity extends AbstractManaFabricatorBlockEntity {

    public ManaAssemblerBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_ASSEMBLER_BE.get(), pos, state);
    }

    protected ManaAssemblerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, AveraConstants.MANA_ASSEMBLER_PATH, MoldCategory.ASSEMBLING, 4);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_assembler");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new ManaAssemblerMenu(id, playerInv, this, syncData);
    }
}
