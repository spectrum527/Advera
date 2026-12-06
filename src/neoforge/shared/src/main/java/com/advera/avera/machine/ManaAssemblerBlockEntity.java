package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.gui.ManaAssemblerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mana Assembler ({@code avera:mana_assembler}): MV multi-part precision fabricator (1 mold + 4
 * inputs).
 */
public class ManaAssemblerBlockEntity extends AbstractFabricatorBlockEntity {

    public ManaAssemblerBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_ASSEMBLER_BE.get(), pos, state);
    }

    protected ManaAssemblerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, AveraConstants.MANA_ASSEMBLER_PATH, 4);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_assembler");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ManaAssemblerMenu(containerId, inv, this);
    }
}
