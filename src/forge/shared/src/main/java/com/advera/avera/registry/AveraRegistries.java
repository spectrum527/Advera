package com.advera.avera.registry;

import com.advera.avera.bridge.AveraForgeCompat;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.enchantment.AveraQuenchEnchantment;
import com.advera.avera.entity.HealingSpringBombEntity;
import com.advera.avera.entity.UnstableManaBombEntity;
import com.advera.avera.fluid.AveraBucketItem;
import com.advera.avera.fluid.AveraFlowingFluid;
import com.advera.avera.fluid.AveraFluidBlock;
import com.advera.avera.fluid.AveraFluidBlock.ContactKind;
import com.advera.avera.fluid.AveraFluidType;
import com.advera.avera.fluid.AveraNamedCellItem;
import com.advera.avera.item.BossSealItem;
import com.advera.avera.item.HealingSpringBombItem;
import com.advera.avera.item.ManaCoolantCellItem;
import com.advera.avera.item.MoldItem;
import com.advera.avera.item.UnstableManaBombItem;
import com.advera.avera.machine.AveraMachineBlock;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.HighVoltageExecutionerMenu;
import com.advera.avera.machine.ManaAssemblerBlockEntity;
import com.advera.avera.machine.ManaAssemblerMenu;
import com.advera.avera.machine.ManaBombMakerBlockEntity;
import com.advera.avera.machine.ManaBombMakerMenu;
import com.advera.avera.machine.ManaCasterBlockEntity;
import com.advera.avera.machine.ManaCasterMenu;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderMenu;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.machine.ManaFluidGeneratorMenu;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.ManaQuencherMenu;
import com.advera.avera.machine.MoldPressBlockEntity;
import com.advera.avera.machine.MoldPressMenu;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.SolarManaConverterMenu;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterMenu;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Central Forge 1.19.2 DeferredRegister declarations for all Advera content. */
public final class AveraRegistries {

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, AveraConstants.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.FLUIDS, AveraConstants.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, AveraConstants.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, AveraConstants.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, AveraConstants.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, AveraConstants.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AveraConstants.MOD_ID);
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, AveraConstants.MOD_ID);

    public static Item.Properties tabItemProperties() {
        return AveraForgeCompat.tabItemProperties();
    }

    // -------------------------------------------------------------------------
    // Fluids: Types, Source/Flowing, Blocks, Named Cells (64), Buckets (1)
    // -------------------------------------------------------------------------
    public static final RegistryObject<FluidType> INORGANIC_MANA_TYPE =
            FLUID_TYPES.register(
                    AveraConstants.INORGANIC_MANA_PATH,
                    () -> new AveraFluidType(AveraConstants.INORGANIC_MANA_PROPS));
    public static final RegistryObject<FluidType> RADIANT_COPPER_SOLUTION_TYPE =
            FLUID_TYPES.register(
                    AveraConstants.RADIANT_COPPER_SOLUTION_PATH,
                    () -> new AveraFluidType(AveraConstants.RADIANT_COPPER_SOLUTION_PROPS));
    public static final RegistryObject<FluidType> ORGANIC_MANA_TYPE =
            FLUID_TYPES.register(
                    AveraConstants.ORGANIC_MANA_PATH,
                    () -> new AveraFluidType(AveraConstants.ORGANIC_MANA_PROPS));
    public static final RegistryObject<FluidType> UNSTABLE_MANA_TYPE =
            FLUID_TYPES.register(
                    AveraConstants.UNSTABLE_MANA_PATH,
                    () -> new AveraFluidType(AveraConstants.UNSTABLE_MANA_PROPS));
    public static final RegistryObject<FluidType> HEALING_HOT_SPRING_TYPE =
            FLUID_TYPES.register(
                    AveraConstants.HEALING_HOT_SPRING_PATH,
                    () -> new AveraFluidType(AveraConstants.HEALING_HOT_SPRING_PROPS));

    public static final RegistryObject<FlowingFluid> INORGANIC_MANA =
            FLUIDS.register(
                    AveraConstants.INORGANIC_MANA_PATH,
                    () -> new AveraFlowingFluid.Source(inorganicManaProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_INORGANIC_MANA =
            FLUIDS.register(
                    AveraConstants.FLOWING_INORGANIC_MANA_PATH,
                    () -> new AveraFlowingFluid.Flowing(inorganicManaProps()));

    public static final RegistryObject<FlowingFluid> RADIANT_COPPER_SOLUTION =
            FLUIDS.register(
                    AveraConstants.RADIANT_COPPER_SOLUTION_PATH,
                    () -> new AveraFlowingFluid.Source(solutionProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_RADIANT_COPPER_SOLUTION =
            FLUIDS.register(
                    AveraConstants.FLOWING_RADIANT_COPPER_SOLUTION_PATH,
                    () -> new AveraFlowingFluid.Flowing(solutionProps()));

    public static final RegistryObject<FlowingFluid> ORGANIC_MANA =
            FLUIDS.register(
                    AveraConstants.ORGANIC_MANA_PATH,
                    () -> new AveraFlowingFluid.Source(organicManaProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_ORGANIC_MANA =
            FLUIDS.register(
                    AveraConstants.FLOWING_ORGANIC_MANA_PATH,
                    () -> new AveraFlowingFluid.Flowing(organicManaProps()));

    public static final RegistryObject<FlowingFluid> UNSTABLE_MANA =
            FLUIDS.register(
                    AveraConstants.UNSTABLE_MANA_PATH,
                    () -> new AveraFlowingFluid.Source(unstableManaProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_UNSTABLE_MANA =
            FLUIDS.register(
                    AveraConstants.FLOWING_UNSTABLE_MANA_PATH,
                    () -> new AveraFlowingFluid.Flowing(unstableManaProps()));

    public static final RegistryObject<FlowingFluid> HEALING_HOT_SPRING =
            FLUIDS.register(
                    AveraConstants.HEALING_HOT_SPRING_PATH,
                    () -> new AveraFlowingFluid.Source(healingHotSpringProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_HEALING_HOT_SPRING =
            FLUIDS.register(
                    AveraConstants.FLOWING_HEALING_HOT_SPRING_PATH,
                    () -> new AveraFlowingFluid.Flowing(healingHotSpringProps()));

    public static final RegistryObject<LiquidBlock> INORGANIC_MANA_BLOCK =
            BLOCKS.register(
                    AveraConstants.INORGANIC_MANA_PATH,
                    () ->
                            new AveraFluidBlock(
                                    INORGANIC_MANA,
                                    fluidBlockProps(AveraConstants.INORGANIC_MANA_PROPS),
                                    ContactKind.NONE));
    public static final RegistryObject<LiquidBlock> RADIANT_COPPER_SOLUTION_BLOCK =
            BLOCKS.register(
                    AveraConstants.RADIANT_COPPER_SOLUTION_PATH,
                    () ->
                            new AveraFluidBlock(
                                    RADIANT_COPPER_SOLUTION,
                                    fluidBlockProps(AveraConstants.RADIANT_COPPER_SOLUTION_PROPS),
                                    ContactKind.NONE));
    public static final RegistryObject<LiquidBlock> ORGANIC_MANA_BLOCK =
            BLOCKS.register(
                    AveraConstants.ORGANIC_MANA_PATH,
                    () ->
                            new AveraFluidBlock(
                                    ORGANIC_MANA,
                                    fluidBlockProps(AveraConstants.ORGANIC_MANA_PROPS),
                                    ContactKind.NONE));
    public static final RegistryObject<LiquidBlock> UNSTABLE_MANA_BLOCK =
            BLOCKS.register(
                    AveraConstants.UNSTABLE_MANA_PATH,
                    () ->
                            new AveraFluidBlock(
                                    UNSTABLE_MANA,
                                    fluidBlockProps(AveraConstants.UNSTABLE_MANA_PROPS),
                                    ContactKind.UNSTABLE_MANA));
    public static final RegistryObject<LiquidBlock> HEALING_HOT_SPRING_BLOCK =
            BLOCKS.register(
                    AveraConstants.HEALING_HOT_SPRING_PATH,
                    () ->
                            new AveraFluidBlock(
                                    HEALING_HOT_SPRING,
                                    fluidBlockProps(AveraConstants.HEALING_HOT_SPRING_PROPS),
                                    ContactKind.HEALING_HOT_SPRING));

    // -------------------------------------------------------------------------
    // 10 Machine Blocks & BlockEntities & Menus
    // -------------------------------------------------------------------------
    public static final RegistryObject<Block> SOLAR_MANA_CONVERTER_BLOCK =
            BLOCKS.register(
                    AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.SOLAR_MANA_CONVERTER_BE,
                                    SolarManaConverterBlockEntity::new,
                                    false,
                                    null));
    public static final RegistryObject<Block> THERMAL_MANA_CONVERTER_BLOCK =
            BLOCKS.register(
                    AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.THERMAL_MANA_CONVERTER_BE,
                                    ThermalManaConverterBlockEntity::new,
                                    false,
                                    null));
    public static final RegistryObject<Block> MANA_FLUID_GENERATOR_BLOCK =
            BLOCKS.register(
                    AveraConstants.MANA_FLUID_GENERATOR_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MANA_FLUID_GENERATOR_BE,
                                    ManaFluidGeneratorBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> MOLD_PRESS_BLOCK =
            BLOCKS.register(
                    AveraConstants.MOLD_PRESS_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MOLD_PRESS_BE,
                                    MoldPressBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> MANA_CASTER_BLOCK =
            BLOCKS.register(
                    AveraConstants.MANA_CASTER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MANA_CASTER_BE,
                                    ManaCasterBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> MANA_ASSEMBLER_BLOCK =
            BLOCKS.register(
                    AveraConstants.MANA_ASSEMBLER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MANA_ASSEMBLER_BE,
                                    ManaAssemblerBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> HIGH_VOLTAGE_EXECUTIONER_BLOCK =
            BLOCKS.register(
                    AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BE,
                                    HighVoltageExecutionerBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> MANA_QUENCHER_BLOCK =
            BLOCKS.register(
                    AveraConstants.MANA_QUENCHER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MANA_QUENCHER_BE,
                                    ManaQuencherBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> MANA_BOMB_MAKER_BLOCK =
            BLOCKS.register(
                    AveraConstants.MANA_BOMB_MAKER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MANA_BOMB_MAKER_BE,
                                    ManaBombMakerBlockEntity::new,
                                    true,
                                    null));
    public static final RegistryObject<Block> MANA_ENCHANTMENT_UPGRADER_BLOCK =
            BLOCKS.register(
                    AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                    () ->
                            new AveraMachineBlock<>(
                                    AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BE,
                                    ManaEnchantmentUpgraderBlockEntity::new,
                                    true,
                                    AveraMachineBlock.PEDESTAL_SHAPE));

    public static final RegistryObject<BlockEntityType<SolarManaConverterBlockEntity>>
            SOLAR_MANA_CONVERTER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    SolarManaConverterBlockEntity::new,
                                                    SOLAR_MANA_CONVERTER_BLOCK.get())
                                            .build(null));
    public static final RegistryObject<BlockEntityType<ThermalManaConverterBlockEntity>>
            THERMAL_MANA_CONVERTER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    ThermalManaConverterBlockEntity::new,
                                                    THERMAL_MANA_CONVERTER_BLOCK.get())
                                            .build(null));
    public static final RegistryObject<BlockEntityType<ManaFluidGeneratorBlockEntity>>
            MANA_FLUID_GENERATOR_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_FLUID_GENERATOR_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    ManaFluidGeneratorBlockEntity::new,
                                                    MANA_FLUID_GENERATOR_BLOCK.get())
                                            .build(null));
    public static final RegistryObject<BlockEntityType<MoldPressBlockEntity>> MOLD_PRESS_BE =
            BLOCK_ENTITIES.register(
                    AveraConstants.MOLD_PRESS_PATH,
                    () ->
                            BlockEntityType.Builder.of(
                                            MoldPressBlockEntity::new, MOLD_PRESS_BLOCK.get())
                                    .build(null));
    public static final RegistryObject<BlockEntityType<ManaCasterBlockEntity>> MANA_CASTER_BE =
            BLOCK_ENTITIES.register(
                    AveraConstants.MANA_CASTER_PATH,
                    () ->
                            BlockEntityType.Builder.of(
                                            ManaCasterBlockEntity::new, MANA_CASTER_BLOCK.get())
                                    .build(null));
    public static final RegistryObject<BlockEntityType<ManaAssemblerBlockEntity>>
            MANA_ASSEMBLER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_ASSEMBLER_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    ManaAssemblerBlockEntity::new,
                                                    MANA_ASSEMBLER_BLOCK.get())
                                            .build(null));
    public static final RegistryObject<BlockEntityType<HighVoltageExecutionerBlockEntity>>
            HIGH_VOLTAGE_EXECUTIONER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    HighVoltageExecutionerBlockEntity::new,
                                                    HIGH_VOLTAGE_EXECUTIONER_BLOCK.get())
                                            .build(null));
    public static final RegistryObject<BlockEntityType<ManaQuencherBlockEntity>> MANA_QUENCHER_BE =
            BLOCK_ENTITIES.register(
                    AveraConstants.MANA_QUENCHER_PATH,
                    () ->
                            BlockEntityType.Builder.of(
                                            ManaQuencherBlockEntity::new, MANA_QUENCHER_BLOCK.get())
                                    .build(null));
    public static final RegistryObject<BlockEntityType<ManaBombMakerBlockEntity>>
            MANA_BOMB_MAKER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_BOMB_MAKER_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    ManaBombMakerBlockEntity::new,
                                                    MANA_BOMB_MAKER_BLOCK.get())
                                            .build(null));
    public static final RegistryObject<BlockEntityType<ManaEnchantmentUpgraderBlockEntity>>
            MANA_ENCHANTMENT_UPGRADER_BE =
                    BLOCK_ENTITIES.register(
                            AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    ManaEnchantmentUpgraderBlockEntity::new,
                                                    MANA_ENCHANTMENT_UPGRADER_BLOCK.get())
                                            .build(null));

    public static final RegistryObject<MenuType<SolarManaConverterMenu>> SOLAR_MANA_CONVERTER_MENU =
            MENUS.register(
                    AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                    () -> IForgeMenuType.create(SolarManaConverterMenu::new));
    public static final RegistryObject<MenuType<ThermalManaConverterMenu>>
            THERMAL_MANA_CONVERTER_MENU =
                    MENUS.register(
                            AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                            () -> IForgeMenuType.create(ThermalManaConverterMenu::new));
    public static final RegistryObject<MenuType<ManaFluidGeneratorMenu>> MANA_FLUID_GENERATOR_MENU =
            MENUS.register(
                    AveraConstants.MANA_FLUID_GENERATOR_PATH,
                    () -> IForgeMenuType.create(ManaFluidGeneratorMenu::new));
    public static final RegistryObject<MenuType<MoldPressMenu>> MOLD_PRESS_MENU =
            MENUS.register(
                    AveraConstants.MOLD_PRESS_PATH,
                    () -> IForgeMenuType.create(MoldPressMenu::new));
    public static final RegistryObject<MenuType<ManaCasterMenu>> MANA_CASTER_MENU =
            MENUS.register(
                    AveraConstants.MANA_CASTER_PATH,
                    () -> IForgeMenuType.create(ManaCasterMenu::new));
    public static final RegistryObject<MenuType<ManaAssemblerMenu>> MANA_ASSEMBLER_MENU =
            MENUS.register(
                    AveraConstants.MANA_ASSEMBLER_PATH,
                    () -> IForgeMenuType.create(ManaAssemblerMenu::new));
    public static final RegistryObject<MenuType<HighVoltageExecutionerMenu>>
            HIGH_VOLTAGE_EXECUTIONER_MENU =
                    MENUS.register(
                            AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                            () -> IForgeMenuType.create(HighVoltageExecutionerMenu::new));
    public static final RegistryObject<MenuType<ManaQuencherMenu>> MANA_QUENCHER_MENU =
            MENUS.register(
                    AveraConstants.MANA_QUENCHER_PATH,
                    () -> IForgeMenuType.create(ManaQuencherMenu::new));
    public static final RegistryObject<MenuType<ManaBombMakerMenu>> MANA_BOMB_MAKER_MENU =
            MENUS.register(
                    AveraConstants.MANA_BOMB_MAKER_PATH,
                    () -> IForgeMenuType.create(ManaBombMakerMenu::new));
    public static final RegistryObject<MenuType<ManaEnchantmentUpgraderMenu>>
            MANA_ENCHANTMENT_UPGRADER_MENU =
                    MENUS.register(
                            AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                            () -> IForgeMenuType.create(ManaEnchantmentUpgraderMenu::new));

    // -------------------------------------------------------------------------
    // Machine items, cells, buckets, materials, bombs, molds and seals
    // -------------------------------------------------------------------------
    public static final RegistryObject<Item> SOLAR_MANA_CONVERTER_ITEM =
            ITEMS.register(
                    AveraConstants.SOLAR_MANA_CONVERTER_PATH,
                    () -> new BlockItem(SOLAR_MANA_CONVERTER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> THERMAL_MANA_CONVERTER_ITEM =
            ITEMS.register(
                    AveraConstants.THERMAL_MANA_CONVERTER_PATH,
                    () -> new BlockItem(THERMAL_MANA_CONVERTER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MANA_FLUID_GENERATOR_ITEM =
            ITEMS.register(
                    AveraConstants.MANA_FLUID_GENERATOR_PATH,
                    () -> new BlockItem(MANA_FLUID_GENERATOR_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MOLD_PRESS_ITEM =
            ITEMS.register(
                    AveraConstants.MOLD_PRESS_PATH,
                    () -> new BlockItem(MOLD_PRESS_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MANA_CASTER_ITEM =
            ITEMS.register(
                    AveraConstants.MANA_CASTER_PATH,
                    () -> new BlockItem(MANA_CASTER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MANA_ASSEMBLER_ITEM =
            ITEMS.register(
                    AveraConstants.MANA_ASSEMBLER_PATH,
                    () -> new BlockItem(MANA_ASSEMBLER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> HIGH_VOLTAGE_EXECUTIONER_ITEM =
            ITEMS.register(
                    AveraConstants.HIGH_VOLTAGE_EXECUTIONER_PATH,
                    () -> new BlockItem(HIGH_VOLTAGE_EXECUTIONER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MANA_QUENCHER_ITEM =
            ITEMS.register(
                    AveraConstants.MANA_QUENCHER_PATH,
                    () -> new BlockItem(MANA_QUENCHER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MANA_BOMB_MAKER_ITEM =
            ITEMS.register(
                    AveraConstants.MANA_BOMB_MAKER_PATH,
                    () -> new BlockItem(MANA_BOMB_MAKER_BLOCK.get(), tabItemProperties()));
    public static final RegistryObject<Item> MANA_ENCHANTMENT_UPGRADER_ITEM =
            ITEMS.register(
                    AveraConstants.MANA_ENCHANTMENT_UPGRADER_PATH,
                    () ->
                            new BlockItem(
                                    MANA_ENCHANTMENT_UPGRADER_BLOCK.get(), tabItemProperties()));

    public static final RegistryObject<Item> INORGANIC_MANA_CELL =
            ITEMS.register(
                    AveraConstants.INORGANIC_MANA_CELL_PATH,
                    () ->
                            new AveraNamedCellItem(
                                    AveraConstants.INORGANIC_MANA_PROPS, tabItemProperties()));
    public static final RegistryObject<Item> RADIANT_COPPER_SOLUTION_CELL =
            ITEMS.register(
                    AveraConstants.RADIANT_COPPER_SOLUTION_CELL_PATH,
                    () ->
                            new AveraNamedCellItem(
                                    AveraConstants.RADIANT_COPPER_SOLUTION_PROPS,
                                    tabItemProperties()));
    public static final RegistryObject<Item> ORGANIC_MANA_CELL =
            ITEMS.register(
                    AveraConstants.ORGANIC_MANA_CELL_PATH,
                    () ->
                            new AveraNamedCellItem(
                                    AveraConstants.ORGANIC_MANA_PROPS, tabItemProperties()));
    public static final RegistryObject<Item> UNSTABLE_MANA_CELL =
            ITEMS.register(
                    AveraConstants.UNSTABLE_MANA_CELL_PATH,
                    () ->
                            new AveraNamedCellItem(
                                    AveraConstants.UNSTABLE_MANA_PROPS, tabItemProperties()));
    public static final RegistryObject<Item> HEALING_HOT_SPRING_CELL =
            ITEMS.register(
                    AveraConstants.HEALING_HOT_SPRING_CELL_PATH,
                    () ->
                            new AveraNamedCellItem(
                                    AveraConstants.HEALING_HOT_SPRING_PROPS, tabItemProperties()));

    public static final RegistryObject<Item> INORGANIC_MANA_BUCKET =
            ITEMS.register(
                    AveraConstants.INORGANIC_MANA_BUCKET_PATH,
                    () ->
                            new AveraBucketItem(
                                    INORGANIC_MANA,
                                    AveraConstants.INORGANIC_MANA_PROPS,
                                    tabItemProperties()));
    public static final RegistryObject<Item> RADIANT_COPPER_SOLUTION_BUCKET =
            ITEMS.register(
                    AveraConstants.RADIANT_COPPER_SOLUTION_BUCKET_PATH,
                    () ->
                            new AveraBucketItem(
                                    RADIANT_COPPER_SOLUTION,
                                    AveraConstants.RADIANT_COPPER_SOLUTION_PROPS,
                                    tabItemProperties()));
    public static final RegistryObject<Item> ORGANIC_MANA_BUCKET =
            ITEMS.register(
                    AveraConstants.ORGANIC_MANA_BUCKET_PATH,
                    () ->
                            new AveraBucketItem(
                                    ORGANIC_MANA,
                                    AveraConstants.ORGANIC_MANA_PROPS,
                                    tabItemProperties()));
    public static final RegistryObject<Item> UNSTABLE_MANA_BUCKET =
            ITEMS.register(
                    AveraConstants.UNSTABLE_MANA_BUCKET_PATH,
                    () ->
                            new AveraBucketItem(
                                    UNSTABLE_MANA,
                                    AveraConstants.UNSTABLE_MANA_PROPS,
                                    tabItemProperties()));
    public static final RegistryObject<Item> HEALING_HOT_SPRING_BUCKET =
            ITEMS.register(
                    AveraConstants.HEALING_HOT_SPRING_BUCKET_PATH,
                    () ->
                            new AveraBucketItem(
                                    HEALING_HOT_SPRING,
                                    AveraConstants.HEALING_HOT_SPRING_PROPS,
                                    tabItemProperties()));

    public static final RegistryObject<Item> DIVINE_CRYSTAL_DUST =
            ITEMS.register(
                    AveraConstants.DIVINE_CRYSTAL_DUST_PATH,
                    () -> new Item(tabItemProperties().stacksTo(64)));
    public static final RegistryObject<Item> ANTI_GRAVITY_SHARD =
            ITEMS.register(
                    AveraConstants.ANTI_GRAVITY_SHARD_PATH,
                    () -> new Item(tabItemProperties().stacksTo(64)));
    public static final RegistryObject<Item> UNSTABLE_MANA_BOMB =
            ITEMS.register(
                    AveraConstants.UNSTABLE_MANA_BOMB_PATH,
                    () -> new UnstableManaBombItem(tabItemProperties()));
    public static final RegistryObject<Item> HEALING_SPRING_BOMB =
            ITEMS.register(
                    AveraConstants.HEALING_SPRING_BOMB_PATH,
                    () -> new HealingSpringBombItem(tabItemProperties()));
    public static final RegistryObject<Item> MANA_COOLANT_CELL_60K =
            ITEMS.register(
                    AveraConstants.MANA_COOLANT_CELL_60K_PATH,
                    () -> new ManaCoolantCellItem(tabItemProperties()));

    public static final RegistryObject<Item> CASTING_MOLD =
            ITEMS.register(
                    AveraConstants.CASTING_MOLD_PATH,
                    () ->
                            new MoldItem(
                                    MoldCategory.CASTING,
                                    MoldDurabilityKind.INFINITE,
                                    tabItemProperties()));
    public static final RegistryObject<Item> ASSEMBLY_MOLD =
            ITEMS.register(
                    AveraConstants.ASSEMBLY_MOLD_PATH,
                    () ->
                            new MoldItem(
                                    MoldCategory.ASSEMBLING,
                                    MoldDurabilityKind.INFINITE,
                                    tabItemProperties()));
    public static final RegistryObject<Item> FRAGILE_CASTING_MOLD =
            ITEMS.register(
                    AveraConstants.FRAGILE_CASTING_MOLD_PATH,
                    () ->
                            new MoldItem(
                                    MoldCategory.CASTING,
                                    MoldDurabilityKind.FRAGILE_ARTIFACT,
                                    tabItemProperties()));
    public static final RegistryObject<Item> FRAGILE_ASSEMBLY_MOLD =
            ITEMS.register(
                    AveraConstants.FRAGILE_ASSEMBLY_MOLD_PATH,
                    () ->
                            new MoldItem(
                                    MoldCategory.ASSEMBLING,
                                    MoldDurabilityKind.FRAGILE_ARTIFACT,
                                    tabItemProperties()));

    // 11 BOSS Rematch Seals (8 Twilight Forest + 3 Aether)
    public static final RegistryObject<Item> TF_NAGA_SEAL =
            ITEMS.register(
                    AveraConstants.TF_NAGA_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest", "twilightforest:naga", tabItemProperties()));
    public static final RegistryObject<Item> TF_LICH_SEAL =
            ITEMS.register(
                    AveraConstants.TF_LICH_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest", "twilightforest:lich", tabItemProperties()));
    public static final RegistryObject<Item> TF_MINOSHROOM_SEAL =
            ITEMS.register(
                    AveraConstants.TF_MINOSHROOM_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest",
                                    "twilightforest:minoshroom",
                                    tabItemProperties()));
    public static final RegistryObject<Item> TF_HYDRA_SEAL =
            ITEMS.register(
                    AveraConstants.TF_HYDRA_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest", "twilightforest:hydra", tabItemProperties()));
    public static final RegistryObject<Item> TF_KNIGHT_PHANTOM_SEAL =
            ITEMS.register(
                    AveraConstants.TF_KNIGHT_PHANTOM_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest",
                                    "twilightforest:knight_phantom",
                                    tabItemProperties()));
    public static final RegistryObject<Item> TF_UR_GHAST_SEAL =
            ITEMS.register(
                    AveraConstants.TF_UR_GHAST_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest",
                                    "twilightforest:ur_ghast",
                                    tabItemProperties()));
    public static final RegistryObject<Item> TF_ALPHA_YETI_SEAL =
            ITEMS.register(
                    AveraConstants.TF_ALPHA_YETI_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest",
                                    "twilightforest:alpha_yeti",
                                    tabItemProperties()));
    public static final RegistryObject<Item> TF_SNOW_QUEEN_SEAL =
            ITEMS.register(
                    AveraConstants.TF_SNOW_QUEEN_SEAL_PATH,
                    () ->
                            new BossSealItem(
                                    "twilightforest",
                                    "twilightforest:snow_queen",
                                    tabItemProperties()));
    public static final RegistryObject<Item> AETHER_SLIDER_SEAL =
            ITEMS.register(
                    AveraConstants.AETHER_SLIDER_SEAL_PATH,
                    () -> new BossSealItem("aether", "aether:slider", tabItemProperties()));
    public static final RegistryObject<Item> AETHER_VALKYRIE_QUEEN_SEAL =
            ITEMS.register(
                    AveraConstants.AETHER_VALKYRIE_QUEEN_SEAL_PATH,
                    () -> new BossSealItem("aether", "aether:valkyrie_queen", tabItemProperties()));
    public static final RegistryObject<Item> AETHER_SUN_SPIRIT_SEAL =
            ITEMS.register(
                    AveraConstants.AETHER_SUN_SPIRIT_SEAL_PATH,
                    () -> new BossSealItem("aether", "aether:sun_spirit", tabItemProperties()));

    // -------------------------------------------------------------------------
    // Entity & Enchantments
    // -------------------------------------------------------------------------
    public static final RegistryObject<EntityType<UnstableManaBombEntity>>
            UNSTABLE_MANA_BOMB_ENTITY =
                    ENTITIES.register(
                            AveraConstants.UNSTABLE_MANA_BOMB_PATH,
                            () ->
                                    EntityType.Builder.<UnstableManaBombEntity>of(
                                                    UnstableManaBombEntity::new, MobCategory.MISC)
                                            .sized(0.25F, 0.25F)
                                            .clientTrackingRange(4)
                                            .updateInterval(10)
                                            .build(AveraConstants.UNSTABLE_MANA_BOMB_ID));
    public static final RegistryObject<EntityType<HealingSpringBombEntity>>
            HEALING_SPRING_BOMB_ENTITY =
                    ENTITIES.register(
                            AveraConstants.HEALING_SPRING_BOMB_PATH,
                            () ->
                                    EntityType.Builder.<HealingSpringBombEntity>of(
                                                    HealingSpringBombEntity::new, MobCategory.MISC)
                                            .sized(0.25F, 0.25F)
                                            .clientTrackingRange(4)
                                            .updateInterval(10)
                                            .build(AveraConstants.HEALING_SPRING_BOMB_ID));

    public static final RegistryObject<Enchantment> ARCANE_STRIKE =
            ENCHANTMENTS.register(AveraConstants.ARCANE_STRIKE_PATH, AveraQuenchEnchantment::new);
    public static final RegistryObject<Enchantment> DECAY =
            ENCHANTMENTS.register(AveraConstants.DECAY_PATH, AveraQuenchEnchantment::new);

    private AveraRegistries() {}

    public static void register(IEventBus modBus) {
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);
        ENCHANTMENTS.register(modBus);
        AveraForgeCompat.registerCreativeTab(modBus);
    }

    private static BlockBehaviour.Properties fluidBlockProps(FluidProperties props) {
        return AveraForgeCompat.fluidBlockProperties(props);
    }

    private static ForgeFlowingFluid.Properties inorganicManaProps() {
        return new ForgeFlowingFluid.Properties(
                        INORGANIC_MANA_TYPE, INORGANIC_MANA, FLOWING_INORGANIC_MANA)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .block(INORGANIC_MANA_BLOCK)
                .bucket(INORGANIC_MANA_BUCKET);
    }

    private static ForgeFlowingFluid.Properties solutionProps() {
        return new ForgeFlowingFluid.Properties(
                        RADIANT_COPPER_SOLUTION_TYPE,
                        RADIANT_COPPER_SOLUTION,
                        FLOWING_RADIANT_COPPER_SOLUTION)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .block(RADIANT_COPPER_SOLUTION_BLOCK)
                .bucket(RADIANT_COPPER_SOLUTION_BUCKET);
    }

    private static ForgeFlowingFluid.Properties organicManaProps() {
        return new ForgeFlowingFluid.Properties(
                        ORGANIC_MANA_TYPE, ORGANIC_MANA, FLOWING_ORGANIC_MANA)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .block(ORGANIC_MANA_BLOCK)
                .bucket(ORGANIC_MANA_BUCKET);
    }

    private static ForgeFlowingFluid.Properties unstableManaProps() {
        return new ForgeFlowingFluid.Properties(
                        UNSTABLE_MANA_TYPE, UNSTABLE_MANA, FLOWING_UNSTABLE_MANA)
                .slopeFindDistance(3)
                .levelDecreasePerBlock(2)
                .block(UNSTABLE_MANA_BLOCK)
                .bucket(UNSTABLE_MANA_BUCKET);
    }

    private static ForgeFlowingFluid.Properties healingHotSpringProps() {
        return new ForgeFlowingFluid.Properties(
                        HEALING_HOT_SPRING_TYPE, HEALING_HOT_SPRING, FLOWING_HEALING_HOT_SPRING)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .block(HEALING_HOT_SPRING_BLOCK)
                .bucket(HEALING_HOT_SPRING_BUCKET);
    }
}
