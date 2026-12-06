package com.advera.avera.machine;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.gui.ManaCasterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mana Caster ({@code avera:mana_caster}): MV monolithic casting fabricator (1 mold + 3 inputs).
 */
public class ManaCasterBlockEntity extends AbstractFabricatorBlockEntity {

    public ManaCasterBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.MANA_CASTER_BE.get(), pos, state);
    }

    protected ManaCasterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, AveraConstants.MANA_CASTER_PATH, 3);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.mana_caster");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new ManaCasterMenu(containerId, inv, this);
    }
}
