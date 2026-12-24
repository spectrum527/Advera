package com.advera.avera;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.fluid.AveraFluids;
import com.advera.avera.gui.HighVoltageExecutionerMenu;
import com.advera.avera.gui.ManaAssemblerMenu;
import com.advera.avera.gui.ManaBombMakerMenu;
import com.advera.avera.gui.ManaCasterMenu;
import com.advera.avera.gui.ManaEnchantmentUpgraderMenu;
import com.advera.avera.gui.ManaFluidGeneratorMenu;
import com.advera.avera.gui.ManaQuencherMenu;
import com.advera.avera.gui.MoldPressMenu;
import com.advera.avera.gui.SolarManaConverterMenu;
import com.advera.avera.gui.ThermalManaConverterMenu;
import com.advera.avera.item.BossSealItem;
import com.advera.avera.item.HealingSpringBombEntity;
import com.advera.avera.item.HealingSpringBombItem;
import com.advera.avera.item.ManaCoolantCellItem;
import com.advera.avera.item.MoldBlueprintComponent;
import com.advera.avera.item.MoldItem;
import com.advera.avera.item.UnstableManaBombEntity;
import com.advera.avera.item.UnstableManaBombItem;
import com.advera.avera.machine.AveraMachineBlock;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaAssemblerBlockEntity;
import com.advera.avera.machine.ManaBombMakerBlockEntity;
import com.advera.avera.machine.ManaCasterBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.MoldPressBlockEntity;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Central NeoForge registry definitions for all Advera blocks, items, BEs, menus, entities, and
 * components.
 */
public final class AveraRegistries {

    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(AveraConstants.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(AveraConstants.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AveraConstants.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, AveraConstants.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, AveraConstants.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AveraConstants.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AveraConstants.MOD_ID);

    // ---- Data Component: avera:mold_blueprint ----
    public static final DeferredHolder<
                    DataComponentType<?>, DataComponentType<MoldBlueprintComponent>>
            MOLD_BLUEPRINT =
                    DATA_COMPONENTS.register(
                            AveraConstants.MOLD_BLUEPRINT_COMPONENT_PATH,
                            () ->
                                    DataComponentType.<MoldBlueprintComponent>builder()
                                            .persistent(MoldBlueprintComponent.CODEC)
                                            .networkSynchronized(
                                                    MoldBlueprintComponent.STREAM_CODEC)
                                            .build());

    // ---- 10 Machine Blocks + BlockItems ----
    public static final DeferredBlock<AveraMachineBlock> SOLAR_MANA_CONVERTER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    SolarManaConverterBlockEntity::new,
                                    () -> AveraRegistries.SOLAR_MANA_CONVERTER_BE.get(),
                                    false,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> SOLAR_MANA_CONVERTER_ITEM =
            ITEMS.registerSimpleBlockItem(SOLAR_MANA_CONVERTER);

    public static final DeferredBlock<AveraMachineBlock> THERMAL_MANA_CONVERTER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ThermalManaConverterBlockEntity::new,
                                    () -> AveraRegistries.THERMAL_MANA_CONVERTER_BE.get(),
                                    false,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> THERMAL_MANA_CONVERTER_ITEM =
            ITEMS.registerSimpleBlockItem(THERMAL_MANA_CONVERTER);

    public static final DeferredBlock<AveraMachineBlock> MANA_FLUID_GENERATOR =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MANA_FLUID_GENERATOR_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ManaFluidGeneratorBlockEntity::new,
                                    () -> AveraRegistries.MANA_FLUID_GENERATOR_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> MANA_FLUID_GENERATOR_ITEM =
            ITEMS.registerSimpleBlockItem(MANA_FLUID_GENERATOR);

    public static final DeferredBlock<AveraMachineBlock> MOLD_PRESS =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MOLD_PRESS_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    MoldPressBlockEntity::new,
                                    () -> AveraRegistries.MOLD_PRESS_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> MOLD_PRESS_ITEM =
            ITEMS.registerSimpleBlockItem(MOLD_PRESS);

    public static final DeferredBlock<AveraMachineBlock> MANA_CASTER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MANA_CASTER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ManaCasterBlockEntity::new,
                                    () -> AveraRegistries.MANA_CASTER_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> MANA_CASTER_ITEM =
            ITEMS.registerSimpleBlockItem(MANA_CASTER);

    public static final DeferredBlock<AveraMachineBlock> MANA_ASSEMBLER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MANA_ASSEMBLER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ManaAssemblerBlockEntity::new,
                                    () -> AveraRegistries.MANA_ASSEMBLER_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> MANA_ASSEMBLER_ITEM =
            ITEMS.registerSimpleBlockItem(MANA_ASSEMBLER);

    public static final DeferredBlock<AveraMachineBlock> HIGH_VOLTAGE_EXECUTIONER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    HighVoltageExecutionerBlockEntity::new,
                                    () -> AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> HIGH_VOLTAGE_EXECUTIONER_ITEM =
            ITEMS.registerSimpleBlockItem(HIGH_VOLTAGE_EXECUTIONER);

    public static final DeferredBlock<AveraMachineBlock> MANA_QUENCHER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MANA_QUENCHER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ManaQuencherBlockEntity::new,
                                    () -> AveraRegistries.MANA_QUENCHER_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> MANA_QUENCHER_ITEM =
            ITEMS.registerSimpleBlockItem(MANA_QUENCHER);

    public static final DeferredBlock<AveraMachineBlock> MANA_BOMB_MAKER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MANA_BOMB_MAKER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ManaBombMakerBlockEntity::new,
                                    () -> AveraRegistries.MANA_BOMB_MAKER_BE.get(),
                                    true,
                                    false),
                    AveraMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> MANA_BOMB_MAKER_ITEM =
            ITEMS.registerSimpleBlockItem(MANA_BOMB_MAKER);

    public static final DeferredBlock<AveraMachineBlock> MANA_ENCHANTMENT_UPGRADER =
            AveraPlatform.registerBlock(
                    BLOCKS,
                    AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                    props ->
                            new AveraMachineBlock(
                                    props,
                                    ManaEnchantmentUpgraderBlockEntity::new,
                                    () -> AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BE.get(),
                                    true,
                                    true),
                    AveraMachineBlock::pedestalProperties);
    public static final DeferredItem<BlockItem> MANA_ENCHANTMENT_UPGRADER_ITEM =
            ITEMS.registerSimpleBlockItem(MANA_ENCHANTMENT_UPGRADER);

    // ---- 10 BlockEntityTypes ----
    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<SolarManaConverterBlockEntity>>
            SOLAR_MANA_CONVERTER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            SolarManaConverterBlockEntity::new,
                                            SOLAR_MANA_CONVERTER.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<ThermalManaConverterBlockEntity>>
            THERMAL_MANA_CONVERTER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ThermalManaConverterBlockEntity::new,
                                            THERMAL_MANA_CONVERTER.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<ManaFluidGeneratorBlockEntity>>
            MANA_FLUID_GENERATOR_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_FLUID_GENERATOR_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ManaFluidGeneratorBlockEntity::new,
                                            MANA_FLUID_GENERATOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MoldPressBlockEntity>>
            MOLD_PRESS_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MOLD_PRESS_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            MoldPressBlockEntity::new, MOLD_PRESS.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ManaCasterBlockEntity>>
            MANA_CASTER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_CASTER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ManaCasterBlockEntity::new, MANA_CASTER.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<ManaAssemblerBlockEntity>>
            MANA_ASSEMBLER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_ASSEMBLER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ManaAssemblerBlockEntity::new, MANA_ASSEMBLER.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<HighVoltageExecutionerBlockEntity>>
            HIGH_VOLTAGE_EXECUTIONER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            HighVoltageExecutionerBlockEntity::new,
                                            HIGH_VOLTAGE_EXECUTIONER.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ManaQuencherBlockEntity>>
            MANA_QUENCHER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_QUENCHER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ManaQuencherBlockEntity::new, MANA_QUENCHER.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<ManaBombMakerBlockEntity>>
            MANA_BOMB_MAKER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_BOMB_MAKER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ManaBombMakerBlockEntity::new, MANA_BOMB_MAKER.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<ManaEnchantmentUpgraderBlockEntity>>
            MANA_ENCHANTMENT_UPGRADER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                            () ->
                                    AveraPlatform.blockEntityType(
                                            ManaEnchantmentUpgraderBlockEntity::new,
                                            MANA_ENCHANTMENT_UPGRADER.get()));

    // ---- 10 MenuTypes ----
    public static final DeferredHolder<MenuType<?>, MenuType<SolarManaConverterMenu>>
            SOLAR_MANA_CONVERTER_MENU =
                    registerMenu(
                            AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                            SolarManaConverterMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ThermalManaConverterMenu>>
            THERMAL_MANA_CONVERTER_MENU =
                    registerMenu(
                            AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                            ThermalManaConverterMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ManaFluidGeneratorMenu>>
            MANA_FLUID_GENERATOR_MENU =
                    registerMenu(
                            AveraConstants.MANA_FLUID_GENERATOR_PATH,
                            ManaFluidGeneratorMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<MoldPressMenu>> MOLD_PRESS_MENU =
            registerMenu(AveraConstants.MOLD_PRESS_PATH, MoldPressMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ManaCasterMenu>> MANA_CASTER_MENU =
            registerMenu(AveraConstants.MANA_CASTER_PATH, ManaCasterMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ManaAssemblerMenu>>
            MANA_ASSEMBLER_MENU =
                    registerMenu(
                            AveraConstants.MANA_ASSEMBLER_PATH, ManaAssemblerMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<HighVoltageExecutionerMenu>>
            HIGH_VOLTAGE_EXECUTIONER_MENU =
                    registerMenu(
                            AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                            HighVoltageExecutionerMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ManaQuencherMenu>> MANA_QUENCHER_MENU =
            registerMenu(AveraConstants.MANA_QUENCHER_PATH, ManaQuencherMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ManaBombMakerMenu>>
            MANA_BOMB_MAKER_MENU =
                    registerMenu(
                            AveraConstants.MANA_BOMB_MAKER_PATH, ManaBombMakerMenu::fromNetwork);
    public static final DeferredHolder<MenuType<?>, MenuType<ManaEnchantmentUpgraderMenu>>
            MANA_ENCHANTMENT_UPGRADER_MENU =
                    registerMenu(
                            AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                            ManaEnchantmentUpgraderMenu::fromNetwork);

    // ---- Standalone Items, Molds, Bomb & Entity ----
    public static final DeferredHolder<Item, Item> DIVINE_CRYSTAL_DUST =
            AveraPlatform.registerSimpleItem(ITEMS, AveraConstants.DIVINE_CRYSTAL_DUST_PATH);
    public static final DeferredHolder<Item, Item> ANTI_GRAVITY_SHARD =
            AveraPlatform.registerSimpleItem(ITEMS, AveraConstants.ANTI_GRAVITY_SHARD_PATH);
    public static final DeferredHolder<Item, UnstableManaBombItem> UNSTABLE_MANA_BOMB =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.UNSTABLE_MANA_BOMB_PATH,
                    UnstableManaBombItem::new,
                    Item.Properties::new);
    public static final DeferredHolder<Item, HealingSpringBombItem> HEALING_SPRING_BOMB =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.HEALING_SPRING_BOMB_PATH,
                    HealingSpringBombItem::new,
                    Item.Properties::new);
    public static final DeferredHolder<Item, ManaCoolantCellItem> MANA_COOLANT_CELL_60K =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.MANA_COOLANT_CELL_60K_PATH,
                    ManaCoolantCellItem::new,
                    Item.Properties::new);

    public static final DeferredHolder<Item, MoldItem> CASTING_MOLD =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.CASTING_MOLD_PATH,
                    props -> new MoldItem(props, MoldCategory.CASTING, false),
                    Item.Properties::new);
    public static final DeferredHolder<Item, MoldItem> ASSEMBLY_MOLD =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.ASSEMBLY_MOLD_PATH,
                    props -> new MoldItem(props, MoldCategory.ASSEMBLING, false),
                    Item.Properties::new);
    public static final DeferredHolder<Item, MoldItem> FRAGILE_CASTING_MOLD =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.FRAGILE_CASTING_MOLD_PATH,
                    props -> new MoldItem(props, MoldCategory.CASTING, true),
                    Item.Properties::new);
    public static final DeferredHolder<Item, MoldItem> FRAGILE_ASSEMBLY_MOLD =
            AveraPlatform.registerItem(
                    ITEMS,
                    AveraConstants.FRAGILE_ASSEMBLY_MOLD_PATH,
                    props -> new MoldItem(props, MoldCategory.ASSEMBLING, true),
                    Item.Properties::new);

    // ---- 11 BOSS Rematch Seals (8 TF + 3 Aether) ----
    public static final DeferredHolder<Item, BossSealItem> TF_NAGA_SEAL =
            registerSeal(AveraConstants.TF_NAGA_SEAL_PATH, "twilightforest", "twilightforest:naga");
    public static final DeferredHolder<Item, BossSealItem> TF_LICH_SEAL =
            registerSeal(AveraConstants.TF_LICH_SEAL_PATH, "twilightforest", "twilightforest:lich");
    public static final DeferredHolder<Item, BossSealItem> TF_MINOSHROOM_SEAL =
            registerSeal(
                    AveraConstants.TF_MINOSHROOM_SEAL_PATH,
                    "twilightforest",
                    "twilightforest:minoshroom");
    public static final DeferredHolder<Item, BossSealItem> TF_HYDRA_SEAL =
            registerSeal(
                    AveraConstants.TF_HYDRA_SEAL_PATH, "twilightforest", "twilightforest:hydra");
    public static final DeferredHolder<Item, BossSealItem> TF_KNIGHT_PHANTOM_SEAL =
            registerSeal(
                    AveraConstants.TF_KNIGHT_PHANTOM_SEAL_PATH,
                    "twilightforest",
                    "twilightforest:knight_phantom");
    public static final DeferredHolder<Item, BossSealItem> TF_UR_GHAST_SEAL =
            registerSeal(
                    AveraConstants.TF_UR_GHAST_SEAL_PATH,
                    "twilightforest",
                    "twilightforest:ur_ghast");
    public static final DeferredHolder<Item, BossSealItem> TF_ALPHA_YETI_SEAL =
            registerSeal(
                    AveraConstants.TF_ALPHA_YETI_SEAL_PATH,
                    "twilightforest",
                    "twilightforest:alpha_yeti");
    public static final DeferredHolder<Item, BossSealItem> TF_SNOW_QUEEN_SEAL =
            registerSeal(
                    AveraConstants.TF_SNOW_QUEEN_SEAL_PATH,
                    "twilightforest",
                    "twilightforest:snow_queen");
    public static final DeferredHolder<Item, BossSealItem> AETHER_SLIDER_SEAL =
            registerSeal(AveraConstants.AETHER_SLIDER_SEAL_PATH, "aether", "aether:slider");
    public static final DeferredHolder<Item, BossSealItem> AETHER_VALKYRIE_QUEEN_SEAL =
            registerSeal(
                    AveraConstants.AETHER_VALKYRIE_QUEEN_SEAL_PATH,
                    "aether",
                    "aether:valkyrie_queen");
    public static final DeferredHolder<Item, BossSealItem> AETHER_SUN_SPIRIT_SEAL =
            registerSeal(AveraConstants.AETHER_SUN_SPIRIT_SEAL_PATH, "aether", "aether:sun_spirit");

    // ---- Thrown Bomb Entities ----
    public static final DeferredHolder<EntityType<?>, EntityType<UnstableManaBombEntity>>
            UNSTABLE_MANA_BOMB_ENTITY =
                    ENTITIES.register(
                            AveraConstants.UNSTABLE_MANA_BOMB_PATH,
                            () ->
                                    AveraPlatform.buildEntityType(
                                            AveraConstants.UNSTABLE_MANA_BOMB_PATH,
                                            EntityType.Builder.<UnstableManaBombEntity>of(
                                                            UnstableManaBombEntity::new,
                                                            MobCategory.MISC)
                                                    .sized(0.25F, 0.25F)
                                                    .clientTrackingRange(4)
                                                    .updateInterval(10)));
    public static final DeferredHolder<EntityType<?>, EntityType<HealingSpringBombEntity>>
            HEALING_SPRING_BOMB_ENTITY =
                    ENTITIES.register(
                            AveraConstants.HEALING_SPRING_BOMB_PATH,
                            () ->
                                    AveraPlatform.buildEntityType(
                                            AveraConstants.HEALING_SPRING_BOMB_PATH,
                                            EntityType.Builder.<HealingSpringBombEntity>of(
                                                            HealingSpringBombEntity::new,
                                                            MobCategory.MISC)
                                                    .sized(0.25F, 0.25F)
                                                    .clientTrackingRange(4)
                                                    .updateInterval(10)));

    // ---- Creative Mode Tab: avera:main (icon avera:mana_quencher) ----
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB =
            CREATIVE_TABS.register(
                    AveraConstants.CREATIVE_TAB_PATH,
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.avera.main"))
                                    .icon(() -> new ItemStack(MANA_QUENCHER.get()))
                                    .displayItems(
                                            (params, out) -> {
                                                // 10 Machines
                                                out.accept(SOLAR_MANA_CONVERTER.get());
                                                out.accept(THERMAL_MANA_CONVERTER.get());
                                                out.accept(MANA_FLUID_GENERATOR.get());
                                                out.accept(MOLD_PRESS.get());
                                                out.accept(MANA_CASTER.get());
                                                out.accept(MANA_ASSEMBLER.get());
                                                out.accept(HIGH_VOLTAGE_EXECUTIONER.get());
                                                out.accept(MANA_QUENCHER.get());
                                                out.accept(MANA_BOMB_MAKER.get());
                                                out.accept(MANA_ENCHANTMENT_UPGRADER.get());
                                                out.accept(
                                                        AveraFluids.RADIANT_COPPER_SOLUTION_CELL
                                                                .get());
                                                com.advera.avera.gear.Gear.display(out::accept);
                                                // Named Cells
                                                out.accept(AveraFluids.INORGANIC_MANA_CELL.get());
                                                out.accept(AveraFluids.ORGANIC_MANA_CELL.get());
                                                out.accept(AveraFluids.UNSTABLE_MANA_CELL.get());
                                                out.accept(
                                                        AveraFluids.HEALING_HOT_SPRING_CELL.get());
                                                out.accept(
                                                        AveraFluids.RADIANT_COPPER_SOLUTION_BUCKET
                                                                .get());
                                                // Buckets
                                                out.accept(AveraFluids.INORGANIC_MANA_BUCKET.get());
                                                out.accept(AveraFluids.ORGANIC_MANA_BUCKET.get());
                                                out.accept(AveraFluids.UNSTABLE_MANA_BUCKET.get());
                                                out.accept(
                                                        AveraFluids.HEALING_HOT_SPRING_BUCKET
                                                                .get());
                                                // Materials, Bombs, Reactor Cell & Molds
                                                out.accept(DIVINE_CRYSTAL_DUST.get());
                                                out.accept(ANTI_GRAVITY_SHARD.get());
                                                out.accept(UNSTABLE_MANA_BOMB.get());
                                                out.accept(HEALING_SPRING_BOMB.get());
                                                out.accept(MANA_COOLANT_CELL_60K.get());
                                                out.accept(CASTING_MOLD.get());
                                                out.accept(ASSEMBLY_MOLD.get());
                                                out.accept(FRAGILE_CASTING_MOLD.get());
                                                out.accept(FRAGILE_ASSEMBLY_MOLD.get());
                                                // 11 BOSS Rematch Seals
                                                out.accept(TF_NAGA_SEAL.get());
                                                out.accept(TF_LICH_SEAL.get());
                                                out.accept(TF_MINOSHROOM_SEAL.get());
                                                out.accept(TF_HYDRA_SEAL.get());
                                                out.accept(TF_KNIGHT_PHANTOM_SEAL.get());
                                                out.accept(TF_UR_GHAST_SEAL.get());
                                                out.accept(TF_ALPHA_YETI_SEAL.get());
                                                out.accept(TF_SNOW_QUEEN_SEAL.get());
                                                out.accept(AETHER_SLIDER_SEAL.get());
                                                out.accept(AETHER_VALKYRIE_QUEEN_SEAL.get());
                                                out.accept(AETHER_SUN_SPIRIT_SEAL.get());
                                            })
                                    .build());

    private AveraRegistries() {}

    public static void register(IEventBus modBus) {
        DATA_COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);
        CREATIVE_TABS.register(modBus);

        AveraPlatform.registerCapabilities(modBus, allMachineBlockEntityTypes());
    }

    public static List<Supplier<? extends BlockEntityType<?>>> allMachineBlockEntityTypes() {
        return List.of(
                SOLAR_MANA_CONVERTER_BE,
                THERMAL_MANA_CONVERTER_BE,
                MANA_FLUID_GENERATOR_BE,
                MOLD_PRESS_BE,
                MANA_CASTER_BE,
                MANA_ASSEMBLER_BE,
                HIGH_VOLTAGE_EXECUTIONER_BE,
                MANA_QUENCHER_BE,
                MANA_BOMB_MAKER_BE,
                MANA_ENCHANTMENT_UPGRADER_BE);
    }

    private static <M extends net.minecraft.world.inventory.AbstractContainerMenu>
            DeferredHolder<MenuType<?>, MenuType<M>> registerMenu(
                    String path, IContainerFactory<M> factory) {
        return MENUS.register(path, () -> new MenuType<>(factory, FeatureFlags.DEFAULT_FLAGS));
    }

    private static DeferredHolder<Item, BossSealItem> registerSeal(
            String path, String requiredMod, String bossEntityId) {
        return AveraPlatform.registerItem(
                ITEMS,
                path,
                props -> new BossSealItem(props, requiredMod, bossEntityId),
                Item.Properties::new);
    }
}
