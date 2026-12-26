package com.advera.avera.qa;

import com.advera.avera.AveraRegistries;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.mana.ConverterFluidRouting;
import com.advera.avera.common.mana.ConverterFluidRouting.OutputMode;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.quench.QuenchEnchantmentKind;
import com.advera.avera.item.MoldItem;
import com.advera.avera.item.UnstableManaBombEntity;
import com.advera.avera.machine.AbstractFabricatorBlockEntity;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import com.advera.avera.machine.ManaBombMakerBlockEntity;
import com.advera.avera.machine.ManaCasterBlockEntity;
import com.advera.avera.machine.ManaEnchantmentUpgraderBlockEntity;
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.machine.ManaQuencherBlockEntity;
import com.advera.avera.machine.MoldPressBlockEntity;
import com.advera.avera.machine.SimpleManaTank;
import com.advera.avera.machine.SolarManaConverterBlockEntity;
import com.advera.avera.machine.ThermalManaConverterBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Suite 8: Verifies Mana Bomb Maker, Unstable Mana Bomb detonation (zero block destruction, magic
 * damage to nearby hostile mob, sparing tamed wolf), Mana Enchantment Upgrader (overcapping
 * multi-level enchantments beyond vanilla max while denying {@code arcane_strike}, {@code decay},
 * and single-level {@code mending}), and full cold-restart persistence across {@code qaWrite} ->
 * {@code qaRead}.
 */
final class Suite8AlchemyAndPersistence {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final BlockPos BOMB_MAKER_POS = new BlockPos(34, Y, 50);
    private static final BlockPos BOMB_ARENA_CENTER = new BlockPos(46, Y, 50);
    private static final BlockPos BOMB_DISPENSER_POS = new BlockPos(46, Y, 58);
    private static final BlockPos UPGRADER_POS = new BlockPos(56, Y, 50);

    // Isolated persistence row at z = 68 (verified in cold-restart qaRead)
    private static final BlockPos PERSIST_SOLAR = new BlockPos(10, Y, 68);
    private static final BlockPos PERSIST_GEN = new BlockPos(14, Y, 68);
    private static final BlockPos PERSIST_PRESS = new BlockPos(18, Y, 68);
    private static final BlockPos PERSIST_CASTER = new BlockPos(22, Y, 68);
    private static final BlockPos PERSIST_EXEC = new BlockPos(26, Y, 68);
    private static final BlockPos PERSIST_QUENCH = new BlockPos(30, Y, 68);
    private static final BlockPos PERSIST_BOMB = new BlockPos(34, Y, 68);
    private static final BlockPos PERSIST_UPGRADER = new BlockPos(38, Y, 68);

    private static final Path SNAPSHOT_FILE = Path.of("qa-persist-snapshot.properties");

    private int subPhase;
    private int phaseStartTick;
    private Mob bombHostile;
    private Mob bombTamedWolf;
    private UnstableManaBombEntity thrownBomb;
    private float hostileHpBeforeBomb;
    private Mob dispenserHostile;
    private float dispenserHostileHpBefore;

    private boolean readVerified;

    boolean tickWrite(ServerLevel level, int tick, QaChecks checks) throws IOException {
        if (subPhase == 0) {
            setupAlchemy(level, checks);
            subPhase = 1;
            phaseStartTick = tick;
            return false;
        }

        ManaBombMakerBlockEntity bombMaker =
                (ManaBombMakerBlockEntity) level.getBlockEntity(BOMB_MAKER_POS);
        ManaEnchantmentUpgraderBlockEntity upgrader =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(UPGRADER_POS);
        bombMaker.receive(2_000.0);
        upgrader.receive(20_000.0);

        if (subPhase == 1) {
            ItemStack bombOut = bombMaker.getItem(ManaBombMakerBlockEntity.SLOT_OUTPUT);
            ItemStack upgradedSword =
                    upgrader.getItem(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET);
            int sharpLv =
                    AveraPlatform.enchantmentLevel(level, upgradedSword, "minecraft:sharpness");

            boolean bombReady =
                    !bombOut.isEmpty()
                            && AveraConstants.UNSTABLE_MANA_BOMB_ID.equals(
                                    AveraPlatform.itemId(bombOut));
            boolean upgradeReady = sharpLv == 6 && !upgrader.isUpgradeRunning();

            if (!(bombReady && upgradeReady)) {
                if (tick - phaseStartTick > 400) {
                    throw new AssertionError(
                            "Suite 8 alchemy timed out: bombProg="
                                    + bombMaker.progressTicks()
                                    + ", bombUnstable="
                                    + bombMaker.unstableMb()
                                    + ", upgraderProg="
                                    + upgrader.progressTicks()
                                    + ", sharpLv="
                                    + sharpLv
                                    + ", running="
                                    + upgrader.isUpgradeRunning());
                }
                return false;
            }

            checks.check(
                    "s8.bomb_maker.produced_bomb",
                    bombReady && bombMaker.unstableMb() <= 990,
                    "bombs=" + bombOut.getCount() + ", unstableLeft=" + bombMaker.unstableMb());
            checks.check(
                    "s8.upgrader.overcapped_sharpness_to_6",
                    sharpLv == 6
                            && upgrader.unstableMb() == 3_000
                            && upgrader.getItem(ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS)
                                            .getCount()
                                    == 12,
                    "sharpLv="
                            + sharpLv
                            + ", unstableLeft="
                            + upgrader.unstableMb()
                            + ", lapisLeft="
                            + upgrader.getItem(ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS)
                                    .getCount());

            // Launch Unstable Mana Bomb into glass/stone arena
            launchBombTest(level);
            subPhase = 2;
            phaseStartTick = tick;
            return false;
        }

        // Wait for thrown bomb and dispenser-launched bomb to detonate
        if ((!thrownBomb.isRemoved() || tick - phaseStartTick < 15) && tick - phaseStartTick < 30) {
            return false;
        }

        // Assert zero blocks broken in glass/stone arena
        int intactBlocks = 0;
        int expectedBlocks = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                expectedBlocks++;
                if (level.getBlockState(BOMB_ARENA_CENTER.offset(dx, -1, dz)).is(Blocks.STONE)) {
                    intactBlocks++;
                }
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    expectedBlocks++;
                    if (level.getBlockState(BOMB_ARENA_CENTER.offset(dx, 0, dz)).is(Blocks.GLASS)) {
                        intactBlocks++;
                    }
                }
            }
        }
        boolean hostileDamaged =
                !bombHostile.isAlive() || bombHostile.getHealth() < hostileHpBeforeBomb - 10.0F;
        boolean wolfSpared =
                bombTamedWolf.isAlive()
                        && bombTamedWolf.getHealth() == bombTamedWolf.getMaxHealth();

        checks.check(
                "s8.bomb.detonated_zero_blocks_broken",
                thrownBomb.isRemoved() && intactBlocks == expectedBlocks,
                "intact=" + intactBlocks + "/" + expectedBlocks);
        checks.check(
                "s8.bomb.magic_damage_to_hostile",
                hostileDamaged,
                "beforeHp="
                        + hostileHpBeforeBomb
                        + ", alive="
                        + bombHostile.isAlive()
                        + ", afterHp="
                        + bombHostile.getHealth());
        checks.check(
                "s8.bomb.spared_tamed_wolf",
                wolfSpared,
                "wolfAlive=" + bombTamedWolf.isAlive() + ", wolfHp=" + bombTamedWolf.getHealth());

        if (bombHostile.isAlive()) {
            bombHostile.discard();
        }
        if (bombTamedWolf.isAlive()) {
            bombTamedWolf.discard();
        }

        // Assert vanilla Dispenser fired the bomb as a projectile (consumed 1, no dropped item,
        // glass backstop intact, hostile damaged)
        DispenserBlockEntity dispenser =
                (DispenserBlockEntity) level.getBlockEntity(BOMB_DISPENSER_POS);
        int dispenserRemaining = dispenser == null ? -1 : dispenser.getItem(0).getCount();
        long droppedBombs =
                level.getEntitiesOfClass(
                                ItemEntity.class,
                                new AABB(BOMB_DISPENSER_POS).inflate(6.0),
                                e -> e.getItem().is(AveraRegistries.UNSTABLE_MANA_BOMB.get()))
                        .size();
        boolean dispenserGlassIntact =
                level.getBlockState(BOMB_DISPENSER_POS.east(3)).is(Blocks.GLASS);
        boolean dispenserHostileDamaged =
                !dispenserHostile.isAlive()
                        || dispenserHostile.getHealth() < dispenserHostileHpBefore - 5.0F;
        checks.check(
                "s8.bomb.dispenser_fires_projectile_and_detonates",
                dispenserRemaining == 1
                        && droppedBombs == 0
                        && dispenserGlassIntact
                        && dispenserHostileDamaged,
                "remaining="
                        + dispenserRemaining
                        + ", droppedBombs="
                        + droppedBombs
                        + ", glassIntact="
                        + dispenserGlassIntact
                        + ", hostileAlive="
                        + dispenserHostile.isAlive()
                        + ", hostileHp="
                        + dispenserHostile.getHealth());
        if (dispenserHostile.isAlive()) {
            dispenserHostile.discard();
        }

        // Stage deterministic persistence array and write expected snapshot for cold-restart qaRead
        stagePersistenceMachinesAndSnapshot(level, checks);
        return true;
    }

    private void setupAlchemy(ServerLevel level, QaChecks checks) {
        // 1. Mana Bomb Maker
        QaChecks.placeBlock(
                level, BOMB_MAKER_POS, AveraConstants.MANA_BOMB_MAKER_ID, Direction.SOUTH);
        ManaBombMakerBlockEntity bombMaker =
                (ManaBombMakerBlockEntity) level.getBlockEntity(BOMB_MAKER_POS);
        int bombFilled =
                AveraPlatform.pushFluidToNeighbor(
                        level, BOMB_MAKER_POS, Direction.UP, AveraConstants.UNSTABLE_MANA_ID, 1_000);
        checks.check("s8.bomb_maker.unstable_loaded", bombFilled == 1_000, "mb=" + bombFilled);
        bombMaker.receive(5_000.0);

        // 2. Mana Enchantment Upgrader
        QaChecks.placeBlock(
                level, UPGRADER_POS, AveraConstants.MANA_ENCHANTMENT_UPGRADER_ID, Direction.SOUTH);
        ManaEnchantmentUpgraderBlockEntity upgrader =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(UPGRADER_POS);
        int upgFilled =
                AveraPlatform.pushFluidToNeighbor(
                        level, UPGRADER_POS, Direction.UP, AveraConstants.UNSTABLE_MANA_ID, 4_000);
        checks.check("s8.upgrader.unstable_loaded", upgFilled == 4_000, "mb=" + upgFilled);
        upgrader.receive(300_000.0);
        upgrader.setItem(
                ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS,
                AveraPlatform.itemStack("mhera:lapis_dust", 16));

        ItemStack testSword = new ItemStack(Items.DIAMOND_SWORD);
        AveraPlatform.setEnchantmentLevel(level, testSword, "minecraft:sharpness", 5);
        AveraPlatform.setEnchantmentLevel(level, testSword, "minecraft:mending", 1);
        AveraPlatform.setEnchantmentLevel(level, testSword, AveraConstants.ARCANE_STRIKE_ID, 1);
        AveraPlatform.setEnchantmentLevel(level, testSword, AveraConstants.DECAY_ID, 1);
        upgrader.setItem(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET, testSword);

        // Assert denied quotes: arcane_strike, decay, mending (single-level)
        var arcaneQuote =
                ManaEnchantmentUpgraderBlockEntity.computeQuoteFor(
                        level, testSword, AveraConstants.ARCANE_STRIKE_ID);
        var decayQuote =
                ManaEnchantmentUpgraderBlockEntity.computeQuoteFor(
                        level, testSword, AveraConstants.DECAY_ID);
        var mendingQuote =
                ManaEnchantmentUpgraderBlockEntity.computeQuoteFor(
                        level, testSword, "minecraft:mending");
        var sharpQuote =
                ManaEnchantmentUpgraderBlockEntity.computeQuoteFor(
                        level, testSword, "minecraft:sharpness");

        checks.check(
                "s8.upgrader.denies_arcane_decay_mending",
                arcaneQuote != null
                        && !arcaneQuote.allowed()
                        && decayQuote != null
                        && !decayQuote.allowed()
                        && mendingQuote != null
                        && !mendingQuote.allowed(),
                "arcane="
                        + (arcaneQuote != null ? arcaneQuote.denyReason() : "null")
                        + ", decay="
                        + (decayQuote != null ? decayQuote.denyReason() : "null")
                        + ", mending="
                        + (mendingQuote != null ? mendingQuote.denyReason() : "null"));

        upgrader.startUpgrade(AveraConstants.ARCANE_STRIKE_ID);
        checks.check(
                "s8.upgrader.refuses_start_on_forbidden",
                !upgrader.isUpgradeRunning(),
                "running=" + upgrader.isUpgradeRunning());

        checks.check(
                "s8.upgrader.allows_sharpness_overcap",
                sharpQuote != null && sharpQuote.allowed() && sharpQuote.targetLevel() == 6,
                sharpQuote == null ? "null" : "targetLv=" + sharpQuote.targetLevel());
        upgrader.startUpgrade("minecraft:sharpness");
    }

    private void launchBombTest(ServerLevel level) {
        // Glass walls + stone floor + stone roof
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                level.setBlock(
                        BOMB_ARENA_CENTER.offset(dx, -1, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        BOMB_ARENA_CENTER.offset(dx, 0, dz),
                        wall ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        BOMB_ARENA_CENTER.offset(dx, 1, dz),
                        Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        BOMB_ARENA_CENTER.offset(dx, 2, dz),
                        Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        BOMB_ARENA_CENTER.offset(dx, 3, dz),
                        Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }

        var thrower = AveraPlatform.getFakePlayer(level);
        bombHostile =
                QaPlatform.spawnZombie(
                        level,
                        BOMB_ARENA_CENTER.getX() + 0.5,
                        Y + 0.1,
                        BOMB_ARENA_CENTER.getZ() + 0.5);
        hostileHpBeforeBomb = bombHostile.getHealth();
        bombTamedWolf =
                QaPlatform.spawnTamedWolf(
                        level,
                        thrower,
                        BOMB_ARENA_CENTER.getX() + 1.4,
                        Y + 0.1,
                        BOMB_ARENA_CENTER.getZ() + 0.5);

        thrownBomb =
                new UnstableManaBombEntity(
                        AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY.get(),
                        thrower,
                        level,
                        new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get()));
        thrownBomb.setPos(
                BOMB_ARENA_CENTER.getX() + 0.5, Y + 1.8, BOMB_ARENA_CENTER.getZ() + 0.5);
        thrownBomb.setDeltaMovement(new Vec3(0.0, -0.75, 0.0));
        level.addFreshEntity(thrownBomb);

        // Dispenser firing test: Dispenser facing EAST -> hostile at +2 -> glass backstop at +3
        for (int dx = 0; dx <= 3; dx++) {
            level.setBlock(
                    BOMB_DISPENSER_POS.offset(dx, -1, 0),
                    Blocks.STONE.defaultBlockState(),
                    Block.UPDATE_CLIENTS);
            if (dx >= 1 && dx <= 2) {
                level.setBlock(
                        BOMB_DISPENSER_POS.east(dx),
                        Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(
                        BOMB_DISPENSER_POS.east(dx).above(),
                        Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(
                BOMB_DISPENSER_POS.east(3), Blocks.GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(
                BOMB_DISPENSER_POS.east(3).above(),
                Blocks.GLASS.defaultBlockState(),
                Block.UPDATE_CLIENTS);
        level.setBlock(
                BOMB_DISPENSER_POS,
                Blocks.DISPENSER
                        .defaultBlockState()
                        .setValue(DispenserBlock.FACING, Direction.EAST),
                Block.UPDATE_ALL);
        DispenserBlockEntity dispenser =
                (DispenserBlockEntity) level.getBlockEntity(BOMB_DISPENSER_POS);
        dispenser.setItem(0, new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get(), 2));
        dispenserHostile =
                QaPlatform.spawnZombie(
                        level,
                        BOMB_DISPENSER_POS.getX() + 2.4,
                        Y + 0.1,
                        BOMB_DISPENSER_POS.getZ() + 0.5);
        dispenserHostileHpBefore = dispenserHostile.getHealth();
        level.setBlock(
                BOMB_DISPENSER_POS.above(),
                Blocks.REDSTONE_BLOCK.defaultBlockState(),
                Block.UPDATE_ALL);
    }

    private void stagePersistenceMachinesAndSnapshot(ServerLevel level, QaChecks checks)
            throws IOException {
        // 1. Solar converter with both tanks populated (no input item -> idle)
        QaChecks.placeBlock(
                level, PERSIST_SOLAR, AveraConstants.SOLAR_MANA_CONVERTER_ID, Direction.SOUTH);
        SolarManaConverterBlockEntity pSolar =
                (SolarManaConverterBlockEntity) level.getBlockEntity(PERSIST_SOLAR);
        prefillTank(pSolar, "inorganicTank", AveraConstants.INORGANIC_MANA_ID, 1_234);
        prefillTank(pSolar, "organicTank", AveraConstants.ORGANIC_MANA_ID, 2_345);
        pSolar.setFaceFluidOutput(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        pSolar.setFaceFluidOutput(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        pSolar.setFaceFluidOutput(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        pSolar.setChanged();

        // 2. Generator with buffered FE (no fluids -> idle)
        QaChecks.placeBlock(
                level, PERSIST_GEN, AveraConstants.MANA_FLUID_GENERATOR_ID, Direction.SOUTH);
        ManaFluidGeneratorBlockEntity pGen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(PERSIST_GEN);
        setGeneratorEnergy(pGen, 123_456L);
        pGen.setChanged();

        // 3. Mold Press with FE + template + imprinted mold in output (output occupied -> idle)
        QaChecks.placeBlock(level, PERSIST_PRESS, AveraConstants.MOLD_PRESS_ID, Direction.SOUTH);
        MoldPressBlockEntity pPress = (MoldPressBlockEntity) level.getBlockEntity(PERSIST_PRESS);
        pPress.receive(9_876.0);
        pPress.setItem(MoldPressBlockEntity.SLOT_TEMPLATE, new ItemStack(Items.DIAMOND_HELMET));
        pPress.setItem(
                MoldPressBlockEntity.SLOT_OUTPUT,
                MoldItem.createMoldStack(
                        MoldBlueprint.infinite("minecraft:diamond_helmet", MoldCategory.CASTING)));

        // 4. Mana Caster with fluids, FE, fragile mold (2/3 uses), wafer output (no inputs -> idle)
        QaChecks.placeBlock(level, PERSIST_CASTER, AveraConstants.MANA_CASTER_ID, Direction.SOUTH);
        ManaCasterBlockEntity pCaster =
                (ManaCasterBlockEntity) level.getBlockEntity(PERSIST_CASTER);
        AveraPlatform.pushFluidToNeighbor(
                level, PERSIST_CASTER, Direction.UP, AveraConstants.INORGANIC_MANA_ID, 3_210);
        AveraPlatform.pushFluidToNeighbor(
                level, PERSIST_CASTER, Direction.UP, AveraConstants.ORGANIC_MANA_ID, 4_321);
        pCaster.receive(54_321.0);
        MoldBlueprint fragile2of3 =
                new MoldBlueprint(
                        "minecraft:enchanted_golden_apple",
                        MoldCategory.CASTING,
                        MoldDurabilityKind.FRAGILE_ARTIFACT,
                        3,
                        2);
        pCaster.setItem(
                AbstractFabricatorBlockEntity.SLOT_MOLD, MoldItem.createMoldStack(fragile2of3));
        pCaster.setItem(4, new ItemStack(AveraRegistries.DIVINE_CRYSTAL_DUST.get(), 4));

        // 5. Executioner with FLUID_HARVEST mode, looting=3, FE, organic tank (no mobs -> idle)
        QaChecks.placeBlock(
                level, PERSIST_EXEC, AveraConstants.HIGH_VOLTAGE_EXECUTIONER_ID, Direction.SOUTH);
        HighVoltageExecutionerBlockEntity pExec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(PERSIST_EXEC);
        pExec.toggleMode();
        pExec.setLootingLevel(3);
        pExec.receive(77_777.0);
        prefillTank(pExec, "organicTank", AveraConstants.ORGANIC_MANA_ID, 648);
        pExec.setChanged();

        // 6. Quencher with DECAY mode, fluids, FE, and quenched sword (0 FE progress -> idle? Wait:
        // sword already Lv1 & both fluids < Lv2 cost 4000 mB -> stays IDLE!)
        QaChecks.placeBlock(
                level, PERSIST_QUENCH, AveraConstants.MANA_QUENCHER_ID, Direction.SOUTH);
        ManaQuencherBlockEntity pQuench =
                (ManaQuencherBlockEntity) level.getBlockEntity(PERSIST_QUENCH);
        pQuench.toggleTargetKind();
        AveraPlatform.pushFluidToNeighbor(
                level, PERSIST_QUENCH, Direction.UP, AveraConstants.INORGANIC_MANA_ID, 1_500);
        AveraPlatform.pushFluidToNeighbor(
                level, PERSIST_QUENCH, Direction.UP, AveraConstants.ORGANIC_MANA_ID, 1_600);
        pQuench.receive(88_888.0);
        ItemStack quenchedSword = new ItemStack(Items.DIAMOND_SWORD);
        AveraPlatform.setEnchantmentLevel(
                level, quenchedSword, AveraConstants.ARCANE_STRIKE_ID, 1);
        AveraPlatform.setEnchantmentLevel(level, quenchedSword, AveraConstants.DECAY_ID, 1);
        pQuench.setItem(ManaQuencherBlockEntity.SLOT_WEAPON, quenchedSword);

        // 7. Bomb Maker with full output stack (16 bombs -> stays IDLE) + unstable tank + FE
        QaChecks.placeBlock(
                level, PERSIST_BOMB, AveraConstants.MANA_BOMB_MAKER_ID, Direction.SOUTH);
        ManaBombMakerBlockEntity pBomb =
                (ManaBombMakerBlockEntity) level.getBlockEntity(PERSIST_BOMB);
        AveraPlatform.pushFluidToNeighbor(
                level, PERSIST_BOMB, Direction.UP, AveraConstants.UNSTABLE_MANA_ID, 2_222);
        pBomb.receive(4_444.0);
        pBomb.setItem(
                ManaBombMakerBlockEntity.SLOT_OUTPUT,
                new ItemStack(AveraRegistries.UNSTABLE_MANA_BOMB.get(), 16));

        // 8. Enchantment Upgrader with Sharpness VI sword, lapis dust, unstable fluid, FE (idle)
        QaChecks.placeBlock(
                level, PERSIST_UPGRADER, AveraConstants.MANA_ENCHANTMENT_UPGRADER_ID, Direction.SOUTH);
        ManaEnchantmentUpgraderBlockEntity pUpg =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(PERSIST_UPGRADER);
        AveraPlatform.pushFluidToNeighbor(
                level, PERSIST_UPGRADER, Direction.UP, AveraConstants.UNSTABLE_MANA_ID, 3_333);
        pUpg.receive(99_999.0);
        pUpg.setItem(
                ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS,
                AveraPlatform.itemStack("mhera:lapis_dust", 12));
        ItemStack sharp6Sword = new ItemStack(Items.DIAMOND_SWORD);
        AveraPlatform.setEnchantmentLevel(level, sharp6Sword, "minecraft:sharpness", 6);
        pUpg.setItem(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET, sharp6Sword);

        Properties snap = new Properties();
        snap.setProperty("solar.inorg", "1234");
        snap.setProperty("solar.org", "2345");
        snap.setProperty("gen.fe", "123456");
        snap.setProperty("press.fe", "9876");
        snap.setProperty("caster.inorg", "3210");
        snap.setProperty("caster.org", "4321");
        snap.setProperty("caster.fe", "54321");
        snap.setProperty("caster.fragileUses", "2");
        snap.setProperty("exec.fe", "77777");
        snap.setProperty("exec.org", "648");
        snap.setProperty("exec.mode", ExecutionMode.FLUID_HARVEST.name());
        snap.setProperty("exec.looting", "3");
        snap.setProperty("quench.inorg", "1500");
        snap.setProperty("quench.org", "1600");
        snap.setProperty("quench.fe", "88888");
        snap.setProperty("quench.kind", QuenchEnchantmentKind.DECAY.name());
        snap.setProperty("bomb.unstable", "2222");
        snap.setProperty("bomb.fe", "4444");
        snap.setProperty("upgrader.unstable", "3333");
        snap.setProperty("upgrader.fe", "99999");
        snap.setProperty("upgrader.sharpLv", "6");

        try (var writer = Files.newBufferedWriter(SNAPSHOT_FILE)) {
            snap.store(writer, "Advera QA write-phase persistence snapshot");
        }
        checks.check("s8.persist.snapshot_staged", true, "8 machines staged for cold reload");
    }

    // ---- Cold-restart qaRead phase ----

    void startRead(ServerLevel level, QaChecks checks) throws IOException {
        checks.check("s8.read.snapshot_exists", Files.isRegularFile(SNAPSHOT_FILE));
    }

    boolean tickRead(ServerLevel level, int tick, QaChecks checks) throws IOException {
        // Wait 5 ticks so chunks & BlockEntities are fully loaded and ticked after cold restart
        if (tick < 5) {
            return false;
        }
        if (readVerified) {
            return true;
        }
        readVerified = true;
        if (QaChecks.hasItem("mhera:quantum_saber")) SaberChecks.read(level, checks);

        Properties snap = new Properties();
        try (var reader = Files.newBufferedReader(SNAPSHOT_FILE)) {
            snap.load(reader);
        }

        // 1. Solar
        SolarManaConverterBlockEntity pSolar =
                (SolarManaConverterBlockEntity) level.getBlockEntity(PERSIST_SOLAR);
        ConverterFluidRouting expectedSolarRouting = new ConverterFluidRouting();
        expectedSolarRouting.setMode(ConverterFluidRouting.FACE_LEFT, OutputMode.INORGANIC);
        expectedSolarRouting.setMode(ConverterFluidRouting.FACE_RIGHT, OutputMode.ORGANIC);
        expectedSolarRouting.setMode(ConverterFluidRouting.FACE_BACK, OutputMode.NONE);
        checks.check(
                "s8.read.solar_persisted",
                pSolar != null
                        && pSolar.inorganicMb() == Integer.parseInt(snap.getProperty("solar.inorg"))
                        && pSolar.organicMb() == Integer.parseInt(snap.getProperty("solar.org"))
                        && pSolar.packedFluidRouting() == expectedSolarRouting.pack(),
                pSolar == null
                        ? "null"
                        : pSolar.inorganicMb()
                                + "/"
                                + pSolar.organicMb()
                                + " routing="
                                + pSolar.packedFluidRouting());

        // 1b. Near-full Solar & Thermal converters survived cold reload without losing fluid/input/HU
        SolarManaConverterBlockEntity rSolarFull =
                (SolarManaConverterBlockEntity) level.getBlockEntity(Suite3Converters.SOLAR_FULL_POS);
        checks.check(
                "s8.read.solar_near_full_persisted_no_loss",
                rSolarFull != null
                        && rSolarFull.organicMb() == AveraConstants.SOLAR_CONVERTER_TANK_CAPACITY - 20
                        && rSolarFull.inorganicMb() == 0
                        && rSolarFull
                                        .getItem(SolarManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1,
                rSolarFull == null
                        ? "null"
                        : "org=" + rSolarFull.organicMb() + ", inorg=" + rSolarFull.inorganicMb());

        ThermalManaConverterBlockEntity rThermalBlaze =
                (ThermalManaConverterBlockEntity)
                        level.getBlockEntity(Suite3Converters.THERMAL_FULL_BLAZE_POS);
        checks.check(
                "s8.read.thermal_near_full_blaze_persisted_no_loss",
                rThermalBlaze != null
                        && rThermalBlaze.inorganicMb()
                                == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20
                        && rThermalBlaze.organicMb() == 0
                        && rThermalBlaze
                                        .getItem(ThermalManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1
                        && rThermalBlaze.heatBuffer() == 0
                        && rThermalBlaze.heatProgress() == 0,
                rThermalBlaze == null
                        ? "null"
                        : "inorg="
                                + rThermalBlaze.inorganicMb()
                                + ", huBuf="
                                + rThermalBlaze.heatBuffer());

        ThermalManaConverterBlockEntity rThermalRotten =
                (ThermalManaConverterBlockEntity)
                        level.getBlockEntity(Suite3Converters.THERMAL_FULL_ROTTEN_POS);
        checks.check(
                "s8.read.thermal_near_full_rotten_persisted_no_loss",
                rThermalRotten != null
                        && rThermalRotten.organicMb()
                                == AveraConstants.THERMAL_CONVERTER_TANK_CAPACITY - 20
                        && rThermalRotten.inorganicMb() == 0
                        && rThermalRotten
                                        .getItem(ThermalManaConverterBlockEntity.SLOT_INPUT)
                                        .getCount()
                                == 1
                        && rThermalRotten.heatBuffer() == 0
                        && rThermalRotten.heatProgress() == 0,
                rThermalRotten == null
                        ? "null"
                        : "org="
                                + rThermalRotten.organicMb()
                                + ", huBuf="
                                + rThermalRotten.heatBuffer());

        // 2. Generator
        ManaFluidGeneratorBlockEntity pGen =
                (ManaFluidGeneratorBlockEntity) level.getBlockEntity(PERSIST_GEN);
        checks.check(
                "s8.read.generator_persisted",
                pGen != null
                        && pGen.storedFe()
                                == Long.parseLong(snap.getProperty("gen.fe")),
                pGen == null ? "null" : "fe=" + pGen.storedFe());

        // 3. Mold Press
        MoldPressBlockEntity pPress = (MoldPressBlockEntity) level.getBlockEntity(PERSIST_PRESS);
        MoldBlueprint pressMoldBp =
                pPress == null
                        ? null
                        : MoldItem.readBlueprint(pPress.getItem(MoldPressBlockEntity.SLOT_OUTPUT));
        checks.check(
                "s8.read.mold_press_persisted",
                pPress != null
                        && pPress.storedFe()
                                == Long.parseLong(snap.getProperty("press.fe"))
                        && pPress.getItem(MoldPressBlockEntity.SLOT_TEMPLATE)
                                .is(Items.DIAMOND_HELMET)
                        && pressMoldBp != null
                        && "minecraft:diamond_helmet".equals(pressMoldBp.targetItemId()),
                pPress == null ? "null" : "fe=" + pPress.storedFe() + ", bp=" + pressMoldBp);

        // 4. Mana Caster + fragile mold uses
        ManaCasterBlockEntity pCaster =
                (ManaCasterBlockEntity) level.getBlockEntity(PERSIST_CASTER);
        MoldBlueprint casterMoldBp =
                pCaster == null
                        ? null
                        : MoldItem.readBlueprint(
                                pCaster.getItem(AbstractFabricatorBlockEntity.SLOT_MOLD));
        checks.check(
                "s8.read.caster_and_fragile_mold_persisted",
                pCaster != null
                        && pCaster.inorganicMb()
                                == Integer.parseInt(snap.getProperty("caster.inorg"))
                        && pCaster.organicMb() == Integer.parseInt(snap.getProperty("caster.org"))
                        && pCaster.storedFe()
                                == Long.parseLong(snap.getProperty("caster.fe"))
                        && casterMoldBp != null
                        && casterMoldBp.isFragile()
                        && casterMoldBp.remainingUses()
                                == Integer.parseInt(snap.getProperty("caster.fragileUses"))
                        && pCaster.getItem(4).getCount() == 4,
                pCaster == null
                        ? "null"
                        : "inorg="
                                + pCaster.inorganicMb()
                                + ", org="
                                + pCaster.organicMb()
                                + ", uses="
                                + (casterMoldBp == null ? -1 : casterMoldBp.remainingUses()));

        // 5. Executioner
        HighVoltageExecutionerBlockEntity pExec =
                (HighVoltageExecutionerBlockEntity) level.getBlockEntity(PERSIST_EXEC);
        checks.check(
                "s8.read.executioner_persisted",
                pExec != null
                        && pExec.mode().name().equals(snap.getProperty("exec.mode"))
                        && pExec.lootingLevel()
                                == Integer.parseInt(snap.getProperty("exec.looting"))
                        && pExec.organicMb() == Integer.parseInt(snap.getProperty("exec.org"))
                        && pExec.storedFe()
                                == Long.parseLong(snap.getProperty("exec.fe")),
                pExec == null
                        ? "null"
                        : "mode="
                                + pExec.mode()
                                + ", looting="
                                + pExec.lootingLevel()
                                + ", org="
                                + pExec.organicMb());

        // 6. Quencher + coexisting enchantments
        ManaQuencherBlockEntity pQuench =
                (ManaQuencherBlockEntity) level.getBlockEntity(PERSIST_QUENCH);
        ItemStack qSword =
                pQuench == null ? ItemStack.EMPTY : pQuench.getItem(ManaQuencherBlockEntity.SLOT_WEAPON);
        checks.check(
                "s8.read.quencher_persisted",
                pQuench != null
                        && pQuench.targetKind().name().equals(snap.getProperty("quench.kind"))
                        && pQuench.inorganicMb()
                                == Integer.parseInt(snap.getProperty("quench.inorg"))
                        && pQuench.organicMb() == Integer.parseInt(snap.getProperty("quench.org"))
                        && pQuench.storedFe()
                                == Long.parseLong(snap.getProperty("quench.fe"))
                        && AveraPlatform.enchantmentLevel(
                                        level, qSword, AveraConstants.ARCANE_STRIKE_ID)
                                == 1
                        && AveraPlatform.enchantmentLevel(level, qSword, AveraConstants.DECAY_ID)
                                == 1,
                pQuench == null
                        ? "null"
                        : "kind=" + pQuench.targetKind() + ", fe=" + pQuench.storedFe());

        // 7. Bomb Maker
        ManaBombMakerBlockEntity pBomb =
                (ManaBombMakerBlockEntity) level.getBlockEntity(PERSIST_BOMB);
        checks.check(
                "s8.read.bomb_maker_persisted",
                pBomb != null
                        && pBomb.unstableMb()
                                == Integer.parseInt(snap.getProperty("bomb.unstable"))
                        && pBomb.storedFe()
                                == Long.parseLong(snap.getProperty("bomb.fe"))
                        && pBomb.getItem(ManaBombMakerBlockEntity.SLOT_OUTPUT).getCount() == 16,
                pBomb == null ? "null" : "unstable=" + pBomb.unstableMb() + ", fe=" + pBomb.storedFe());

        // 8. Enchantment Upgrader + Sharpness VI
        ManaEnchantmentUpgraderBlockEntity pUpg =
                (ManaEnchantmentUpgraderBlockEntity) level.getBlockEntity(PERSIST_UPGRADER);
        ItemStack upgSword =
                pUpg == null
                        ? ItemStack.EMPTY
                        : pUpg.getItem(ManaEnchantmentUpgraderBlockEntity.SLOT_TARGET);
        checks.check(
                "s8.read.upgrader_and_sharpness6_persisted",
                pUpg != null
                        && pUpg.unstableMb()
                                == Integer.parseInt(snap.getProperty("upgrader.unstable"))
                        && pUpg.storedFe()
                                == Long.parseLong(snap.getProperty("upgrader.fe"))
                        && pUpg.getItem(ManaEnchantmentUpgraderBlockEntity.SLOT_LAPIS).getCount()
                                == 12
                        && AveraPlatform.enchantmentLevel(level, upgSword, "minecraft:sharpness")
                                == Integer.parseInt(snap.getProperty("upgrader.sharpLv")),
                pUpg == null
                        ? "null"
                        : "unstable="
                                + pUpg.unstableMb()
                                + ", sharpLv="
                                + AveraPlatform.enchantmentLevel(
                                        level, upgSword, "minecraft:sharpness"));

        return true;
    }

    private static void prefillTank(
            Object machine, String fieldName, String fluidId, int amountMb) {
        try {
            Field f = machine.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            SimpleManaTank tank = (SimpleManaTank) f.get(machine);
            tank.fill(fluidId, amountMb, false);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Failed to prefill tank " + fieldName, e);
        }
    }

    private static void setGeneratorEnergy(ManaFluidGeneratorBlockEntity generator, long fe) {
        try {
            Field field = ManaFluidGeneratorBlockEntity.class.getDeclaredField("storedFe");
            field.setAccessible(true);
            field.setLong(generator, fe);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Failed to seed the generator FE buffer", e);
        }
    }
}
