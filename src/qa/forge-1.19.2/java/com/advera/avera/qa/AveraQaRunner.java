package com.advera.avera.qa;

import com.advera.avera.Advera;
import com.advera.avera.bridge.AveraCellHelper;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.common.alchemy.EnchantmentUpgraderEngine.UpgradeQuote;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.common.mana.ManaGeneratorMode;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.common.quench.RecursionGuard;
import com.advera.avera.entity.UnstableManaBombEntity;
import com.advera.avera.fluid.AveraNamedCellItem;
import com.advera.avera.item.MoldItem;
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
import com.advera.avera.registry.AveraRegistries;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopRecipe;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.power.CableConnectable;
import com.mojang.authlib.GameProfile;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Tick-driven headless dedicated server QA suite for Advera on Forge 1.19.2.
 *
 * <p>Covers all 8 end-to-end scenarios across {@code write} and cold-restart {@code read} phases:
 *
 * <ol>
 *   <li>Registries, all 8 Forge Mixins, and Chemical Reaction Pool public API
 *   <li>4 fluids world behavior (no 2x2 infinite source, unstable burn, healing hot spring)
 *   <li>Solar &amp; Thermal converters + Machinera HU pull via {@code WorldHeat.pull}
 *   <li>Dual-resonance Mana Fluid Generator (1,440 FE/t) + FE grid transfer + fluid rejection
 *   <li>Mold Press NBT stripping &amp; non-consumption + Caster + Assembler + fragile mold wear
 *   <li>High-Voltage Executioner in Fluid Harvest and Loot Drop modes + tamed/villager safety
 *   <li>Mana Quencher + Arcane Strike &amp; Decay coexistence + combat hooks &amp; recursion guard
 *   <li>Bomb Maker + Unstable Mana Bomb + Enchantment Upgrader + cold-restart persistence
 * </ol>
 */
final class AveraQaRunner {

    private static final int FLOOR_Y = -61;
    private static final int SURFACE_Y = -60;

    private static final Path WRITE_REPORT = Path.of("qa-write.properties");
    private static final Path READ_REPORT = Path.of("qa-read.properties");

    private static final GameProfile QA_ATTACKER_PROFILE =
            new GameProfile(
                    UUID.fromString("b9f12a40-4760-4d3b-a4a4-15e1f4c7a902"), "[AdveraQaAttacker]");

    private enum Stage {
        INIT,
        S1_REGISTRIES_AND_MIXINS,
        S2_FLUIDS_SETUP,
        S2_FLUIDS_WAIT,
        S3_CONVERTERS_SETUP,
        S3_CONVERTERS_WAIT,
        S4_GENERATOR_SETUP,
        S4_GENERATOR_WAIT,
        S5_FABRICATION_SETUP,
        S5_FABRICATION_WAIT_MOLDS,
        S5_FABRICATION_WAIT_PRODUCTS,
        S6_EXECUTIONER_SETUP,
        S6_EXECUTIONER_WAIT_FLUID,
        S6_EXECUTIONER_WAIT_LOOT,
        S7_QUENCHER_SETUP,
        S7_QUENCHER_WAIT_ARCANE,
        S7_QUENCHER_WAIT_DECAY,
        S7_COMBAT_VERIFY,
        S8_ALCHEMY_SETUP,
        S8_ALCHEMY_WAIT,
        S8_PERSIST_WRITE_AND_HALT,
        READ_VERIFY_AND_HALT,
        DONE
    }

    private final String phase;
    private final AveraQaAssert qa;
    private Stage stage = Stage.INIT;
    private int stageTicks = 0;
    private boolean finished = false;

    // Scenario 1 cable check coordinates
    private final BlockPos s1GenPos = new BlockPos(0, SURFACE_Y, 0);
    private final BlockPos s1CablePos = new BlockPos(1, SURFACE_Y, 0);

    // Scenario 2 fluid coordinates
    private final BlockPos[] s2BasinOrigins = {
        new BlockPos(10, SURFACE_Y, 0),
        new BlockPos(16, SURFACE_Y, 0),
        new BlockPos(22, SURFACE_Y, 0),
        new BlockPos(28, SURFACE_Y, 0)
    };
    private final BlockPos s2UnstablePool = new BlockPos(10, SURFACE_Y, 8);
    private final BlockPos s2HealingFriendlyPool = new BlockPos(16, SURFACE_Y, 8);
    private final BlockPos s2HealingHostilePool = new BlockPos(22, SURFACE_Y, 8);
    private Pig s2BurnPig;
    private float s2BurnInitialHp;
    private Sheep s2HealSheep;
    private Zombie s2HealZombie;

    // Scenario 3 converter coordinates
    private final BlockPos s3SolarPos = new BlockPos(0, SURFACE_Y, 20);
    private final BlockPos s3ThermalPos = new BlockPos(6, SURFACE_Y, 20);
    private final BlockPos s3HeaterPos = new BlockPos(5, SURFACE_Y, 20);
    private int s3MaxObservedHeatRate = 0;

    // Scenario 4 generator + FE grid coordinates
    private final BlockPos s4GenPos = new BlockPos(0, SURFACE_Y, 32);
    private final BlockPos s4CablePos = new BlockPos(1, SURFACE_Y, 32);
    private final BlockPos s4ConsumerPos = new BlockPos(2, SURFACE_Y, 32);
    private boolean s4SawDualResonance360 = false;

    // Scenario 5 mold press + caster + assembler coordinates
    private final BlockPos s5PressHelmetPos = new BlockPos(0, SURFACE_Y, 44);
    private final BlockPos s5PressTotemPos = new BlockPos(2, SURFACE_Y, 44);
    private final BlockPos s5CasterFragilePos = new BlockPos(4, SURFACE_Y, 44);
    private final BlockPos s5CasterMoldlessPos = new BlockPos(6, SURFACE_Y, 44);
    private final BlockPos s5AssemblerPos = new BlockPos(8, SURFACE_Y, 44);
    private final BlockPos s5HopperBelowPos = new BlockPos(10, SURFACE_Y, 44);
    private final BlockPos s5CasterHopperPos = new BlockPos(10, SURFACE_Y + 1, 44);

    // Scenario 6 executioner coordinates
    private final BlockPos s6ExecPos = new BlockPos(20, SURFACE_Y, 44);
    private Wolf s6TamedWolf;
    private Villager s6Villager;
    private Zombie s6FluidZombie;
    private Zombie s6LootZombie;

    // Scenario 7 quencher + combat coordinates
    private final BlockPos s7QuencherPos = new BlockPos(0, SURFACE_Y, 56);
    private final BlockPos s7ArenaPos = new BlockPos(12, SURFACE_Y, 56);

    // Scenario 8 bomb maker + bomb detonation + enchantment upgrader coordinates
    private final BlockPos s8BombMakerPos = new BlockPos(0, SURFACE_Y, 68);
    private final BlockPos s8UpgraderPos = new BlockPos(4, SURFACE_Y, 68);
    private final BlockPos s8BombCenterPos = new BlockPos(20, SURFACE_Y, 68);
    private final BlockPos s8BombDispenserPos = new BlockPos(20, SURFACE_Y, 76);
    private Zombie s8BombZombie;
    private Wolf s8BombWolf;
    private Zombie s8DispenserZombie;
    private float s8DispenserZombieHpBefore;
    private boolean s8BombChecked = false;
    private boolean s8BombMakerChecked = false;
    private boolean s8UpgraderChecked = false;

    // Persisted read/write coordinates (redstone-suppressed where needed so exact state survives)
    private final BlockPos pSolarPos = new BlockPos(-20, SURFACE_Y, 20);
    private final BlockPos pThermalPos = new BlockPos(-16, SURFACE_Y, 20);
    private final BlockPos pGenPos = new BlockPos(-12, SURFACE_Y, 20);
    private final BlockPos pGenRedstonePos = new BlockPos(-12, SURFACE_Y, 21);
    private final BlockPos pExecPos = new BlockPos(-8, SURFACE_Y, 20);
    private final BlockPos pExecRedstonePos = new BlockPos(-8, SURFACE_Y, 21);
    private final BlockPos pQuencherPos = new BlockPos(-4, SURFACE_Y, 20);
    private final BlockPos pQuencherRedstonePos = new BlockPos(-4, SURFACE_Y, 21);
    private final BlockPos pBombMakerPos = new BlockPos(-20, SURFACE_Y, 26);
    private final BlockPos pBombMakerRedstonePos = new BlockPos(-20, SURFACE_Y, 27);
    private final BlockPos pUpgraderPos = new BlockPos(-16, SURFACE_Y, 26);
    private final BlockPos pUpgraderRedstonePos = new BlockPos(-16, SURFACE_Y, 27);
    private final BlockPos pCasterPos = new BlockPos(-12, SURFACE_Y, 26);
    private final BlockPos pCasterRedstonePos = new BlockPos(-12, SURFACE_Y, 27);

    AveraQaRunner(String phase) {
        this.phase = phase;
        this.qa = new AveraQaAssert(phase);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) {
            return;
        }
        stageTicks++;
        try {
            switch (stage) {
                case INIT -> tickInit(level);
                case S1_REGISTRIES_AND_MIXINS -> {
                    runScenario1(level);
                    advance(Stage.S2_FLUIDS_SETUP);
                }
                case S2_FLUIDS_SETUP -> {
                    setupScenario2(level);
                    advance(Stage.S2_FLUIDS_WAIT);
                }
                case S2_FLUIDS_WAIT -> tickScenario2Wait(level);
                case S3_CONVERTERS_SETUP -> {
                    setupScenario3(level);
                    advance(Stage.S3_CONVERTERS_WAIT);
                }
                case S3_CONVERTERS_WAIT -> tickScenario3Wait(level);
                case S4_GENERATOR_SETUP -> {
                    setupScenario4(level);
                    advance(Stage.S4_GENERATOR_WAIT);
                }
                case S4_GENERATOR_WAIT -> tickScenario4Wait(level);
                case S5_FABRICATION_SETUP -> {
                    setupScenario5(level);
                    advance(Stage.S5_FABRICATION_WAIT_MOLDS);
                }
                case S5_FABRICATION_WAIT_MOLDS -> tickScenario5WaitMolds(level);
                case S5_FABRICATION_WAIT_PRODUCTS -> tickScenario5WaitProducts(level);
                case S6_EXECUTIONER_SETUP -> {
                    setupScenario6(level);
                    advance(Stage.S6_EXECUTIONER_WAIT_FLUID);
                }
                case S6_EXECUTIONER_WAIT_FLUID -> tickScenario6WaitFluid(level);
                case S6_EXECUTIONER_WAIT_LOOT -> tickScenario6WaitLoot(level);
                case S7_QUENCHER_SETUP -> {
                    setupScenario7(level);
                    advance(Stage.S7_QUENCHER_WAIT_ARCANE);
                }
                case S7_QUENCHER_WAIT_ARCANE -> tickScenario7WaitArcane(level);
                case S7_QUENCHER_WAIT_DECAY -> tickScenario7WaitDecay(level);
                case S7_COMBAT_VERIFY -> {
                    runScenario7Combat(level);
                    advance(Stage.S8_ALCHEMY_SETUP);
                }
                case S8_ALCHEMY_SETUP -> {
                    setupScenario8(level);
                    advance(Stage.S8_ALCHEMY_WAIT);
                }
                case S8_ALCHEMY_WAIT -> tickScenario8Wait(level);
                case S8_PERSIST_WRITE_AND_HALT -> runPersistWriteAndHalt(server, level);
                case READ_VERIFY_AND_HALT -> runReadVerifyAndHalt(server, level);
                case DONE -> {}
            }
        } catch (Throwable failure) {
            AveraQaMod.LOGGER.error(
                    "[avera-qa] Unhandled QA failure in phase={} stage={}",
                    phase,
                    stage,
                    failure);
            Path report = "write".equals(phase) ? WRITE_REPORT : READ_REPORT;
            Path failTxt = Path.of("qa-" + phase + "-failure.txt");
            qa.writeFailureReport(report, failTxt, failure);
            finished = true;
            stage = Stage.DONE;
            server.halt(false);
        }
    }

    private void advance(Stage next) {
        this.stage = next;
        this.stageTicks = 0;
    }

    private void tickInit(ServerLevel level) {
        if (stageTicks < 5) {
            return;
        }
        // Force-load all QA arena chunks so entities, fluids, and block entities always tick.
        for (int cx = -2; cx <= 3; cx++) {
            for (int cz = -1; cz <= 5; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setDayTime(1000L);
        level.setWeatherParameters(100000, 0, false, false);
        if ("read".equals(phase)) {
            advance(Stage.READ_VERIFY_AND_HALT);
        } else {
            advance(Stage.S1_REGISTRIES_AND_MIXINS);
        }
    }

    // -------------------------------------------------------------------------
    // SCENARIO 1: Registries, All 8 Forge Mixins & Chemical Reaction Pool API
    // -------------------------------------------------------------------------

    private void runScenario1(ServerLevel level) throws Exception {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 1: Registries, 8 Forge Mixins & Chemical Reaction API ===");

        qa.check("s1.mod_mhera_loaded", ModList.get().isLoaded("mhera"), "mhera loaded");
        qa.check("s1.mod_avera_loaded", ModList.get().isLoaded("avera"), "avera loaded");
        qa.check("s1.mod_avera_qa_loaded", ModList.get().isLoaded("avera_qa"), "avera_qa loaded");

        // All 10 machines: block, item, BE, menu, crafting recipe
        for (String path : AveraConstants.ALL_MACHINE_PATHS) {
            ResourceLocation id = new ResourceLocation(AveraConstants.MOD_ID, path);
            boolean hasRecipe = level.getRecipeManager().byKey(id).isPresent();
            qa.check(
                    "s1.machine_" + path,
                    ForgeRegistries.BLOCKS.containsKey(id)
                            && ForgeRegistries.ITEMS.containsKey(id)
                            && ForgeRegistries.BLOCK_ENTITY_TYPES.containsKey(id)
                            && ForgeRegistries.MENU_TYPES.containsKey(id)
                            && hasRecipe,
                    id + " (recipe=" + hasRecipe + ")");
        }

        // All 4 fluids: source, flowing, block, FluidType, named cell (64), bucket (1)
        for (FluidProperties props : AveraConstants.ALL_FLUIDS) {
            ResourceLocation fluidId = new ResourceLocation(props.id());
            ResourceLocation flowId = new ResourceLocation(props.flowingId());
            ResourceLocation cellId = new ResourceLocation(props.cellId());
            ResourceLocation bucketId = new ResourceLocation(props.bucketId());
            Item cellItem = ForgeRegistries.ITEMS.getValue(cellId);
            Item bucketItem = ForgeRegistries.ITEMS.getValue(bucketId);
            qa.check(
                    "s1.fluid_" + props.path(),
                    ForgeRegistries.FLUIDS.containsKey(fluidId)
                            && ForgeRegistries.FLUIDS.containsKey(flowId)
                            && ForgeRegistries.BLOCKS.containsKey(fluidId)
                            && ForgeRegistries.FLUID_TYPES.get().containsKey(fluidId)
                            && cellItem instanceof AveraNamedCellItem
                            && new ItemStack(cellItem).getMaxStackSize() == 64
                            && bucketItem != null
                            && new ItemStack(bucketItem).getMaxStackSize() == 1,
                    props.id());
        }

        // Materials, 4 molds, bomb + entity, 11 BOSS seals
        qa.check(
                "s1.materials_and_bomb",
                !ForgeRegistries.ITEMS.containsKey(
                                new ResourceLocation("avera:divine_crystal_wafer"))
                        && ForgeRegistries.ITEMS.containsKey(
                                new ResourceLocation(AveraConstants.DIVINE_CRYSTAL_DUST_ID))
                        && ForgeRegistries.ITEMS.containsKey(
                                new ResourceLocation(AveraConstants.UNSTABLE_MANA_BOMB_ID))
                        && new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get()).getMaxStackSize()
                                == 16
                        && ForgeRegistries.ENTITY_TYPES.containsKey(
                                new ResourceLocation(AveraConstants.UNSTABLE_MANA_BOMB_ID)),
                "no duplicate wafer, dust, bomb (stack 16) & entity registered");

        for (String moldPath : AveraConstants.ALL_MOLD_PATHS) {
            ResourceLocation id = new ResourceLocation(AveraConstants.MOD_ID, moldPath);
            qa.check(
                    "s1.mold_" + moldPath,
                    ForgeRegistries.ITEMS.getValue(id) instanceof MoldItem,
                    id.toString());
        }
        int sealCount = 0;
        for (String sealPath : AveraConstants.ALL_BOSS_SEAL_PATHS) {
            ResourceLocation id = new ResourceLocation(AveraConstants.MOD_ID, sealPath);
            if (ForgeRegistries.ITEMS.containsKey(id)) {
                sealCount++;
            }
        }
        qa.checkEquals("s1.boss_seals_count", 11, sealCount);

        // Java Enchantment subclasses: avera:arcane_strike & avera:decay
        Enchantment arcane =
                ForgeRegistries.ENCHANTMENTS.getValue(
                        new ResourceLocation(AveraConstants.ARCANE_STRIKE_ID));
        Enchantment decay =
                ForgeRegistries.ENCHANTMENTS.getValue(
                        new ResourceLocation(AveraConstants.DECAY_ID));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        qa.check(
                "s1.enchantments_registered_and_exclusive",
                arcane != null
                        && decay != null
                        && arcane.getMaxLevel() == 3
                        && decay.getMaxLevel() == 3
                        && !arcane.isDiscoverable()
                        && !arcane.isTradeable()
                        && !arcane.isAllowedOnBooks()
                        && !arcane.canApplyAtEnchantingTable(sword)
                        && arcane.canEnchant(sword)
                        && !decay.isDiscoverable()
                        && !decay.isTradeable()
                        && !decay.isAllowedOnBooks()
                        && !decay.canApplyAtEnchantingTable(sword)
                        && decay.canEnchant(sword)
                        && arcane.isCompatibleWith(decay)
                        && decay.isCompatibleWith(arcane),
                "arcane_strike & decay max=3, non-discoverable/tradeable/book, coexisting");

        // Chemical Reaction Pool public API (zero Mixin)
        List<ChemicalReactionRecipe> chemAll = ChemicalReactionRecipes.all();
        ChemicalReactionRecipe unstableChem =
                chemAll.stream()
                        .filter(r -> "avera:chemical_reaction/unstable_mana".equals(r.id()))
                        .findFirst()
                        .orElse(null);
        ChemicalReactionRecipe healingChem =
                chemAll.stream()
                        .filter(r -> "avera:chemical_reaction/healing_hot_spring".equals(r.id()))
                        .findFirst()
                        .orElse(null);
        qa.check(
                "s1.chemical_reaction_unstable_mana",
                unstableChem != null
                        && unstableChem.requiresFluidExpansion()
                        && unstableChem.fluidInputs().size() == 3
                        && unstableChem.fluidOutputs().size() == 1
                        && AveraConstants.UNSTABLE_MANA_ID.equals(
                                unstableChem.fluidOutputs().get(0).fluidId())
                        && unstableChem.fluidOutputs().get(0).amountMb() == 1000,
                "found=" + (unstableChem != null) + ", totalChem=" + chemAll.size());
        qa.check(
                "s1.chemical_reaction_healing_hot_spring",
                healingChem != null
                        && healingChem.fluidOutputs().size() == 1
                        && AveraConstants.HEALING_HOT_SPRING_ID.equals(
                                healingChem.fluidOutputs().get(0).fluidId())
                        && healingChem.fluidOutputs().get(0).amountMb() == 1000,
                "found=" + (healingChem != null));

        // Zero-Mixin contract verification
        qa.check(
                "s1.api_zero_mixins",
                Advera.class.getClassLoader().getResource("avera.mixins.json") == null
                        && Advera.class.getClassLoader().getResource("avera.refmap.json") == null,
                "avera.mixins.json and avera.refmap.json absent");

        // ProcessingMachine public dynamic recipe API: minecraft:shulker_shell -> 2x
        // mhera:obsidian_dust
        ProcessingMachine.Recipe shulkerMac =
                ProcessingMachine.recipe("macerator", "minecraft:shulker_shell");
        qa.check(
                "s1.api_processing_recipes_find",
                shulkerMac != null
                        && "mhera:obsidian_dust".equals(shulkerMac.output())
                        && shulkerMac.outputCount() == 2,
                "shulkerMac=" + shulkerMac);
        List<ProcessingMachine.Recipe> allMac = ProcessingMachine.allRecipes("macerator");
        boolean allContainsShulker =
                allMac.stream()
                        .anyMatch(
                                r ->
                                        "minecraft:shulker_shell".equals(r.input())
                                                && "mhera:obsidian_dust".equals(r.output())
                                                && r.outputCount() == 2);
        qa.check(
                "s1.api_processing_recipes_all",
                allContainsShulker,
                "macerator total recipes=" + allMac.size());

        // WorkshopRecipeRegistry public dynamic recipe API: centrifuge injections
        List<WorkshopRecipe> centrifugeRecipes =
                WorkshopRecipeRegistry.recipesFor(WorkshopRecipeRegistry.CENTRIFUGE);
        boolean hasAveraCentrifuge =
                centrifugeRecipes.stream()
                        .anyMatch(r -> r.id().contains("cen_nether_star"));
        qa.check(
                "s1.api_workshop_recipes_centrifuge",
                hasAveraCentrifuge,
                "centrifuge total recipes=" + centrifugeRecipes.size());

        // CellFamily + CellPlatform public API for all 4 fluids
        Item emptyMheraCellItem =
                ForgeRegistries.ITEMS.getValue(new ResourceLocation("mhera", "fluid_cell"));
        qa.check("s1.mhera_fluid_cell_exists", emptyMheraCellItem != null, "mhera:fluid_cell");
        for (FluidProperties props : AveraConstants.ALL_FLUIDS) {
            Fluid fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(props.id()));
            ItemStack emptyCell = new ItemStack(emptyMheraCellItem, 1);
            ItemStack filled =
                    AveraCellHelper.withContents(
                            emptyCell, new FluidStack(fluid, CellFamily.CAPACITY));
            ResourceLocation filledKey = ForgeRegistries.ITEMS.getKey(filled.getItem());
            FluidStack readBack = AveraCellHelper.readContents(filled);
            CellFamily.Contents tpContents = CellPlatform.contents(filled);
            ItemStack remainder = CellPlatform.emptyRemainder(filled);
            ResourceLocation remKey = ForgeRegistries.ITEMS.getKey(remainder.getItem());

            qa.check(
                    "s1.api_cell_retype_" + props.path(),
                    filled.getItem() instanceof AveraNamedCellItem
                            && props.cellId().equals(String.valueOf(filledKey))
                            && filled.getMaxStackSize() == 64
                            && readBack.getAmount() == CellFamily.CAPACITY
                            && readBack.getFluid().isSame(fluid)
                            && tpContents != null
                            && tpContents.amount() == CellFamily.CAPACITY
                            && props.id().equals(tpContents.id())
                            && CellPlatform.containsFluid(filled)
                            && "mhera:fluid_cell".equals(String.valueOf(remKey))
                            && !CellPlatform.containsFluid(remainder)
                            && AveraCellHelper.readContents(remainder).isEmpty(),
                    "retyped=" + filledKey + ", remainder=" + remKey);
        }

        // Native Machinera 4.0.0 empty-cell protection: named cell reports containsFluid == true
        ItemStack filledNamedCell = new ItemStack(AveraRegistries.INORGANIC_MANA_CELL.get(), 1);
        qa.check(
                "s1.api_filled_cell_protected",
                CellPlatform.containsFluid(filledNamedCell)
                        && !CellFamily.isEmptyShell(AveraConstants.INORGANIC_MANA_PROPS.cellId()),
                "filled named cell recognized as non-empty cell by Machinera");

        // CableConnectable public API: glass_fibre_cable visually connects to mana_fluid_generator
        Block cableBlock =
                ForgeRegistries.BLOCKS.getValue(new ResourceLocation("mhera", "glass_fibre_cable"));
        qa.check("s1.mhera_cable_exists", cableBlock != null, "mhera:glass_fibre_cable");
        qa.check(
                "s1.api_cable_connectable_interface",
                AveraRegistries.MANA_FLUID_GENERATOR_BLOCK.get() instanceof CableConnectable genConn
                        && genConn.connectsCable(
                                AveraRegistries.MANA_FLUID_GENERATOR_BLOCK
                                        .get()
                                        .defaultBlockState(),
                                Direction.WEST)
                        && AveraRegistries.SOLAR_MANA_CONVERTER_BLOCK.get()
                                instanceof CableConnectable solarConn
                        && !solarConn.connectsCable(
                                AveraRegistries.SOLAR_MANA_CONVERTER_BLOCK
                                        .get()
                                        .defaultBlockState(),
                                Direction.WEST),
                "CableConnectable electric=true, nonElectric=false");
        level.setBlock(
                s1GenPos,
                AveraRegistries.MANA_FLUID_GENERATOR_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        level.setBlock(s1CablePos, cableBlock.defaultBlockState(), Block.UPDATE_ALL);
        BlockState updatedCable =
                level.getBlockState(s1CablePos)
                        .updateShape(
                                Direction.WEST,
                                level.getBlockState(s1GenPos),
                                level,
                                s1CablePos,
                                s1GenPos);
        level.setBlock(s1CablePos, updatedCable, Block.UPDATE_ALL);
        qa.check(
                "s1.api_cable_block_connects",
                updatedCable.hasProperty(BlockStateProperties.WEST)
                        && updatedCable.getValue(BlockStateProperties.WEST),
                "cable WEST arm connected to mana_fluid_generator");
    }

    // -------------------------------------------------------------------------
    // SCENARIO 2: 4 Fluids World Behavior
    // -------------------------------------------------------------------------

    private void setupScenario2(ServerLevel level) {
        AveraQaMod.LOGGER.info("[avera-qa] === Scenario 2: 4 Fluids World Behavior ===");

        // 4 separate 2x2 walled stone basins with diagonal source blocks -> verify NO infinite source
        Block[] fluidBlocks = {
            AveraRegistries.INORGANIC_MANA_BLOCK.get(),
            AveraRegistries.ORGANIC_MANA_BLOCK.get(),
            AveraRegistries.UNSTABLE_MANA_BLOCK.get(),
            AveraRegistries.HEALING_HOT_SPRING_BLOCK.get()
        };
        for (int i = 0; i < 4; i++) {
            BlockPos origin = s2BasinOrigins[i];
            buildWalledBasin(level, origin, 2, 2);
            // Place diagonal sources at (0,0) and (1,1); leave (1,0) and (0,1) air
            level.setBlock(origin, fluidBlocks[i].defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(1, 0, 1), fluidBlocks[i].defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(1, 0, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(0, 0, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }

        // Unstable mana burn pool (1x1 tall walled so Pig stays inside with real AI ticking)
        buildTallPool(level, s2UnstablePool);
        level.setBlock(
                s2UnstablePool,
                AveraRegistries.UNSTABLE_MANA_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        s2BurnPig = EntityType.PIG.create(level);
        s2BurnPig.moveTo(
                s2UnstablePool.getX() + 0.5,
                s2UnstablePool.getY() + 0.1,
                s2UnstablePool.getZ() + 0.5,
                0,
                0);
        s2BurnPig.setPersistenceRequired();
        level.addFreshEntity(s2BurnPig);
        s2BurnInitialHp = s2BurnPig.getHealth();

        // Healing hot spring friendly pool (Sheep with low HP + Poison + Wither)
        buildTallPool(level, s2HealingFriendlyPool);
        level.setBlock(
                s2HealingFriendlyPool,
                AveraRegistries.HEALING_HOT_SPRING_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        s2HealSheep = EntityType.SHEEP.create(level);
        s2HealSheep.moveTo(
                s2HealingFriendlyPool.getX() + 0.5,
                s2HealingFriendlyPool.getY() + 0.1,
                s2HealingFriendlyPool.getZ() + 0.5,
                0,
                0);
        s2HealSheep.setPersistenceRequired();
        s2HealSheep.setHealth(4.0F);
        s2HealSheep.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 0));
        s2HealSheep.addEffect(new MobEffectInstance(MobEffects.WITHER, 400, 0));
        level.addFreshEntity(s2HealSheep);

        // Healing hot spring hostile pool (Zombie with helmet, low HP)
        buildTallPool(level, s2HealingHostilePool);
        level.setBlock(
                s2HealingHostilePool,
                AveraRegistries.HEALING_HOT_SPRING_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        s2HealZombie = EntityType.ZOMBIE.create(level);
        s2HealZombie.moveTo(
                s2HealingHostilePool.getX() + 0.5,
                s2HealingHostilePool.getY() + 0.1,
                s2HealingHostilePool.getZ() + 0.5,
                0,
                0);
        s2HealZombie.setPersistenceRequired();
        s2HealZombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        s2HealZombie.setHealth(10.0F);
        level.addFreshEntity(s2HealZombie);
    }

    private void tickScenario2Wait(ServerLevel level) {
        if (stageTicks < 50) {
            return;
        }
        String[] fluidNames = {
            "inorganic_mana", "organic_mana", "unstable_mana", "healing_hot_spring"
        };
        for (int i = 0; i < 4; i++) {
            BlockPos origin = s2BasinOrigins[i];
            boolean c1 = level.getFluidState(origin.offset(1, 0, 0)).isSource();
            boolean c2 = level.getFluidState(origin.offset(0, 0, 1)).isSource();
            qa.check(
                    "s2.no_infinite_source_" + fluidNames[i],
                    !c1 && !c2,
                    "corner1Source=" + c1 + ", corner2Source=" + c2);
        }

        qa.check(
                "s2.unstable_mana_burns_entity",
                s2BurnPig != null && s2BurnPig.getHealth() < s2BurnInitialHp,
                "initialHp="
                        + s2BurnInitialHp
                        + ", afterHp="
                        + (s2BurnPig != null ? s2BurnPig.getHealth() : -1)
                        + ", removed="
                        + (s2BurnPig != null && s2BurnPig.isRemoved()));

        qa.check(
                "s2.healing_spring_heals_and_cleanses_friendly",
                s2HealSheep != null
                        && s2HealSheep.isAlive()
                        && s2HealSheep.getHealth() > 4.0F
                        && s2HealSheep.hasEffect(MobEffects.REGENERATION)
                        && !s2HealSheep.hasEffect(MobEffects.POISON)
                        && !s2HealSheep.hasEffect(MobEffects.WITHER),
                "sheepHp="
                        + (s2HealSheep != null ? s2HealSheep.getHealth() : -1)
                        + ", regen="
                        + (s2HealSheep != null && s2HealSheep.hasEffect(MobEffects.REGENERATION))
                        + ", poison="
                        + (s2HealSheep != null && s2HealSheep.hasEffect(MobEffects.POISON))
                        + ", wither="
                        + (s2HealSheep != null && s2HealSheep.hasEffect(MobEffects.WITHER)));

        qa.check(
                "s2.healing_spring_never_heals_hostile_zombie",
                s2HealZombie != null
                        && s2HealZombie.isAlive()
                        && s2HealZombie.getHealth() <= 10.0F
                        && !s2HealZombie.hasEffect(MobEffects.REGENERATION),
                "zombieHp="
                        + (s2HealZombie != null ? s2HealZombie.getHealth() : -1)
                        + ", regen="
                        + (s2HealZombie != null && s2HealZombie.hasEffect(MobEffects.REGENERATION)));

        // Clean up Scenario 2 entities
        if (s2BurnPig != null) s2BurnPig.discard();
        if (s2HealSheep != null) s2HealSheep.discard();
        if (s2HealZombie != null) s2HealZombie.discard();

        advance(Stage.S3_CONVERTERS_SETUP);
    }

    // -------------------------------------------------------------------------
    // SCENARIO 3: Solar & Thermal Converters + Machinera HU Pull
    // -------------------------------------------------------------------------

    private void setupScenario3(ServerLevel level) {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 3: Solar & Thermal Converters + HU Pull ===");
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setDayTime(1000L);
        level.setWeatherParameters(100000, 0, false, false);

        // Solar Mana Converter open to sky with 1x ender_pearl (T2: 60 inorg + 60 org, 240t)
        level.setBlock(
                s3SolarPos,
                AveraRegistries.SOLAR_MANA_CONVERTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        SolarManaConverterBlockEntity solar =
                (SolarManaConverterBlockEntity) level.getBlockEntity(s3SolarPos);
        qa.check("s3.solar_be_created", solar != null, "solar BE at " + s3SolarPos);
        solar.inventory()
                .setStackInSlot(
                        SolarManaConverterBlockEntity.SLOT_INPUT,
                        new ItemStack(Items.ENDER_PEARL, 1));

        // Thermal Mana Converter adjacent to mhera:solid_heat_generator facing EAST into converter
        level.setBlock(
                s3ThermalPos,
                AveraRegistries.THERMAL_MANA_CONVERTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ThermalManaConverterBlockEntity thermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(s3ThermalPos);
        qa.check("s3.thermal_be_created", thermal != null, "thermal BE at " + s3ThermalPos);
        thermal.inventory()
                .setStackInSlot(
                        ThermalManaConverterBlockEntity.SLOT_INPUT,
                        new ItemStack(Items.ENDER_PEARL, 1));

        Block solidHeatBlock =
                ForgeRegistries.BLOCKS.getValue(
                        new ResourceLocation("mhera", "solid_heat_generator"));
        qa.check("s3.mhera_solid_heat_exists", solidHeatBlock != null, "mhera:solid_heat_generator");
        BlockState heaterState =
                solidHeatBlock.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        level.setBlock(s3HeaterPos, heaterState, Block.UPDATE_ALL);
        BlockEntity heaterBe = level.getBlockEntity(s3HeaterPos);
        qa.check("s3.mhera_solid_heat_be", heaterBe != null, "solid heat generator BE");
        IItemHandler heaterInv =
                heaterBe.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
        qa.check("s3.mhera_solid_heat_inv", heaterInv != null, "solid heat generator item handler");
        heaterInv.insertItem(0, new ItemStack(Items.COAL, 16), false);
    }

    private void tickScenario3Wait(ServerLevel level) {
        ThermalManaConverterBlockEntity thermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(s3ThermalPos);
        SolarManaConverterBlockEntity solar =
                (SolarManaConverterBlockEntity) level.getBlockEntity(s3SolarPos);
        if (thermal != null) {
            s3MaxObservedHeatRate = Math.max(s3MaxObservedHeatRate, thermal.lastHeatRate());
        }

        boolean solarDone =
                solar != null
                        && solar.inorganicTank().getFluidAmount() >= 60
                        && solar.organicTank().getFluidAmount() >= 60;
        boolean thermalDone =
                thermal != null
                        && thermal.inorganicTank().getFluidAmount() >= 72
                        && thermal.organicTank().getFluidAmount() >= 72;

        if (!solarDone || !thermalDone) {
            if (stageTicks > 340) {
                throw new AssertionError(
                        "Scenario 3 converters timed out: solar="
                                + (solar != null
                                        ? solar.inorganicTank().getFluidAmount()
                                                + "/"
                                                + solar.organicTank().getFluidAmount()
                                                + " sun="
                                                + solar.hasSunlight()
                                        : "null")
                                + ", thermal="
                                + (thermal != null
                                        ? thermal.inorganicTank().getFluidAmount()
                                                + "/"
                                                + thermal.organicTank().getFluidAmount()
                                                + " maxHeatRate="
                                                + s3MaxObservedHeatRate
                                        : "null"));
            }
            return;
        }

        qa.check("s3.solar_has_sunlight", solar.hasSunlight(), "daylight unobstructed");
        qa.checkEquals("s3.solar_inorganic_mb", 60, solar.inorganicTank().getFluidAmount());
        qa.checkEquals("s3.solar_organic_mb", 60, solar.organicTank().getFluidAmount());
        qa.check(
                "s3.thermal_pulled_hu_from_mhera",
                s3MaxObservedHeatRate > 0,
                "maxObservedHeatRate=" + s3MaxObservedHeatRate + " HU/t");
        qa.checkEquals(
                "s3.thermal_inorganic_tier2_bonus_mb", 72, thermal.inorganicTank().getFluidAmount());
        qa.checkEquals(
                "s3.thermal_organic_tier2_bonus_mb", 72, thermal.organicTank().getFluidAmount());

        // Per-face fluid routing verification on Forge (default facing NORTH: LEFT=EAST, RIGHT=WEST, BACK=SOUTH)
        solar.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        solar.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        solar.setFaceFluidOutput(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        IFluidHandler solarLeft =
                solar.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).orElse(null);
        IFluidHandler solarRight =
                solar.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElse(null);
        IFluidHandler solarBack =
                solar.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.SOUTH).orElse(null);
        qa.check(
                "s3.solar_face_routing_capabilities",
                solarLeft != null
                        && solarLeft.getTanks() == 1
                        && solarLeft.drain(
                                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .isEmpty()
                        && solarLeft.drain(
                                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .getAmount()
                                == 10
                        && solarRight != null
                        && solarRight.getTanks() == 1
                        && solarRight.drain(
                                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .isEmpty()
                        && solarRight.drain(
                                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .getAmount()
                                == 10
                        && solarBack == null,
                "left=" + solarLeft + ", right=" + solarRight + ", back=" + solarBack);
        solar.resetFluidRouting();

        thermal.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        thermal.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        thermal.setFaceFluidOutput(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        IFluidHandler thermalLeft =
                thermal.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).orElse(null);
        IFluidHandler thermalRight =
                thermal.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElse(null);
        IFluidHandler thermalBack =
                thermal.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.SOUTH)
                        .orElse(null);
        qa.check(
                "s3.thermal_face_routing_capabilities",
                thermalLeft != null
                        && thermalLeft.getTanks() == 1
                        && thermalLeft.drain(
                                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .isEmpty()
                        && thermalLeft.drain(
                                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .getAmount()
                                == 10
                        && thermalRight != null
                        && thermalRight.getTanks() == 1
                        && thermalRight.drain(
                                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .isEmpty()
                        && thermalRight.drain(
                                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 10),
                                        IFluidHandler.FluidAction.SIMULATE)
                                .getAmount()
                                == 10
                        && thermalBack == null,
                "left=" + thermalLeft + ", right=" + thermalRight + ", back=" + thermalBack);
        thermal.resetFluidRouting();

        advance(Stage.S4_GENERATOR_SETUP);
    }

    // -------------------------------------------------------------------------
    // SCENARIO 4: Dual-Resonance Mana Fluid Generator + FE Grid
    // -------------------------------------------------------------------------

    private void setupScenario4(ServerLevel level) {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 4: Dual-Resonance Mana Fluid Generator + FE Grid ===");

        level.setBlock(
                s4GenPos,
                AveraRegistries.MANA_FLUID_GENERATOR_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        Block cableBlock =
                ForgeRegistries.BLOCKS.getValue(new ResourceLocation("mhera", "glass_fibre_cable"));
        level.setBlock(s4CablePos, cableBlock.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                s4ConsumerPos,
                AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);

        ManaFluidGeneratorBlockEntity gen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(s4GenPos);
        qa.check("s4.generator_be_created", gen != null, "generator BE at " + s4GenPos);

        // Reject unstable_mana and healing_hot_spring
        IFluidHandler fh = gen.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElse(null);
        qa.check("s4.generator_fluid_cap", fh != null, "IFluidHandler present");
        int rejUnstable =
                fh.fill(
                        new FluidStack(AveraRegistries.UNSTABLE_MANA.get(), 1000),
                        IFluidHandler.FluidAction.EXECUTE);
        int rejHealing =
                fh.fill(
                        new FluidStack(AveraRegistries.HEALING_HOT_SPRING.get(), 1000),
                        IFluidHandler.FluidAction.EXECUTE);
        qa.checkEquals("s4.reject_unstable_mana", 0, rejUnstable);
        qa.checkEquals("s4.reject_healing_hot_spring", 0, rejHealing);

        // Fill inorganic + organic mana for DUAL_RESONANCE (1,440 FE/t)
        int filledInorg =
                fh.fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 2000),
                        IFluidHandler.FluidAction.EXECUTE);
        int filledOrg =
                fh.fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 1000),
                        IFluidHandler.FluidAction.EXECUTE);
        qa.checkEquals("s4.accept_inorganic_mana", 2000, filledInorg);
        qa.checkEquals("s4.accept_organic_mana", 1000, filledOrg);
    }

    private void tickScenario4Wait(ServerLevel level) {
        ManaFluidGeneratorBlockEntity gen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(s4GenPos);
        HighVoltageExecutionerBlockEntity consumer =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(s4ConsumerPos);
        if (gen != null
                && gen.engine().getActiveMode() == ManaGeneratorMode.DUAL_RESONANCE
                && gen.lastOutputFe() == 1440) {
            s4SawDualResonance360 = true;
        }
        if (stageTicks < 25) {
            return;
        }
        qa.check(
                "s4.dual_resonance_1440_fe_per_tick",
                s4SawDualResonance360,
                "activeMode="
                        + gen.engine().getActiveMode()
                        + ", lastOutputFe="
                        + gen.lastOutputFe());
        qa.check(
                "s4.both_fluids_consumed",
                gen.inorganicTank().getFluidAmount() < 2000
                        && gen.organicTank().getFluidAmount() < 1000,
                "inorg="
                        + gen.inorganicTank().getFluidAmount()
                        + ", org="
                        + gen.organicTank().getFluidAmount());
        qa.check(
                "s4.fe_delivered_over_mhera_grid",
                consumer != null && consumer.storedFe() > 1000.0,
                "consumerStoredFe=" + (consumer != null ? consumer.storedFe() : -1));

        advance(Stage.S5_FABRICATION_SETUP);
    }

    // -------------------------------------------------------------------------
    // SCENARIO 5: Mold Press + Caster + Assembler + NBT Stripping & Fragile Mold
    // -------------------------------------------------------------------------

    private void setupScenario5(ServerLevel level) {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 5: Mold Press, Caster, Assembler, NBT Strip & Fragile Mold ===");

        // 1) Mold Press #1: Enchanted + renamed + custom-NBT diamond helmet -> clean infinite mold
        level.setBlock(
                s5PressHelmetPos,
                AveraRegistries.MOLD_PRESS_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        MoldPressBlockEntity pressHelmet =
                (MoldPressBlockEntity) level.getBlockEntity(s5PressHelmetPos);
        pressHelmet.receive(AveraConstants.MOLD_PRESS_FE_BUFFER);
        pressHelmet
                .inventory()
                .setStackInSlot(MoldPressBlockEntity.SLOT_CLAY, new ItemStack(Items.CLAY_BALL, 16));
        ItemStack fancyHelmet = new ItemStack(Items.DIAMOND_HELMET);
        fancyHelmet.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        fancyHelmet.setHoverName(Component.literal("Boss Relic Helmet"));
        fancyHelmet.getOrCreateTag().putString("SecretLeak", "DO_NOT_COPY");
        pressHelmet.inventory().setStackInSlot(MoldPressBlockEntity.SLOT_TEMPLATE, fancyHelmet);

        // 2) Mold Press #2: Totem of Undying -> fragile casting mold (maxUses=4)
        level.setBlock(
                s5PressTotemPos,
                AveraRegistries.MOLD_PRESS_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        MoldPressBlockEntity pressTotem =
                (MoldPressBlockEntity) level.getBlockEntity(s5PressTotemPos);
        pressTotem.receive(AveraConstants.MOLD_PRESS_FE_BUFFER);
        pressTotem
                .inventory()
                .setStackInSlot(MoldPressBlockEntity.SLOT_CLAY, new ItemStack(Items.CLAY_BALL, 16));
        pressTotem
                .inventory()
                .setStackInSlot(
                        MoldPressBlockEntity.SLOT_TEMPLATE,
                        new ItemStack(Items.TOTEM_OF_UNDYING, 1));

        // 3) Moldless Mana Caster: divine_crystal_dust (energy_crystal x1, silicon_dioxide_dust x2, gold_plate x2)
        level.setBlock(
                s5CasterMoldlessPos,
                AveraRegistries.MANA_CASTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaCasterBlockEntity casterMoldless =
                (ManaCasterBlockEntity) level.getBlockEntity(s5CasterMoldlessPos);
        casterMoldless.receive(AveraConstants.FABRICATOR_FE_BUFFER);
        casterMoldless
                .inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 1000),
                        IFluidHandler.FluidAction.EXECUTE);
        casterMoldless
                .organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 1000),
                        IFluidHandler.FluidAction.EXECUTE);
        casterMoldless.inventory().setStackInSlot(1, mheraItem("energy_crystal", 1));
        casterMoldless.inventory().setStackInSlot(2, mheraItem("silicon_dioxide_dust", 2));
        casterMoldless.inventory().setStackInSlot(3, mheraItem("gold_plate", 2));

        // 4) Mana Assembler: supply_experience_bottle (glass_bottle x2, lapis_dust x2)
        level.setBlock(
                s5AssemblerPos,
                AveraRegistries.MANA_ASSEMBLER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaAssemblerBlockEntity assembler =
                (ManaAssemblerBlockEntity) level.getBlockEntity(s5AssemblerPos);
        assembler.receive(AveraConstants.FABRICATOR_FE_BUFFER);
        assembler
                .inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 500),
                        IFluidHandler.FluidAction.EXECUTE);
        assembler
                .organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 500),
                        IFluidHandler.FluidAction.EXECUTE);
        assembler.inventory().setStackInSlot(1, new ItemStack(Items.GLASS_BOTTLE, 2));
        assembler.inventory().setStackInSlot(2, mheraItem("lapis_dust", 2));

        // 5) BUG-04 regression: Mana Caster directly above a vanilla Hopper with upgrades
        level.setBlock(s5HopperBelowPos, Blocks.HOPPER.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                s5CasterHopperPos,
                AveraRegistries.MANA_CASTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaCasterBlockEntity casterHopper =
                (ManaCasterBlockEntity) level.getBlockEntity(s5CasterHopperPos);
        casterHopper.receive(AveraConstants.FABRICATOR_FE_BUFFER);
        casterHopper
                .inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 2000),
                        IFluidHandler.FluidAction.EXECUTE);
        casterHopper
                .organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 2000),
                        IFluidHandler.FluidAction.EXECUTE);
        casterHopper.inventory().setStackInSlot(1, mheraItem("energy_crystal", 1));
        casterHopper.inventory().setStackInSlot(2, mheraItem("silicon_dioxide_dust", 2));
        casterHopper.inventory().setStackInSlot(3, mheraItem("gold_plate", 2));
        casterHopper.inventory().setStackInSlot(5, mheraItem("overclocker_upgrade", 2));
    }

    private void tickScenario5WaitMolds(ServerLevel level) {
        MoldPressBlockEntity pressHelmet =
                (MoldPressBlockEntity) level.getBlockEntity(s5PressHelmetPos);
        MoldPressBlockEntity pressTotem =
                (MoldPressBlockEntity) level.getBlockEntity(s5PressTotemPos);
        ItemStack helmetMold = pressHelmet.inventory().getStackInSlot(MoldPressBlockEntity.SLOT_OUTPUT);
        ItemStack totemMold = pressTotem.inventory().getStackInSlot(MoldPressBlockEntity.SLOT_OUTPUT);
        if (helmetMold.isEmpty() || totemMold.isEmpty()) {
            if (stageTicks > 240) {
                throw new AssertionError("Scenario 5 mold press timed out");
            }
            return;
        }

        // Verify helmet template was NOT consumed and kept all its NBT/enchantments
        ItemStack templateAfter =
                pressHelmet.inventory().getStackInSlot(MoldPressBlockEntity.SLOT_TEMPLATE);
        qa.check(
                "s5.mold_press_does_not_consume_template",
                !templateAfter.isEmpty()
                        && templateAfter.is(Items.DIAMOND_HELMET)
                        && templateAfter.getCount() == 1
                        && EnchantmentHelper.getItemEnchantmentLevel(
                                        Enchantments.ALL_DAMAGE_PROTECTION, templateAfter)
                                == 4
                        && templateAfter.hasCustomHoverName(),
                "template intact with Protection IV & custom name");

        // Verify clay consumed = 4 (16 -> 12)
        qa.checkEquals(
                "s5.mold_press_clay_consumed",
                12,
                pressHelmet.inventory().getStackInSlot(MoldPressBlockEntity.SLOT_CLAY).getCount());

        // Verify produced mold stripped ALL enchantments, custom name, and custom NBT
        Optional<MoldBlueprint> helmetBp = MoldItem.readBlueprint(helmetMold);
        CompoundTag moldTag = helmetMold.getTag();
        qa.check(
                "s5.mold_press_strips_all_nbt_and_enchantments",
                helmetBp.isPresent()
                        && "minecraft:diamond_helmet".equals(helmetBp.get().targetItemId())
                        && helmetBp.get().category() == MoldCategory.CASTING
                        && helmetBp.get().durabilityKind() == MoldDurabilityKind.INFINITE
                        && moldTag != null
                        && moldTag.getAllKeys().size() == 1
                        && moldTag.contains(MoldItem.NBT_BLUEPRINT)
                        && !helmetMold.isEnchanted()
                        && !helmetMold.hasCustomHoverName(),
                "moldTagKeys=" + (moldTag != null ? moldTag.getAllKeys() : "null"));

        // Verify fragile totem mold created with maxUses=4, remainingUses=4
        Optional<MoldBlueprint> totemBp = MoldItem.readBlueprint(totemMold);
        qa.check(
                "s5.fragile_mold_imprinted",
                totemMold.is(AveraRegistries.FRAGILE_CASTING_MOLD.get())
                        && totemBp.isPresent()
                        && "minecraft:totem_of_undying".equals(totemBp.get().targetItemId())
                        && totemBp.get().durabilityKind() == MoldDurabilityKind.FRAGILE_ARTIFACT
                        && totemBp.get().maxUses() == 4
                        && totemBp.get().remainingUses() == 4,
                "totemBp=" + totemBp);

        // Place Mana Caster #2 with fragile totem mold + 4 overclockers so 1200t -> 288t
        level.setBlock(
                s5CasterFragilePos,
                AveraRegistries.MANA_CASTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaCasterBlockEntity casterFragile =
                (ManaCasterBlockEntity) level.getBlockEntity(s5CasterFragilePos);
        casterFragile.receive(AveraConstants.FABRICATOR_FE_BUFFER);
        casterFragile
                .inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
        casterFragile
                .organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
        casterFragile
                .inventory()
                .setStackInSlot(ManaCasterBlockEntity.SLOT_MOLD, totemMold.copy());
        casterFragile.inventory().setStackInSlot(1, mheraItem("gold_plate", 4));
        casterFragile.inventory().setStackInSlot(2, mheraItem("emerald_dust", 4));
        casterFragile.inventory().setStackInSlot(3, mheraItem("advanced_circuit", 1));
        casterFragile.inventory().setStackInSlot(5, mheraItem("overclocker_upgrade", 4));

        advance(Stage.S5_FABRICATION_WAIT_PRODUCTS);
    }

    private void tickScenario5WaitProducts(ServerLevel level) {
        ManaCasterBlockEntity casterFragile =
                (ManaCasterBlockEntity) level.getBlockEntity(s5CasterFragilePos);
        ManaCasterBlockEntity casterMoldless =
                (ManaCasterBlockEntity) level.getBlockEntity(s5CasterMoldlessPos);
        ManaAssemblerBlockEntity assembler =
                (ManaAssemblerBlockEntity) level.getBlockEntity(s5AssemblerPos);
        ManaCasterBlockEntity casterHopper =
                (ManaCasterBlockEntity) level.getBlockEntity(s5CasterHopperPos);
        HopperBlockEntity hopperBelow =
                (HopperBlockEntity) level.getBlockEntity(s5HopperBelowPos);

        // Keep overclocked casters powered while running
        casterFragile.receive(2000.0);
        casterHopper.receive(2000.0);

        ItemStack waferOut = casterMoldless.inventory().getStackInSlot(4);
        ItemStack xpOut = assembler.inventory().getStackInSlot(5);
        ItemStack totemOut = casterFragile.inventory().getStackInSlot(4);
        int hopperDivineCount = 0;
        boolean hopperHasWrongItem = false;
        for (int i = 0; i < hopperBelow.getContainerSize(); i++) {
            ItemStack s = hopperBelow.getItem(i);
            if (!s.isEmpty()) {
                if (s.is(AveraRegistries.DIVINE_CRYSTAL_DUST.get())) {
                    hopperDivineCount += s.getCount();
                } else {
                    hopperHasWrongItem = true;
                }
            }
        }

        if (waferOut.isEmpty() || xpOut.isEmpty() || totemOut.isEmpty() || hopperDivineCount < 4) {
            if (stageTicks > 400) {
                throw new AssertionError(
                        "Scenario 5 fabricators timed out: wafer="
                                + waferOut
                                + ", xp="
                                + xpOut
                                + ", totem="
                                + totemOut
                                + ", hopperDivine="
                                + hopperDivineCount
                                + ", hopperWrong="
                                + hopperHasWrongItem
                                + ", fragileProgress="
                                + casterFragile.engine().getProgressTicks());
            }
            return;
        }

        qa.check(
                "s5.bug04_hopper_under_caster_extracts_only_output",
                !hopperHasWrongItem
                        && hopperDivineCount == 4
                        && casterHopper.inventory().getStackInSlot(4).isEmpty()
                        && casterHopper.inventory().getStackInSlot(5).getCount() == 2,
                "hopperDivine="
                        + hopperDivineCount
                        + ", wrongItem="
                        + hopperHasWrongItem
                        + ", upgradesLeft="
                        + casterHopper.inventory().getStackInSlot(5).getCount());

        // Verify role-gated ITEM_HANDLER & MachineAccess contracts on MoldPress & ManaCaster
        MoldPressBlockEntity pressHelmet =
                (MoldPressBlockEntity) level.getBlockEntity(s5PressHelmetPos);
        IItemHandler pressDown =
                pressHelmet.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElse(null);
        boolean pressExtractedInputOrTemplate = false;
        if (pressDown != null) {
            for (int i = 0; i < pressDown.getSlots(); i++) {
                ItemStack sim = pressDown.extractItem(i, 64, true);
                if (!sim.isEmpty() && !sim.is(AveraRegistries.CASTING_MOLD.get())) {
                    pressExtractedInputOrTemplate = true;
                }
            }
        }
        qa.check(
                "s5.bug04_mold_press_protects_clay_template_upgrades",
                pressDown != null && pressDown.getSlots() == 2 && !pressExtractedInputOrTemplate,
                "pressSlots=" + (pressDown != null ? pressDown.getSlots() : -1));

        // Verify casterFragile protects mold (slot 0) and upgrades (slots 5..8), and respects
        // MachineAccess.Mode.BLOCKED
        IItemHandler casterDown =
                casterFragile
                        .getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN)
                        .orElse(null);
        boolean casterExposedMoldOrUpgrade = false;
        if (casterDown != null) {
            for (int i = 0; i < casterDown.getSlots(); i++) {
                ItemStack sim = casterDown.extractItem(i, 64, true);
                if (!sim.isEmpty() && !sim.is(Items.TOTEM_OF_UNDYING)) {
                    casterExposedMoldOrUpgrade = true;
                }
            }
        }
        boolean blockedDown =
                MachineAccess.set(casterFragile, 1, MachineAccess.Mode.BLOCKED.ordinal());
        boolean capHiddenWhenBlocked =
                !casterFragile
                        .getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN)
                        .isPresent();
        MachineAccess.set(casterFragile, 1, MachineAccess.Mode.FULL.ordinal());
        qa.check(
                "s5.bug04_caster_protects_mold_upgrades_and_machine_access",
                casterDown != null
                        && casterDown.getSlots() == 4
                        && !casterExposedMoldOrUpgrade
                        && blockedDown
                        && capHiddenWhenBlocked,
                "slots="
                        + (casterDown != null ? casterDown.getSlots() : -1)
                        + ", capHiddenWhenBlocked="
                        + capHiddenWhenBlocked);

        qa.check(
                "s5.caster_moldless_divine_crystal_dust",
                waferOut.is(AveraRegistries.DIVINE_CRYSTAL_DUST.get()) && waferOut.getCount() == 4,
                "output=" + waferOut);
        qa.check(
                "s5.assembler_experience_bottle",
                xpOut.is(Items.EXPERIENCE_BOTTLE) && xpOut.getCount() == 2,
                "output=" + xpOut);
        qa.check(
                "s5.caster_fragile_totem_output",
                totemOut.is(Items.TOTEM_OF_UNDYING) && totemOut.getCount() == 1,
                "output=" + totemOut);

        ItemStack moldAfter =
                casterFragile.inventory().getStackInSlot(ManaCasterBlockEntity.SLOT_MOLD);
        Optional<MoldBlueprint> bpAfter = MoldItem.readBlueprint(moldAfter);
        qa.check(
                "s5.fragile_mold_decremented_uses",
                bpAfter.isPresent()
                        && bpAfter.get().maxUses() == 4
                        && bpAfter.get().remainingUses() == 3,
                "remainingUses=" + bpAfter.map(MoldBlueprint::remainingUses).orElse(-1));

        advance(Stage.S6_EXECUTIONER_SETUP);
    }

    // -------------------------------------------------------------------------
    // SCENARIO 6: High-Voltage Executioner (Fluid Harvest & Loot Drop + Safety)
    // -------------------------------------------------------------------------

    private void setupScenario6(ServerLevel level) {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 6: High-Voltage Executioner (Fluid & Loot Modes) ===");

        // Build enclosed 3x3x2 cage above s6ExecPos with roof so mobs stay in zone and don't burn
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(
                        s6ExecPos.offset(dx, 0, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
                level.setBlock(
                        s6ExecPos.offset(dx, 3, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
                boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int dy = 1; dy <= 2; dy++) {
                    level.setBlock(
                            s6ExecPos.offset(dx, dy, dz),
                            border
                                    ? Blocks.GLASS.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_ALL);
                }
            }
        }

        level.setBlock(
                s6ExecPos,
                AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        HighVoltageExecutionerBlockEntity exec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(s6ExecPos);
        exec.receive(AveraConstants.EXECUTIONER_FE_BUFFER);
        exec.toggleMode(); // LOOT_DROP -> FLUID_HARVEST
        qa.checkEquals("s6.exec_mode_fluid_harvest", ExecutionMode.FLUID_HARVEST, exec.mode());

        // Spawn tamed Wolf (MUST be spared)
        s6TamedWolf = EntityType.WOLF.create(level);
        s6TamedWolf.moveTo(
                s6ExecPos.getX() - 0.3, s6ExecPos.getY() + 1.0, s6ExecPos.getZ() + 0.5, 0, 0);
        s6TamedWolf.setTame(true);
        s6TamedWolf.setOwnerUUID(UUID.randomUUID());
        s6TamedWolf.setNoAi(true);
        s6TamedWolf.setPersistenceRequired();
        level.addFreshEntity(s6TamedWolf);

        // Spawn Villager (in #avera:executioner_blacklist -> MUST be spared)
        s6Villager = EntityType.VILLAGER.create(level);
        s6Villager.moveTo(
                s6ExecPos.getX() + 1.3, s6ExecPos.getY() + 1.0, s6ExecPos.getZ() + 0.5, 0, 0);
        s6Villager.setNoAi(true);
        s6Villager.setPersistenceRequired();
        level.addFreshEntity(s6Villager);

        // Spawn Zombie with guaranteed drop -> in FLUID_HARVEST mode drops MUST be cancelled!
        s6FluidZombie = EntityType.ZOMBIE.create(level);
        s6FluidZombie.moveTo(
                s6ExecPos.getX() + 0.5, s6ExecPos.getY() + 1.0, s6ExecPos.getZ() + 0.5, 0, 0);
        s6FluidZombie.setNoAi(true);
        s6FluidZombie.setPersistenceRequired();
        s6FluidZombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        s6FluidZombie.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
        level.addFreshEntity(s6FluidZombie);
    }

    private void tickScenario6WaitFluid(ServerLevel level) {
        if (s6FluidZombie.isAlive()) {
            if (stageTicks > 100) {
                throw new AssertionError(
                        "Scenario 6 FLUID_HARVEST zombie still alive hp=" + s6FluidZombie.getHealth());
            }
            return;
        }
        HighVoltageExecutionerBlockEntity exec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(s6ExecPos);
        int expectedTotal = ExecutionerEngine.computeTotalFluidYieldMb(20.0);
        int totalFluid =
                exec.inorganicTank().getFluidAmount() + exec.organicTank().getFluidAmount();
        qa.checkEquals("s6.fluid_harvest_nonlinear_yield", expectedTotal, totalFluid);

        // Assert drops were cancelled in FLUID_HARVEST mode (neither in world nor in loot slots)
        AABB cageBox = new AABB(s6ExecPos).inflate(2.5, 3.0, 2.5);
        List<ItemEntity> groundDrops = level.getEntitiesOfClass(ItemEntity.class, cageBox);
        int lootSlotItems = 0;
        for (int i = 0; i < HighVoltageExecutionerBlockEntity.LOOT_SLOTS; i++) {
            lootSlotItems += exec.inventory().getStackInSlot(i).getCount();
        }
        qa.check(
                "s6.fluid_harvest_drops_cancelled",
                groundDrops.isEmpty() && lootSlotItems == 0,
                "groundDrops=" + groundDrops.size() + ", lootSlotItems=" + lootSlotItems);

        qa.check(
                "s6.fluid_harvest_spares_tamed_wolf",
                s6TamedWolf.isAlive() && s6TamedWolf.getHealth() == s6TamedWolf.getMaxHealth(),
                "wolfHp=" + s6TamedWolf.getHealth());
        qa.check(
                "s6.fluid_harvest_spares_villager",
                s6Villager.isAlive() && s6Villager.getHealth() == s6Villager.getMaxHealth(),
                "villagerHp=" + s6Villager.getHealth());

        // Switch to LOOT_DROP mode with Looting III and spawn a second Zombie with guaranteed iron sword
        exec.toggleMode();
        exec.setLootingLevel(3);
        qa.checkEquals("s6.exec_mode_loot_drop", ExecutionMode.LOOT_DROP, exec.mode());
        qa.checkEquals("s6.exec_looting_level", 3, exec.lootingLevel());

        s6LootZombie = EntityType.ZOMBIE.create(level);
        s6LootZombie.moveTo(
                s6ExecPos.getX() + 0.5, s6ExecPos.getY() + 1.0, s6ExecPos.getZ() + 0.5, 0, 0);
        s6LootZombie.setNoAi(true);
        s6LootZombie.setPersistenceRequired();
        s6LootZombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        s6LootZombie.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
        level.addFreshEntity(s6LootZombie);

        advance(Stage.S6_EXECUTIONER_WAIT_LOOT);
    }

    private void tickScenario6WaitLoot(ServerLevel level) {
        if (s6LootZombie.isAlive()) {
            if (stageTicks > 100) {
                throw new AssertionError(
                        "Scenario 6 LOOT_DROP zombie still alive hp=" + s6LootZombie.getHealth());
            }
            return;
        }
        HighVoltageExecutionerBlockEntity exec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(s6ExecPos);
        boolean capturedIronSword = false;
        int totalCaptured = 0;
        for (int i = 0; i < HighVoltageExecutionerBlockEntity.LOOT_SLOTS; i++) {
            ItemStack s = exec.inventory().getStackInSlot(i);
            if (!s.isEmpty()) {
                totalCaptured += s.getCount();
                if (s.is(Items.IRON_SWORD)) {
                    capturedIronSword = true;
                }
            }
        }
        qa.check(
                "s6.loot_drop_captured_in_internal_slots",
                capturedIronSword && totalCaptured >= 1,
                "capturedIronSword=" + capturedIronSword + ", totalCaptured=" + totalCaptured);
        qa.check(
                "s6.loot_drop_spares_tamed_wolf_and_villager",
                s6TamedWolf.isAlive()
                        && s6TamedWolf.getHealth() == s6TamedWolf.getMaxHealth()
                        && s6Villager.isAlive()
                        && s6Villager.getHealth() == s6Villager.getMaxHealth(),
                "wolf & villager intact");

        s6TamedWolf.discard();
        s6Villager.discard();
        advance(Stage.S7_QUENCHER_SETUP);
    }

    // -------------------------------------------------------------------------
    // SCENARIO 7: Quencher + Arcane Strike & Decay Combat Hooks
    // -------------------------------------------------------------------------

    private void setupScenario7(ServerLevel level) {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 7: Mana Quencher & Arcane Strike / Decay Combat ===");

        level.setBlock(
                s7QuencherPos,
                AveraRegistries.MANA_QUENCHER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaQuencherBlockEntity quencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(s7QuencherPos);
        quencher.receive(AveraConstants.QUENCHER_FE_BUFFER);
        quencher
                .inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 8000),
                        IFluidHandler.FluidAction.EXECUTE);
        quencher
                .organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 8000),
                        IFluidHandler.FluidAction.EXECUTE);
        quencher.inventory()
                .setStackInSlot(
                        ManaQuencherBlockEntity.SLOT_WEAPON, new ItemStack(Items.DIAMOND_SWORD));
        qa.checkEquals(
                "s7.quencher_default_arcane_strike",
                QuenchEnchantmentKind.ARCANE_STRIKE,
                quencher.targetKind());
    }

    private void tickScenario7WaitArcane(ServerLevel level) {
        ManaQuencherBlockEntity quencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(s7QuencherPos);
        ItemStack sword = quencher.inventory().getStackInSlot(ManaQuencherBlockEntity.SLOT_WEAPON);
        int arcaneLv =
                EnchantmentHelper.getItemEnchantmentLevel(
                        AveraRegistries.ARCANE_STRIKE.get(), sword);
        if (arcaneLv < 1) {
            if (stageTicks > 240) {
                throw new AssertionError("Scenario 7 Arcane Strike Lv1 quenching timed out");
            }
            return;
        }
        qa.checkEquals("s7.quencher_arcane_strike_lv1", 1, arcaneLv);
        qa.checkEquals(
                "s7.quencher_inorg_after_lv1", 6000, quencher.inorganicTank().getFluidAmount());
        qa.checkEquals(
                "s7.quencher_org_after_lv1", 6000, quencher.organicTank().getFluidAmount());

        // BUG-04 regression: Quencher must refuse extracting weapon below maxLevel (Lv1 < Lv3)
        IItemHandler quenchDown =
                quencher.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElse(null);
        qa.check(
                "s7.bug04_quencher_blocks_unfinished_extract",
                quenchDown != null
                        && quenchDown.getSlots() == 1
                        && quenchDown.extractItem(0, 1, true).isEmpty(),
                "slots=" + (quenchDown != null ? quenchDown.getSlots() : -1));

        // Toggle to DECAY and quench Lv1 onto the same sword
        quencher.toggleTargetKind();
        qa.checkEquals("s7.quencher_toggled_decay", QuenchEnchantmentKind.DECAY, quencher.targetKind());
        advance(Stage.S7_QUENCHER_WAIT_DECAY);
    }

    private void tickScenario7WaitDecay(ServerLevel level) {
        ManaQuencherBlockEntity quencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(s7QuencherPos);
        ItemStack sword = quencher.inventory().getStackInSlot(ManaQuencherBlockEntity.SLOT_WEAPON);
        int decayLv =
                EnchantmentHelper.getItemEnchantmentLevel(AveraRegistries.DECAY.get(), sword);
        if (decayLv < 1) {
            if (stageTicks > 240) {
                throw new AssertionError("Scenario 7 Decay Lv1 quenching timed out");
            }
            return;
        }
        int arcaneLv =
                EnchantmentHelper.getItemEnchantmentLevel(
                        AveraRegistries.ARCANE_STRIKE.get(), sword);
        qa.check(
                "s7.quencher_arcane_and_decay_coexist",
                arcaneLv == 1 && decayLv == 1,
                "arcane=" + arcaneLv + ", decay=" + decayLv);
        advance(Stage.S7_COMBAT_VERIFY);
    }

    private void runScenario7Combat(ServerLevel level) {
        ManaQuencherBlockEntity quencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(s7QuencherPos);
        ItemStack quenchedSword =
                quencher.inventory().getStackInSlot(ManaQuencherBlockEntity.SLOT_WEAPON).copy();

        FakePlayer attacker = FakePlayerFactory.get(level, QA_ATTACKER_PROFILE);
        attacker.setPos(s7ArenaPos.getX() + 0.5, s7ArenaPos.getY(), s7ArenaPos.getZ() + 0.5);

        // Control hit with plain diamond sword
        Zombie control = EntityType.ZOMBIE.create(level);
        control.moveTo(s7ArenaPos.getX() + 1.5, s7ArenaPos.getY(), s7ArenaPos.getZ() + 0.5, 0, 0);
        control.setNoAi(true);
        control.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        level.addFreshEntity(control);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        float controlBefore = control.getHealth();
        control.hurt(DamageSource.playerAttack(attacker), 10.0F);
        float controlDamage = controlBefore - control.getHealth();

        // Quenched hit with Arcane Strike Lv1 (+20% armor-bypassing magic) + Decay Lv1 (80t Wither I)
        Zombie target = EntityType.ZOMBIE.create(level);
        target.moveTo(s7ArenaPos.getX() + 2.5, s7ArenaPos.getY(), s7ArenaPos.getZ() + 0.5, 0, 0);
        target.setNoAi(true);
        target.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        level.addFreshEntity(target);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, quenchedSword);
        float targetBefore = target.getHealth();
        target.hurt(DamageSource.playerAttack(attacker), 10.0F);
        float quenchedDamage = targetBefore - target.getHealth();
        attacker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        qa.check(
                "s7.combat_recursion_guard_released",
                !RecursionGuard.ARCANE_STRIKE.isActive(),
                "RecursionGuard.ARCANE_STRIKE inactive after hit");
        qa.check(
                "s7.combat_arcane_strike_bonus_magic_damage",
                quenchedDamage > controlDamage + 1.5F,
                String.format(
                        "controlDmg=%.2f, quenchedDmg=%.2f (bonus=%.2f)",
                        controlDamage, quenchedDamage, quenchedDamage - controlDamage));
        MobEffectInstance wither = target.getEffect(MobEffects.WITHER);
        qa.check(
                "s7.combat_decay_applies_80t_wither_I",
                wither != null && wither.getAmplifier() == 0 && wither.getDuration() >= 78 && wither.getDuration() <= 80,
                "wither="
                        + (wither != null
                                ? "amp=" + wither.getAmplifier() + ", dur=" + wither.getDuration()
                                : "none"));

        control.discard();
        target.discard();
    }

    // -------------------------------------------------------------------------
    // SCENARIO 8: Bomb Maker + Bomb Detonation + Enchantment Upgrader + Persist
    // -------------------------------------------------------------------------

    private void setupScenario8(ServerLevel level) {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Scenario 8: Bomb Maker, Mana Bomb & Enchantment Upgrader ===");

        // 1) Mana Bomb Maker
        level.setBlock(
                s8BombMakerPos,
                AveraRegistries.MANA_BOMB_MAKER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaBombMakerBlockEntity bombMaker =
                (ManaBombMakerBlockEntity) level.getBlockEntity(s8BombMakerPos);
        bombMaker.receive(AveraConstants.BOMB_MAKER_FE_BUFFER);
        bombMaker
                .unstableTank()
                .fill(
                        new FluidStack(AveraRegistries.UNSTABLE_MANA.get(), 1000),
                        IFluidHandler.FluidAction.EXECUTE);

        // 2) Unstable Mana Bomb detonation arena (fragile glass + dirt blocks -> 0 block breakage)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(
                        s8BombCenterPos.offset(dx, -1, dz),
                        Blocks.DIRT.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
        }
        level.setBlock(
                s8BombCenterPos.offset(1, 0, 0),
                Blocks.GLASS.defaultBlockState(),
                Block.UPDATE_ALL);
        level.setBlock(
                s8BombCenterPos.offset(-1, 0, 0),
                Blocks.GLASS.defaultBlockState(),
                Block.UPDATE_ALL);

        s8BombZombie = EntityType.ZOMBIE.create(level);
        s8BombZombie.moveTo(
                s8BombCenterPos.getX() + 0.5,
                s8BombCenterPos.getY(),
                s8BombCenterPos.getZ() + 1.2,
                0,
                0);
        s8BombZombie.setNoAi(true);
        s8BombZombie.setPersistenceRequired();
        s8BombZombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        level.addFreshEntity(s8BombZombie);

        s8BombWolf = EntityType.WOLF.create(level);
        s8BombWolf.moveTo(
                s8BombCenterPos.getX() + 0.5,
                s8BombCenterPos.getY(),
                s8BombCenterPos.getZ() - 1.2,
                0,
                0);
        s8BombWolf.setTame(true);
        s8BombWolf.setOwnerUUID(UUID.randomUUID());
        s8BombWolf.setNoAi(true);
        s8BombWolf.setPersistenceRequired();
        level.addFreshEntity(s8BombWolf);

        UnstableManaBombEntity bomb =
                new UnstableManaBombEntity(
                        level,
                        s8BombCenterPos.getX() + 0.5,
                        s8BombCenterPos.getY() + 0.6,
                        s8BombCenterPos.getZ() + 0.5);
        bomb.setDeltaMovement(0.0, -0.5, 0.0);
        level.addFreshEntity(bomb);

        // 2b) Dispenser firing Unstable Mana Bomb facing EAST -> zombie at +2 -> glass wall at +3
        for (int dx = 0; dx <= 3; dx++) {
            level.setBlock(
                    s8BombDispenserPos.offset(dx, -1, 0),
                    Blocks.STONE.defaultBlockState(),
                    Block.UPDATE_ALL);
            if (dx >= 1 && dx <= 2) {
                level.setBlock(
                        s8BombDispenserPos.east(dx),
                        Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL);
                level.setBlock(
                        s8BombDispenserPos.east(dx).above(),
                        Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
        }
        level.setBlock(
                s8BombDispenserPos.east(3), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                s8BombDispenserPos.east(3).above(),
                Blocks.GLASS.defaultBlockState(),
                Block.UPDATE_ALL);
        level.setBlock(
                s8BombDispenserPos,
                Blocks.DISPENSER
                        .defaultBlockState()
                        .setValue(DispenserBlock.FACING, Direction.EAST),
                Block.UPDATE_ALL);
        DispenserBlockEntity s8Dispenser =
                (DispenserBlockEntity) level.getBlockEntity(s8BombDispenserPos);
        s8Dispenser.setItem(0, new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get(), 2));
        s8DispenserZombie = EntityType.ZOMBIE.create(level);
        s8DispenserZombie.moveTo(
                s8BombDispenserPos.getX() + 2.4,
                s8BombDispenserPos.getY(),
                s8BombDispenserPos.getZ() + 0.5,
                0,
                0);
        s8DispenserZombie.setNoAi(true);
        s8DispenserZombie.setPersistenceRequired();
        s8DispenserZombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        s8DispenserZombieHpBefore = s8DispenserZombie.getHealth();
        level.addFreshEntity(s8DispenserZombie);
        level.setBlock(
                s8BombDispenserPos.above(),
                Blocks.REDSTONE_BLOCK.defaultBlockState(),
                Block.UPDATE_ALL);

        // 3) Mana Enchantment Upgrader: Sharpness V -> VI (overcap!), deny Mending/Arcane/Decay
        level.setBlock(
                s8UpgraderPos,
                AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaEnchantmentUpgraderBlockEntity upgrader =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(s8UpgraderPos);
        upgrader.receive(AveraConstants.UPGRADER_FE_BUFFER);
        upgrader
                .unstableTank()
                .fill(
                        new FluidStack(AveraRegistries.UNSTABLE_MANA.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
        upgrader.inventory()
                .setStackInSlot(
                        ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS,
                        mheraItem("lapis_dust", 16));

        ItemStack multiSword = new ItemStack(Items.DIAMOND_SWORD);
        Map<Enchantment, Integer> enchMap = new LinkedHashMap<>();
        enchMap.put(Enchantments.SHARPNESS, 5);
        enchMap.put(Enchantments.MENDING, 1);
        enchMap.put(AveraRegistries.ARCANE_STRIKE.get(), 1);
        enchMap.put(AveraRegistries.DECAY.get(), 1);
        EnchantmentHelper.setEnchantments(enchMap, multiSword);
        upgrader.inventory()
                .setStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET, multiSword);

        List<UpgradeQuote> quotes = upgrader.inspectTargetQuotes();
        UpgradeQuote sharpQ = findQuote(quotes, "minecraft:sharpness");
        UpgradeQuote mendingQ = findQuote(quotes, "minecraft:mending");
        UpgradeQuote arcaneQ = findQuote(quotes, AveraConstants.ARCANE_STRIKE_ID);
        UpgradeQuote decayQ = findQuote(quotes, AveraConstants.DECAY_ID);

        qa.check(
                "s8.upgrader_allows_sharpness_overcap",
                sharpQ != null
                        && sharpQ.allowed()
                        && sharpQ.targetLevel() == 6
                        && sharpQ.unstableManaMb() == 1000
                        && sharpQ.lapisDust() == 4,
                "sharpQ=" + sharpQ);
        qa.check(
                "s8.upgrader_denies_mending_arcane_decay",
                mendingQ != null
                        && !mendingQ.allowed()
                        && arcaneQ != null
                        && !arcaneQ.allowed()
                        && decayQ != null
                        && !decayQ.allowed(),
                "mending=" + mendingQ + ", arcane=" + arcaneQ + ", decay=" + decayQ);

        upgrader.requestStartUpgrade(AveraConstants.ARCANE_STRIKE_ID);
        qa.check(
                "s8.upgrader_refuses_arming_forbidden",
                !upgrader.isUpgradeArmed(),
                "armed=" + upgrader.isUpgradeArmed());

        upgrader.requestStartUpgrade("minecraft:sharpness");
        qa.check(
                "s8.upgrader_arms_sharpness_overcap",
                upgrader.isUpgradeArmed(),
                "armed=" + upgrader.isUpgradeArmed());

        // BUG-04 regression: Upgrader protects target gear & lapis from extraction, and both
        // BombMaker & Upgrader expose input-only fluid ports externally
        IItemHandler upgDown =
                upgrader.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElse(null);
        IFluidHandler upgFluidDown =
                upgrader.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.DOWN).orElse(null);
        IFluidHandler bombFluidDown =
                bombMaker
                        .getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.DOWN)
                        .orElse(null);
        qa.check(
                "s8.bug04_upgrader_and_bomb_maker_port_contracts",
                upgDown != null
                        && upgDown.getSlots() == 1
                        && upgDown.extractItem(0, 64, true).isEmpty()
                        && upgFluidDown != null
                        && upgFluidDown.drain(1000, IFluidHandler.FluidAction.SIMULATE).isEmpty()
                        && bombFluidDown != null
                        && bombFluidDown.drain(1000, IFluidHandler.FluidAction.SIMULATE).isEmpty(),
                "upgSlots=" + (upgDown != null ? upgDown.getSlots() : -1));
    }

    private void tickScenario8Wait(ServerLevel level) {
        if (!s8BombChecked && stageTicks >= 16) {
            boolean glassIntact =
                    level.getBlockState(s8BombCenterPos.offset(1, 0, 0)).is(Blocks.GLASS)
                            && level.getBlockState(s8BombCenterPos.offset(-1, 0, 0)).is(Blocks.GLASS)
                            && level.getBlockState(s8BombCenterPos.offset(0, -1, 0)).is(Blocks.DIRT);
            qa.check("s8.bomb_zero_block_breakage", glassIntact, "glass & dirt blocks intact");
            qa.check(
                    "s8.bomb_magic_damage_to_hostile",
                    !s8BombZombie.isAlive() || s8BombZombie.getHealth() < 5.0F,
                    "zombieAlive="
                            + s8BombZombie.isAlive()
                            + ", hp="
                            + s8BombZombie.getHealth());
            qa.check(
                    "s8.bomb_spares_tamed_wolf",
                    s8BombWolf.isAlive() && s8BombWolf.getHealth() == s8BombWolf.getMaxHealth(),
                    "wolfHp=" + s8BombWolf.getHealth());
            DispenserBlockEntity s8Dispenser =
                    (DispenserBlockEntity) level.getBlockEntity(s8BombDispenserPos);
            int remaining = s8Dispenser == null ? -1 : s8Dispenser.getItem(0).getCount();
            long droppedBombs =
                    level.getEntitiesOfClass(
                                    ItemEntity.class,
                                    new AABB(s8BombDispenserPos).inflate(6.0),
                                    e -> e.getItem().is(AveraRegistries.UNSTABLE_MANA_BOMB.get()))
                            .size();
            boolean dispGlassIntact =
                    level.getBlockState(s8BombDispenserPos.east(3)).is(Blocks.GLASS);
            boolean dispHostileDamaged =
                    !s8DispenserZombie.isAlive()
                            || s8DispenserZombie.getHealth() < s8DispenserZombieHpBefore - 5.0F;
            qa.check(
                    "s8.bomb_dispenser_fires_projectile_and_detonates",
                    remaining == 1 && droppedBombs == 0 && dispGlassIntact && dispHostileDamaged,
                    "remaining="
                            + remaining
                            + ", droppedBombs="
                            + droppedBombs
                            + ", glassIntact="
                            + dispGlassIntact
                            + ", zombieAlive="
                            + s8DispenserZombie.isAlive()
                            + ", hp="
                            + s8DispenserZombie.getHealth());
            if (s8BombZombie != null) s8BombZombie.discard();
            if (s8BombWolf != null) s8BombWolf.discard();
            if (s8DispenserZombie != null) s8DispenserZombie.discard();
            s8BombChecked = true;
        }

        ManaBombMakerBlockEntity bombMaker =
                (ManaBombMakerBlockEntity) level.getBlockEntity(s8BombMakerPos);
        if (!s8BombMakerChecked) {
            ItemStack bombOut =
                    bombMaker.inventory().getStackInSlot(ManaBombMakerBlockEntity.SLOT_OUTPUT);
            if (!bombOut.isEmpty()) {
                qa.check(
                        "s8.bomb_maker_produced_unstable_mana_bomb",
                        bombOut.is(AveraRegistries.UNSTABLE_MANA_BOMB.get())
                                && bombOut.getCount() >= 1
                                && bombMaker.unstableTank().getFluidAmount() <= 990,
                        "bombs="
                                + bombOut.getCount()
                                + ", tankMb="
                                + bombMaker.unstableTank().getFluidAmount());
                s8BombMakerChecked = true;
            }
        }

        ManaEnchantmentUpgraderBlockEntity upgrader =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(s8UpgraderPos);
        if (!s8UpgraderChecked) {
            ItemStack target =
                    upgrader.inventory()
                            .getStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET);
            int sharpLv =
                    EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, target);
            if (sharpLv >= 6) {
                qa.checkEquals("s8.upgrader_sharpness_overcapped_to_6", 6, sharpLv);
                qa.checkEquals(
                        "s8.upgrader_mending_unchanged",
                        1,
                        EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING, target));
                qa.checkEquals(
                        "s8.upgrader_arcane_unchanged",
                        1,
                        EnchantmentHelper.getItemEnchantmentLevel(
                                AveraRegistries.ARCANE_STRIKE.get(), target));
                qa.checkEquals(
                        "s8.upgrader_decay_unchanged",
                        1,
                        EnchantmentHelper.getItemEnchantmentLevel(
                                AveraRegistries.DECAY.get(), target));
                qa.checkEquals(
                        "s8.upgrader_consumed_1000mb_unstable_mana",
                        3000,
                        upgrader.unstableTank().getFluidAmount());
                qa.checkEquals(
                        "s8.upgrader_consumed_4_lapis_dust",
                        12,
                        upgrader.inventory()
                                .getStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS)
                                .getCount());
                s8UpgraderChecked = true;
            }
        }

        if (s8BombChecked && s8BombMakerChecked && s8UpgraderChecked) {
            advance(Stage.S8_PERSIST_WRITE_AND_HALT);
            return;
        }
        if (stageTicks > 300) {
            throw new AssertionError(
                    "Scenario 8 timed out: bomb="
                            + s8BombChecked
                            + ", bombMaker="
                            + s8BombMakerChecked
                            + ", upgrader="
                            + s8UpgraderChecked);
        }
    }

    // -------------------------------------------------------------------------
    // PERSISTENCE WRITE PHASE -> COLD RESTART -> READ PHASE
    // -------------------------------------------------------------------------

    private void runPersistWriteAndHalt(MinecraftServer server, ServerLevel level) throws Exception {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Persisting Populated Machines for Cold-Restart qaRead ===");

        // 1) Solar Mana Converter
        level.setBlock(
                pSolarPos,
                AveraRegistries.SOLAR_MANA_CONVERTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        SolarManaConverterBlockEntity pSolar =
                (SolarManaConverterBlockEntity) level.getBlockEntity(pSolarPos);
        pSolar.inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 1234),
                        IFluidHandler.FluidAction.EXECUTE);
        pSolar.organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 567),
                        IFluidHandler.FluidAction.EXECUTE);
        pSolar.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        pSolar.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        pSolar.setFaceFluidOutput(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);

        // 2) Thermal Mana Converter
        level.setBlock(
                pThermalPos,
                AveraRegistries.THERMAL_MANA_CONVERTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ThermalManaConverterBlockEntity pThermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(pThermalPos);
        pThermal.inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 2345),
                        IFluidHandler.FluidAction.EXECUTE);
        pThermal.organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 678),
                        IFluidHandler.FluidAction.EXECUTE);
        pThermal.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.ORGANIC);
        pThermal.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.INORGANIC);
        pThermal.setFaceFluidOutput(ConverterFluidRouting.FACE_UP, OutputMode.NONE);

        // 3) Mana Fluid Generator (redstone-suppressed so exact fluid & FE persist)
        level.setBlock(pGenRedstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                pGenPos,
                AveraRegistries.MANA_FLUID_GENERATOR_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaFluidGeneratorBlockEntity pGen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(pGenPos);
        pGen.inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 3456),
                        IFluidHandler.FluidAction.EXECUTE);
        pGen.organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 789),
                        IFluidHandler.FluidAction.EXECUTE);

        // 4) High-Voltage Executioner (redstone-suppressed, mode=FLUID_HARVEST, looting=2, tanks+FE+loot)
        level.setBlock(
                pExecRedstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                pExecPos,
                AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        HighVoltageExecutionerBlockEntity pExec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(pExecPos);
        pExec.receive(54321.0);
        pExec.toggleMode(); // FLUID_HARVEST
        pExec.setLootingLevel(2);
        pExec.inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 456),
                        IFluidHandler.FluidAction.EXECUTE);
        pExec.organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 654),
                        IFluidHandler.FluidAction.EXECUTE);
        pExec.insertLootDrop(new ItemStack(Items.ROTTEN_FLESH, 5));

        // 5) Mana Quencher (redstone-suppressed, targetKind=DECAY, quenched sword, tanks+FE)
        level.setBlock(
                pQuencherRedstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                pQuencherPos,
                AveraRegistries.MANA_QUENCHER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaQuencherBlockEntity pQuencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(pQuencherPos);
        pQuencher.receive(123456.0);
        pQuencher.toggleTargetKind(); // DECAY
        pQuencher
                .inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
        pQuencher
                .organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 3500),
                        IFluidHandler.FluidAction.EXECUTE);
        ItemStack quenchedSword =
                ((ManaQuencherBlockEntity) level.getBlockEntity(s7QuencherPos))
                        .inventory()
                        .getStackInSlot(ManaQuencherBlockEntity.SLOT_WEAPON)
                        .copy();
        pQuencher.inventory().setStackInSlot(ManaQuencherBlockEntity.SLOT_WEAPON, quenchedSword);

        // 6) Mana Bomb Maker (redstone-suppressed, unstable tank, bombs in output, FE)
        level.setBlock(
                pBombMakerRedstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                pBombMakerPos,
                AveraRegistries.MANA_BOMB_MAKER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaBombMakerBlockEntity pBomb =
                (ManaBombMakerBlockEntity) level.getBlockEntity(pBombMakerPos);
        pBomb.receive(8765.0);
        pBomb.unstableTank()
                .fill(
                        new FluidStack(AveraRegistries.UNSTABLE_MANA.get(), 990),
                        IFluidHandler.FluidAction.EXECUTE);
        pBomb.inventory()
                .setStackInSlot(
                        ManaBombMakerBlockEntity.SLOT_OUTPUT,
                        new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get(), 3));

        // 7) Mana Enchantment Upgrader (redstone-suppressed, Sharpness VI sword, lapis, unstable tank, FE)
        level.setBlock(
                pUpgraderRedstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                pUpgraderPos,
                AveraRegistries.MANA_ENCHANTMENT_UPGRADER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaEnchantmentUpgraderBlockEntity pUpgrader =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(pUpgraderPos);
        pUpgrader.receive(234567.0);
        pUpgrader
                .unstableTank()
                .fill(
                        new FluidStack(AveraRegistries.UNSTABLE_MANA.get(), 3000),
                        IFluidHandler.FluidAction.EXECUTE);
        ItemStack upgradedSword =
                ((ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(s8UpgraderPos))
                        .inventory()
                        .getStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET)
                        .copy();
        pUpgrader
                .inventory()
                .setStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET, upgradedSword);
        pUpgrader
                .inventory()
                .setStackInSlot(
                        ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS, mheraItem("lapis_dust", 12));
        pUpgrader.selectEnchantment("minecraft:sharpness");

        // 8) Mana Caster with fragile totem mold (remainingUses=3), tanks+FE
        level.setBlock(
                pCasterRedstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(
                pCasterPos,
                AveraRegistries.MANA_CASTER_BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        ManaCasterBlockEntity pCaster = (ManaCasterBlockEntity) level.getBlockEntity(pCasterPos);
        pCaster.receive(45678.0);
        pCaster.inorganicTank()
                .fill(
                        new FluidStack(AveraRegistries.INORGANIC_MANA.get(), 1500),
                        IFluidHandler.FluidAction.EXECUTE);
        pCaster.organicTank()
                .fill(
                        new FluidStack(AveraRegistries.ORGANIC_MANA.get(), 1500),
                        IFluidHandler.FluidAction.EXECUTE);
        ItemStack wornFragileMold =
                ((ManaCasterBlockEntity) level.getBlockEntity(s5CasterFragilePos))
                        .inventory()
                        .getStackInSlot(ManaCasterBlockEntity.SLOT_MOLD)
                        .copy();
        pCaster.inventory().setStackInSlot(ManaCasterBlockEntity.SLOT_MOLD, wornFragileMold);

        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("persist.solar.inorg", "1234");
        extra.put("persist.solar.org", "567");
        extra.put("persist.thermal.inorg", "2345");
        extra.put("persist.thermal.org", "678");
        extra.put("persist.gen.inorg", "3456");
        extra.put("persist.gen.org", "789");
        extra.put("persist.exec.fe", "54321");
        extra.put("persist.quencher.fe", "123456");
        extra.put("persist.bomb.fe", "8765");
        extra.put("persist.upgrader.fe", "234567");
        extra.put("persist.caster.fe", "45678");
        extra.put("persist.caster.fragileUses", "3");

        server.saveEverything(false, true, true);
        qa.writePassedReport(WRITE_REPORT, extra);
        AveraQaMod.LOGGER.info(
                "[avera-qa] Write phase COMPLETE ({} checks PASSED). Halting server for cold restart...",
                qa.passedCount());
        finished = true;
        advance(Stage.DONE);
        server.halt(false);
    }

    private void runReadVerifyAndHalt(MinecraftServer server, ServerLevel level) throws Exception {
        AveraQaMod.LOGGER.info(
                "[avera-qa] === Read Phase: Cold-Restart Persistence & Runtime Verification ===");
        qa.check("read.write_report_exists", Files.isRegularFile(WRITE_REPORT), WRITE_REPORT.toString());
        Properties prev = new Properties();
        try (Reader r = Files.newBufferedReader(WRITE_REPORT)) {
            prev.load(r);
        }
        qa.checkEquals("read.write_phase_passed", "PASSED", prev.getProperty("status"));

        // Verify Chemical Reaction Pool API & ProcessingMachine dynamic recipes active after cold
        // restart
        boolean chemActive =
                ChemicalReactionRecipes.all().stream()
                        .anyMatch(r -> "avera:chemical_reaction/unstable_mana".equals(r.id()));
        ProcessingMachine.Recipe shulkerMac =
                ProcessingMachine.recipe("macerator", "minecraft:shulker_shell");
        qa.check(
                "read.apis_active_after_restart",
                chemActive && shulkerMac != null && shulkerMac.outputCount() == 2,
                "chemActive=" + chemActive + ", shulkerMac=" + shulkerMac);

        // 1) Solar Mana Converter
        SolarManaConverterBlockEntity pSolar =
                (SolarManaConverterBlockEntity) level.getBlockEntity(pSolarPos);
        qa.check("read.solar_be_reloaded", pSolar != null, "pSolar at " + pSolarPos);
        qa.checkEquals("read.solar_inorg_mb", 1234, pSolar.inorganicTank().getFluidAmount());
        qa.checkEquals("read.solar_org_mb", 567, pSolar.organicTank().getFluidAmount());
        ConverterFluidRouting expectedSolarRouting = new ConverterFluidRouting();
        expectedSolarRouting.setMode(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        expectedSolarRouting.setMode(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        expectedSolarRouting.setMode(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        qa.checkEquals(
                "read.solar_fluid_routing",
                expectedSolarRouting.pack(),
                pSolar.packedFluidRouting());

        // 2) Thermal Mana Converter
        ThermalManaConverterBlockEntity pThermal =
                (ThermalManaConverterBlockEntity) level.getBlockEntity(pThermalPos);
        qa.check("read.thermal_be_reloaded", pThermal != null, "pThermal at " + pThermalPos);
        qa.checkEquals("read.thermal_inorg_mb", 2345, pThermal.inorganicTank().getFluidAmount());
        qa.checkEquals("read.thermal_org_mb", 678, pThermal.organicTank().getFluidAmount());
        ConverterFluidRouting expectedThermalRouting = new ConverterFluidRouting();
        expectedThermalRouting.setMode(ConverterFluidRouting.FACE_LEFT, OutputMode.ORGANIC);
        expectedThermalRouting.setMode(ConverterFluidRouting.FACE_RIGHT, OutputMode.INORGANIC);
        expectedThermalRouting.setMode(ConverterFluidRouting.FACE_UP, OutputMode.NONE);
        qa.checkEquals(
                "read.thermal_fluid_routing",
                expectedThermalRouting.pack(),
                pThermal.packedFluidRouting());

        // 3) Mana Fluid Generator
        ManaFluidGeneratorBlockEntity pGen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(pGenPos);
        qa.check("read.generator_be_reloaded", pGen != null, "pGen at " + pGenPos);
        qa.checkEquals("read.generator_inorg_mb", 3456, pGen.inorganicTank().getFluidAmount());
        qa.checkEquals("read.generator_org_mb", 789, pGen.organicTank().getFluidAmount());

        // 4) High-Voltage Executioner
        HighVoltageExecutionerBlockEntity pExec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(pExecPos);
        qa.check("read.executioner_be_reloaded", pExec != null, "pExec at " + pExecPos);
        qa.checkClose("read.executioner_fe", 54321.0, pExec.storedFe(), 1e-3);
        qa.checkEquals("read.executioner_mode", ExecutionMode.FLUID_HARVEST, pExec.mode());
        qa.checkEquals("read.executioner_looting", 2, pExec.lootingLevel());
        qa.checkEquals("read.executioner_inorg_mb", 456, pExec.inorganicTank().getFluidAmount());
        qa.checkEquals("read.executioner_org_mb", 654, pExec.organicTank().getFluidAmount());
        qa.checkEquals("read.executioner_loot_count", 5, pExec.inventory().getStackInSlot(0).getCount());

        // 5) Mana Quencher
        ManaQuencherBlockEntity pQuencher =
                (ManaQuencherBlockEntity) level.getBlockEntity(pQuencherPos);
        qa.check("read.quencher_be_reloaded", pQuencher != null, "pQuencher at " + pQuencherPos);
        qa.checkClose("read.quencher_fe", 123456.0, pQuencher.storedFe(), 1e-3);
        qa.checkEquals("read.quencher_target_kind", QuenchEnchantmentKind.DECAY, pQuencher.targetKind());
        qa.checkEquals("read.quencher_inorg_mb", 4000, pQuencher.inorganicTank().getFluidAmount());
        qa.checkEquals("read.quencher_org_mb", 3500, pQuencher.organicTank().getFluidAmount());
        ItemStack reloadedQuenched =
                pQuencher.inventory().getStackInSlot(ManaQuencherBlockEntity.SLOT_WEAPON);
        qa.check(
                "read.quencher_sword_enchantments_persisted",
                EnchantmentHelper.getItemEnchantmentLevel(
                                        AveraRegistries.ARCANE_STRIKE.get(), reloadedQuenched)
                                == 1
                        && EnchantmentHelper.getItemEnchantmentLevel(
                                        AveraRegistries.DECAY.get(), reloadedQuenched)
                                == 1,
                "reloaded sword has Arcane Strike 1 & Decay 1");

        // 6) Mana Bomb Maker
        ManaBombMakerBlockEntity pBomb =
                (ManaBombMakerBlockEntity) level.getBlockEntity(pBombMakerPos);
        qa.check("read.bomb_maker_be_reloaded", pBomb != null, "pBomb at " + pBombMakerPos);
        qa.checkClose("read.bomb_maker_fe", 8765.0, pBomb.storedFe(), 1e-3);
        qa.checkEquals("read.bomb_maker_tank_mb", 990, pBomb.unstableTank().getFluidAmount());
        ItemStack reloadedBombs =
                pBomb.inventory().getStackInSlot(ManaBombMakerBlockEntity.SLOT_OUTPUT);
        qa.check(
                "read.bomb_maker_output_persisted",
                reloadedBombs.is(AveraRegistries.UNSTABLE_MANA_BOMB.get())
                        && reloadedBombs.getCount() == 3,
                "bombs=" + reloadedBombs);

        // 7) Mana Enchantment Upgrader
        ManaEnchantmentUpgraderBlockEntity pUpgrader =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(pUpgraderPos);
        qa.check("read.upgrader_be_reloaded", pUpgrader != null, "pUpgrader at " + pUpgraderPos);
        qa.checkClose("read.upgrader_fe", 234567.0, pUpgrader.storedFe(), 1e-3);
        qa.checkEquals("read.upgrader_tank_mb", 3000, pUpgrader.unstableTank().getFluidAmount());
        qa.checkEquals("read.upgrader_selected_enchant", "minecraft:sharpness", pUpgrader.selectedEnchantId());
        ItemStack reloadedUpgraded =
                pUpgrader.inventory().getStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET);
        qa.checkEquals(
                "read.upgrader_sharpness_vi_persisted",
                6,
                EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, reloadedUpgraded));
        qa.checkEquals(
                "read.upgrader_lapis_persisted",
                12,
                pUpgrader
                        .inventory()
                        .getStackInSlot(ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS)
                        .getCount());

        // 8) Mana Caster with worn fragile mold (remainingUses=3)
        ManaCasterBlockEntity pCaster = (ManaCasterBlockEntity) level.getBlockEntity(pCasterPos);
        qa.check("read.caster_be_reloaded", pCaster != null, "pCaster at " + pCasterPos);
        qa.checkClose("read.caster_fe", 45678.0, pCaster.storedFe(), 1e-3);
        qa.checkEquals("read.caster_inorg_mb", 1500, pCaster.inorganicTank().getFluidAmount());
        qa.checkEquals("read.caster_org_mb", 1500, pCaster.organicTank().getFluidAmount());
        ItemStack reloadedMold = pCaster.inventory().getStackInSlot(ManaCasterBlockEntity.SLOT_MOLD);
        Optional<MoldBlueprint> reloadedBp = MoldItem.readBlueprint(reloadedMold);
        qa.check(
                "read.caster_fragile_mold_persisted",
                reloadedBp.isPresent()
                        && "minecraft:totem_of_undying".equals(reloadedBp.get().targetItemId())
                        && reloadedBp.get().maxUses() == 4
                        && reloadedBp.get().remainingUses() == 3,
                "reloadedBp=" + reloadedBp);

        qa.writePassedReport(READ_REPORT, Map.of());
        AveraQaMod.LOGGER.info(
                "[avera-qa] Read phase COMPLETE ({} checks PASSED). Halting server...",
                qa.passedCount());
        finished = true;
        advance(Stage.DONE);
        server.halt(false);
    }

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------

    private static void buildWalledBasin(ServerLevel level, BlockPos origin, int width, int depth) {
        for (int dx = -1; dx <= width; dx++) {
            for (int dz = -1; dz <= depth; dz++) {
                level.setBlock(
                        origin.offset(dx, -1, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
                boolean wall = dx == -1 || dx == width || dz == -1 || dz == depth;
                level.setBlock(
                        origin.offset(dx, 0, dz),
                        wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
        }
    }

    private static void buildTallPool(ServerLevel level, BlockPos origin) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(
                        origin.offset(dx, -1, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
                boolean wall = dx != 0 || dz != 0;
                for (int dy = 0; dy <= 2; dy++) {
                    level.setBlock(
                            origin.offset(dx, dy, dz),
                            wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_ALL);
                }
                level.setBlock(
                        origin.offset(dx, 3, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
        }
    }

    private static ItemStack mheraItem(String path, int count) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("mhera", path));
        if (item == null || item == Items.AIR) {
            throw new AssertionError("Missing required Machinera item: mhera:" + path);
        }
        return new ItemStack(item, count);
    }

    private static UpgradeQuote findQuote(List<UpgradeQuote> quotes, String enchantId) {
        for (UpgradeQuote q : quotes) {
            if (enchantId.equals(q.enchantId())) {
                return q;
            }
        }
        return null;
    }
}
