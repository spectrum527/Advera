package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Material;
import net.minecraftforge.eventbus.api.IEventBus;

/** Forge 1.19.2 platform shim used by {@code src/forge/shared} sources. */
public final class AveraForgeCompat {

    public static final CreativeModeTab CREATIVE_TAB =
            new CreativeModeTab("avera.main") {
                @Override
                public ItemStack makeIcon() {
                    return new ItemStack(AveraRegistries.MANA_QUENCHER_ITEM.get());
                }
            };

    private AveraForgeCompat() {}

    /** Return the play connection to check for the optional generator display channel. */
    public static net.minecraft.network.Connection connection(
            net.minecraft.server.level.ServerPlayer player) {
        return player.connection.getConnection();
    }

    public static Level level(Entity entity) {
        return entity.level;
    }

    public static Item.Properties tabItemProperties() {
        return new Item.Properties().tab(CREATIVE_TAB);
    }

    public static void registerCreativeTab(IEventBus modBus) {
        // Forge 1.19.2 registers CreativeModeTab statically upon construction.
    }

    public static BlockBehaviour.Properties machineBlockProperties() {
        return BlockBehaviour.Properties.of(Material.METAL)
                .strength(3.5F, 8.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 7 : 0);
    }

    public static BlockBehaviour.Properties fluidBlockProperties(FluidProperties props) {
        return BlockBehaviour.Properties.of(Material.WATER)
                .noCollission()
                .strength(100.0F)
                .noLootTable()
                .lightLevel(s -> props.lightLevel());
    }

    public static ResourceKey<Registry<Item>> itemRegistryKey() {
        return Registry.ITEM_REGISTRY;
    }

    public static ResourceKey<Registry<EntityType<?>>> entityTypeRegistryKey() {
        return Registry.ENTITY_TYPE_REGISTRY;
    }

    public static ResourceKey<Registry<Enchantment>> enchantmentRegistryKey() {
        return Registry.ENCHANTMENT_REGISTRY;
    }

    public static int fluidNumericId(Fluid fluid) {
        return Registry.FLUID.getId(fluid);
    }

    public static Fluid fluidByNumericId(int numericId) {
        return Registry.FLUID.byId(numericId);
    }
}
