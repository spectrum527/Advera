package com.advera.avera.bridge;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.registry.AveraRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Forge 1.20.1 platform shim used by {@code src/forge/shared} sources. */
public final class AveraForgeCompat {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AveraConstants.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN_TAB =
            CREATIVE_TABS.register(
                    AveraConstants.CREATIVE_TAB_PATH,
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.avera.main"))
                                    .icon(
                                            () ->
                                                    new ItemStack(
                                                            AveraRegistries.MANA_QUENCHER_ITEM
                                                                    .get()))
                                    .displayItems(
                                            (params, out) -> {
                                                // 10 Machines
                                                out.accept(
                                                        AveraRegistries.SOLAR_MANA_CONVERTER_ITEM
                                                                .get());
                                                out.accept(
                                                        AveraRegistries.THERMAL_MANA_CONVERTER_ITEM
                                                                .get());
                                                out.accept(
                                                        AveraRegistries.MANA_FLUID_GENERATOR_ITEM
                                                                .get());
                                                out.accept(AveraRegistries.MOLD_PRESS_ITEM.get());
                                                out.accept(AveraRegistries.MANA_CASTER_ITEM.get());
                                                out.accept(
                                                        AveraRegistries.MANA_ASSEMBLER_ITEM.get());
                                                out.accept(
                                                        AveraRegistries
                                                                .HIGH_VOLTAGE_EXECUTIONER_ITEM
                                                                .get());
                                                out.accept(
                                                        AveraRegistries.MANA_QUENCHER_ITEM.get());
                                                out.accept(
                                                        AveraRegistries.MANA_BOMB_MAKER_ITEM.get());
                                                out.accept(
                                                        AveraRegistries
                                                                .MANA_ENCHANTMENT_UPGRADER_ITEM
                                                                .get());
                                                out.accept(
                                                        AveraRegistries.RADIANT_COPPER_SOLUTION_CELL
                                                                .get());
                                                com.advera.avera.gear.Gear.display(out::accept);
                                                // Named Cells
                                                out.accept(
                                                        AveraRegistries.INORGANIC_MANA_CELL.get());
                                                out.accept(AveraRegistries.ORGANIC_MANA_CELL.get());
                                                out.accept(
                                                        AveraRegistries.UNSTABLE_MANA_CELL.get());
                                                out.accept(
                                                        AveraRegistries.HEALING_HOT_SPRING_CELL
                                                                .get());
                                                out.accept(
                                                        AveraRegistries
                                                                .RADIANT_COPPER_SOLUTION_BUCKET
                                                                .get());
                                                // Buckets
                                                out.accept(
                                                        AveraRegistries.INORGANIC_MANA_BUCKET
                                                                .get());
                                                out.accept(
                                                        AveraRegistries.ORGANIC_MANA_BUCKET.get());
                                                out.accept(
                                                        AveraRegistries.UNSTABLE_MANA_BUCKET.get());
                                                out.accept(
                                                        AveraRegistries.HEALING_HOT_SPRING_BUCKET
                                                                .get());
                                                // Materials, Bombs, Reactor Cell & Molds
                                                out.accept(
                                                        AveraRegistries.DIVINE_CRYSTAL_DUST.get());
                                                out.accept(
                                                        AveraRegistries.ANTI_GRAVITY_SHARD.get());
                                                out.accept(
                                                        AveraRegistries.UNSTABLE_MANA_BOMB.get());
                                                out.accept(
                                                        AveraRegistries.HEALING_SPRING_BOMB.get());
                                                out.accept(
                                                        AveraRegistries.MANA_COOLANT_CELL_60K
                                                                .get());
                                                out.accept(AveraRegistries.CASTING_MOLD.get());
                                                out.accept(AveraRegistries.ASSEMBLY_MOLD.get());
                                                out.accept(
                                                        AveraRegistries.FRAGILE_CASTING_MOLD.get());
                                                out.accept(
                                                        AveraRegistries.FRAGILE_ASSEMBLY_MOLD
                                                                .get());
                                                // 11 BOSS Rematch Seals
                                                out.accept(AveraRegistries.TF_NAGA_SEAL.get());
                                                out.accept(AveraRegistries.TF_LICH_SEAL.get());
                                                out.accept(
                                                        AveraRegistries.TF_MINOSHROOM_SEAL.get());
                                                out.accept(AveraRegistries.TF_HYDRA_SEAL.get());
                                                out.accept(
                                                        AveraRegistries.TF_KNIGHT_PHANTOM_SEAL
                                                                .get());
                                                out.accept(AveraRegistries.TF_UR_GHAST_SEAL.get());
                                                out.accept(
                                                        AveraRegistries.TF_ALPHA_YETI_SEAL.get());
                                                out.accept(
                                                        AveraRegistries.TF_SNOW_QUEEN_SEAL.get());
                                                out.accept(
                                                        AveraRegistries.AETHER_SLIDER_SEAL.get());
                                                out.accept(
                                                        AveraRegistries.AETHER_VALKYRIE_QUEEN_SEAL
                                                                .get());
                                                out.accept(
                                                        AveraRegistries.AETHER_SUN_SPIRIT_SEAL
                                                                .get());
                                            })
                                    .build());

    private AveraForgeCompat() {}

    /** Return the play connection to check for the optional generator display channel. */
    public static net.minecraft.network.Connection connection(
            net.minecraft.server.level.ServerPlayer player) {
        return player.connection.connection;
    }

    public static Level level(Entity entity) {
        return entity.level();
    }

    public static Item.Properties tabItemProperties() {
        return new Item.Properties();
    }

    public static void registerCreativeTab(IEventBus modBus) {
        CREATIVE_TABS.register(modBus);
    }

    public static BlockBehaviour.Properties machineBlockProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5F, 8.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 7 : 0);
    }

    public static BlockBehaviour.Properties fluidBlockProperties(FluidProperties props) {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WATER)
                .replaceable()
                .noCollission()
                .strength(100.0F)
                .pushReaction(PushReaction.DESTROY)
                .noLootTable()
                .liquid()
                .lightLevel(s -> props.lightLevel());
    }

    public static ResourceKey<Registry<Item>> itemRegistryKey() {
        return Registries.ITEM;
    }

    public static ResourceKey<Registry<EntityType<?>>> entityTypeRegistryKey() {
        return Registries.ENTITY_TYPE;
    }

    public static ResourceKey<Registry<Enchantment>> enchantmentRegistryKey() {
        return Registries.ENCHANTMENT;
    }

    public static int fluidNumericId(Fluid fluid) {
        return BuiltInRegistries.FLUID.getId(fluid);
    }

    public static Fluid fluidByNumericId(int numericId) {
        return BuiltInRegistries.FLUID.byId(numericId);
    }
}
