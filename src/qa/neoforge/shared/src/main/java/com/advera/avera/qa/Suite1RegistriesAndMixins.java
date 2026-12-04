package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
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
import com.advera.avera.machine.ManaFluidGeneratorBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import com.machinera.mhera.logistics.TransportPlatform;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Suite 1: Verifies all Advera registries, data-driven enchantments/damage types, Machinera 2.2.0
 * ChemicalReactionRecipes addon API registrations, ProcessingRecipes &amp; WorkshopRecipes Mixin
 * injections, and CellFamily / TransportPlatform universal cell retype for all 4 fluids.
 */
final class Suite1RegistriesAndMixins {

    void run(ServerLevel level, QaChecks checks) throws Exception {
        // 1. All 10 machines: block, item, block entity type, menu type
        for (String path : AveraConstants.ALL_MACHINE_PATHS) {
            String id = AveraConstants.id(path);
            checks.check("s1.reg.machine_block." + path, QaChecks.hasBlock(id), id);
            checks.check("s1.reg.machine_item." + path, QaChecks.hasItem(id), id);
            checks.check("s1.reg.machine_be." + path, QaChecks.hasBlockEntity(id), id);
            checks.check("s1.reg.machine_menu." + path, QaChecks.hasMenu(id), id);
        }

        // 2. All 4 fluids: source, flowing, block, named cell (stack 64), bucket (stack 1)
        for (var fp : AveraConstants.ALL_FLUIDS) {
            checks.check("s1.reg.fluid_source." + fp.path(), QaChecks.hasFluid(fp.id()), fp.id());
            checks.check(
                    "s1.reg.fluid_flowing." + fp.path(),
                    QaChecks.hasFluid(fp.flowingId()),
                    fp.flowingId());
            checks.check("s1.reg.fluid_block." + fp.path(), QaChecks.hasBlock(fp.id()), fp.id());
            checks.check(
                    "s1.reg.fluid_cell." + fp.path(), QaChecks.hasItem(fp.cellId()), fp.cellId());
            checks.check(
                    "s1.reg.fluid_bucket." + fp.path(),
                    QaChecks.hasItem(fp.bucketId()),
                    fp.bucketId());
            ItemStack cellStack = AveraPlatform.itemStack(fp.cellId(), 1);
            ItemStack bucketStack = AveraPlatform.itemStack(fp.bucketId(), 1);
            checks.check(
                    "s1.reg.cell_max_stack." + fp.path(),
                    cellStack.getMaxStackSize() == 64,
                    "maxStack=" + cellStack.getMaxStackSize());
            checks.check(
                    "s1.reg.bucket_max_stack." + fp.path(),
                    bucketStack.getMaxStackSize() == 1,
                    "maxStack=" + bucketStack.getMaxStackSize());
        }

        // 3. 4 molds, wafer, dust, bomb (+ entity), 11 BOSS rematch seals
        for (String path : AveraConstants.ALL_MOLD_PATHS) {
            String id = AveraConstants.id(path);
            checks.check("s1.reg.mold." + path, QaChecks.hasItem(id), id);
        }
        checks.check(
                "s1.reg.divine_crystal_wafer",
                QaChecks.hasItem(AveraConstants.DIVINE_CRYSTAL_WAFER_ID),
                AveraConstants.DIVINE_CRYSTAL_WAFER_ID);
        checks.check(
                "s1.reg.divine_crystal_dust",
                QaChecks.hasItem(AveraConstants.DIVINE_CRYSTAL_DUST_ID),
                AveraConstants.DIVINE_CRYSTAL_DUST_ID);
        checks.check(
                "s1.reg.unstable_mana_bomb_item",
                QaChecks.hasItem(AveraConstants.UNSTABLE_MANA_BOMB_ID),
                AveraConstants.UNSTABLE_MANA_BOMB_ID);
        checks.check(
                "s1.reg.unstable_mana_bomb_entity",
                QaChecks.hasEntity(AveraConstants.UNSTABLE_MANA_BOMB_ID),
                AveraConstants.UNSTABLE_MANA_BOMB_ID);
        for (String path : AveraConstants.ALL_BOSS_SEAL_PATHS) {
            String id = AveraConstants.id(path);
            checks.check("s1.reg.seal." + path, QaChecks.hasItem(id), id);
        }

        // 4. Data-driven enchantments & custom damage types
        checks.check(
                "s1.reg.enchant.arcane_strike",
                QaPlatform.hasEnchantmentRegistered(level, AveraConstants.ARCANE_STRIKE_ID)
                        && QaPlatform.enchantmentMaxLevel(level, AveraConstants.ARCANE_STRIKE_ID)
                                == 3,
                "maxLevel="
                        + QaPlatform.enchantmentMaxLevel(level, AveraConstants.ARCANE_STRIKE_ID));
        checks.check(
                "s1.reg.enchant.decay",
                QaPlatform.hasEnchantmentRegistered(level, AveraConstants.DECAY_ID)
                        && QaPlatform.enchantmentMaxLevel(level, AveraConstants.DECAY_ID) == 3,
                "maxLevel=" + QaPlatform.enchantmentMaxLevel(level, AveraConstants.DECAY_ID));
        checks.check(
                "s1.reg.damage.arcane_strike",
                QaPlatform.hasDamageTypeRegistered(level, AveraConstants.DAMAGE_ARCANE_STRIKE_ID));
        checks.check(
                "s1.reg.damage.unstable_mana_burn",
                QaPlatform.hasDamageTypeRegistered(
                        level, AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_ID));
        checks.check(
                "s1.reg.damage.unstable_mana_explosion",
                QaPlatform.hasDamageTypeRegistered(
                        level, AveraConstants.DAMAGE_UNSTABLE_MANA_EXPLOSION_ID));

        // 5. Machinera 2.2.0 ChemicalReactionRecipes public addon API
        List<ChemicalReactionRecipe> allChem = ChemicalReactionRecipes.all();
        ChemicalReactionRecipe unstableRecipe =
                allChem.stream()
                        .filter(r -> "avera:chemical_reaction/unstable_mana".equals(r.id()))
                        .findFirst()
                        .orElse(null);
        ChemicalReactionRecipe healingRecipe =
                allChem.stream()
                        .filter(r -> "avera:chemical_reaction/healing_hot_spring".equals(r.id()))
                        .findFirst()
                        .orElse(null);
        checks.check(
                "s1.chem.unstable_mana_registered",
                unstableRecipe != null
                        && unstableRecipe.fluidInputs().size() == 3
                        && unstableRecipe.requiresFluidExpansion(),
                unstableRecipe == null
                        ? "missing"
                        : "fluidInputs="
                                + unstableRecipe.fluidInputs().size()
                                + ", expansion="
                                + unstableRecipe.requiresFluidExpansion());
        checks.check(
                "s1.chem.healing_hot_spring_registered",
                healingRecipe != null
                        && healingRecipe.fluidInputs().size() == 1
                        && healingRecipe.itemInputs().size() == 2
                        && healingRecipe.fluidOutputs().size() == 1,
                healingRecipe == null
                        ? "missing"
                        : "fluids="
                                + healingRecipe.fluidInputs().size()
                                + ", items="
                                + healingRecipe.itemInputs().size());

        // 6. ProcessingRecipes Mixin: divine_crystal_wafer -> 2x divine_crystal_dust in macerator
        Class<?> procClass = Class.forName("com.machinera.mhera.content.ProcessingRecipes");
        Field builtinField = procClass.getDeclaredField("BUILTIN");
        builtinField.setAccessible(true);
        Object procBuiltin = builtinField.get(null);
        Method findMethod =
                procClass.getDeclaredMethod("find", String.class, String.class, Predicate.class);
        findMethod.setAccessible(true);
        Predicate<String> noTag = tag -> false;
        ProcessingMachine.Recipe waferRecipe =
                (ProcessingMachine.Recipe)
                        findMethod.invoke(
                                procBuiltin,
                                "macerator",
                                AveraConstants.DIVINE_CRYSTAL_WAFER_ID,
                                noTag);
        checks.check(
                "s1.mixin.processing_macerator_wafer",
                waferRecipe != null
                        && AveraConstants.DIVINE_CRYSTAL_DUST_ID.equals(waferRecipe.output())
                        && waferRecipe.outputCount() == 2,
                waferRecipe == null
                        ? "missing"
                        : waferRecipe.output() + " x" + waferRecipe.outputCount());

        Method allProcMethod = procClass.getDeclaredMethod("all", String.class);
        allProcMethod.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<ProcessingMachine.Recipe> maceratorAll =
                (List<ProcessingMachine.Recipe>) allProcMethod.invoke(procBuiltin, "macerator");
        boolean inAll =
                maceratorAll.stream()
                        .anyMatch(
                                r ->
                                        AveraConstants.DIVINE_CRYSTAL_WAFER_ID.equals(r.input())
                                                && AveraConstants.DIVINE_CRYSTAL_DUST_ID.equals(
                                                        r.output())
                                                && r.outputCount() == 2);
        checks.check("s1.mixin.processing_all_contains_wafer", inAll, "maceratorCount=" + maceratorAll.size());

        // 7. WorkshopRecipes Mixin: centrifuge injections present
        Class<?> workshopRecipesClass =
                Class.forName("com.machinera.mhera.industrial.WorkshopRecipes");
        Method forTypeMethod = workshopRecipesClass.getDeclaredMethod("forType", String.class);
        forTypeMethod.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<?> centrifugeRecipes = (List<?>) forTypeMethod.invoke(null, "centrifuge");
        boolean hasAveraCentrifuge =
                centrifugeRecipes.stream().anyMatch(r -> r.toString().contains("avera:"));
        checks.check(
                "s1.mixin.workshop_centrifuge_injected",
                hasAveraCentrifuge,
                "centrifugeCount=" + centrifugeRecipes.size());

        // 8. CellFamily + TransportPlatform universal fluid cell retype for all 4 fluids
        for (var fp : AveraConstants.ALL_FLUIDS) {
            ItemStack emptyCell = AveraPlatform.itemStack("mhera:fluid_cell", 1);
            checks.check(
                    "s1.cell.empty_cell_exists." + fp.path(),
                    !emptyCell.isEmpty(),
                    AveraPlatform.itemId(emptyCell));
            var filled = AveraPlatform.fillFluidContainer(emptyCell, fp.id(), CellFamily.CAPACITY);
            checks.check(
                    "s1.cell.retype_to_named." + fp.path(),
                    filled != null
                            && filled.amountMb() == CellFamily.CAPACITY
                            && fp.cellId().equals(AveraPlatform.itemId(filled.resultingItem()))
                            && filled.resultingItem().getMaxStackSize() == 64,
                    filled == null
                            ? "null"
                            : AveraPlatform.itemId(filled.resultingItem())
                                    + " ("
                                    + filled.amountMb()
                                    + " mB)");
            CellFamily.Contents contents = TransportPlatform.cellContents(filled.resultingItem());
            checks.check(
                    "s1.cell.contents_read." + fp.path(),
                    contents != null
                            && fp.id().equals(contents.id())
                            && contents.amount() == CellFamily.CAPACITY,
                    contents == null ? "null" : contents.id() + "@" + contents.amount());
            ItemStack emptyRemainder =
                    TransportPlatform.emptyCellRemainder(filled.resultingItem());
            checks.check(
                    "s1.cell.empty_remainder." + fp.path(),
                    "mhera:fluid_cell".equals(AveraPlatform.itemId(emptyRemainder)),
                    AveraPlatform.itemId(emptyRemainder));
            var drained =
                    AveraPlatform.drainFluidContainer(
                            AveraPlatform.itemStack(fp.cellId(), 1),
                            id -> true,
                            CellFamily.CAPACITY);
            checks.check(
                    "s1.cell.direct_capability_drain." + fp.path(),
                    drained != null
                            && drained.amountMb() == CellFamily.CAPACITY
                            && fp.id().equals(drained.fluidId())
                            && "mhera:fluid_cell".equals(AveraPlatform.itemId(drained.resultingItem())),
                    drained == null
                            ? "null"
                            : drained.fluidId()
                                    + "@"
                                    + drained.amountMb()
                                    + "->"
                                    + AveraPlatform.itemId(drained.resultingItem()));
        }

        // 9. Regression: player right-clicking a machine with a named cell pours fluid into it
        BlockPos pourPos = new BlockPos(2, QaChecks.FLOOR_Y + 1, 2);
        level.setBlockAndUpdate(
                pourPos, QaChecks.block(AveraConstants.MANA_FLUID_GENERATOR_ID).defaultBlockState());
        var fakePlayer = AveraPlatform.getFakePlayer(level);
        fakePlayer.setItemInHand(
                InteractionHand.MAIN_HAND,
                AveraPlatform.itemStack(AveraConstants.INORGANIC_MANA_PROPS.cellId(), 1));
        boolean poured =
                CellItem.interactWithBlock(
                        level, pourPos, Direction.UP, fakePlayer, InteractionHand.MAIN_HAND);
        int tankMb =
                level.getBlockEntity(pourPos) instanceof ManaFluidGeneratorBlockEntity gen
                        ? gen.inorganicMb()
                        : -1;
        String heldAfter = AveraPlatform.itemId(fakePlayer.getItemInHand(InteractionHand.MAIN_HAND));
        checks.check(
                "s1.cell.right_click_pour_into_machine",
                poured && tankMb == CellFamily.CAPACITY && "mhera:fluid_cell".equals(heldAfter),
                "poured=" + poured + ", tankMb=" + tankMb + ", heldAfter=" + heldAfter);
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.setBlockAndUpdate(pourPos, Blocks.AIR.defaultBlockState());

        // 10. Regression: all 10 machine menus accept client-side ContainerData updates via fromNetwork
        verifyClientMenuSync(level, fakePlayer, checks);
    }

    private static void verifyClientMenuSync(
            ServerLevel level, net.minecraft.world.entity.player.Player player, QaChecks checks) {
        BlockPos pos = new BlockPos(3, QaChecks.FLOOR_Y + 1, 2);

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.SOLAR_MANA_CONVERTER_ID).defaultBlockState());
        var solarMenu = SolarManaConverterMenu.fromNetwork(1, player.getInventory(), posBuf(pos));
        solarMenu.setData(0, 1234);
        solarMenu.setData(4, 1);
        checks.check(
                "s1.gui.sync.solar_mana_converter",
                solarMenu.inorganicMb() == 1234 && solarMenu.sunState() == 1,
                "inorg=" + solarMenu.inorganicMb() + ", sun=" + solarMenu.sunState());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.THERMAL_MANA_CONVERTER_ID).defaultBlockState());
        var thermalMenu =
                ThermalManaConverterMenu.fromNetwork(2, player.getInventory(), posBuf(pos));
        thermalMenu.setData(2, 4321);
        checks.check(
                "s1.gui.sync.thermal_mana_converter",
                thermalMenu.heatBuffer() == 4321,
                "heat=" + thermalMenu.heatBuffer());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.MANA_FLUID_GENERATOR_ID).defaultBlockState());
        var genMenu = ManaFluidGeneratorMenu.fromNetwork(3, player.getInventory(), posBuf(pos));
        genMenu.setData(0, 2500);
        genMenu.setData(6, 3);
        checks.check(
                "s1.gui.sync.mana_fluid_generator",
                genMenu.inorganicMb() == 2500 && genMenu.mode().ordinal() == 3,
                "inorg=" + genMenu.inorganicMb() + ", mode=" + genMenu.mode());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.MOLD_PRESS_ID).defaultBlockState());
        var pressMenu = MoldPressMenu.fromNetwork(4, player.getInventory(), posBuf(pos));
        pressMenu.setData(4, 55);
        checks.check(
                "s1.gui.sync.mold_press",
                pressMenu.progressTicks() == 55,
                "progress=" + pressMenu.progressTicks());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.MANA_CASTER_ID).defaultBlockState());
        var casterMenu = ManaCasterMenu.fromNetwork(5, player.getInventory(), posBuf(pos));
        casterMenu.setData(0, 3000);
        checks.check(
                "s1.gui.sync.mana_caster",
                casterMenu.inorganicMb() == 3000,
                "inorg=" + casterMenu.inorganicMb());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.MANA_ASSEMBLER_ID).defaultBlockState());
        var asmMenu = ManaAssemblerMenu.fromNetwork(6, player.getInventory(), posBuf(pos));
        asmMenu.setData(1, 3500);
        checks.check(
                "s1.gui.sync.mana_assembler",
                asmMenu.organicMb() == 3500,
                "org=" + asmMenu.organicMb());

        level.setBlockAndUpdate(
                pos,
                QaChecks.block(AveraConstants.HIGH_VOLTAGE_EXECUTIONER_ID).defaultBlockState());
        var execMenu =
                HighVoltageExecutionerMenu.fromNetwork(7, player.getInventory(), posBuf(pos));
        execMenu.setData(6, 1);
        execMenu.setData(7, 3);
        checks.check(
                "s1.gui.sync.high_voltage_executioner",
                execMenu.mode().ordinal() == 1 && execMenu.lootingLevel() == 3,
                "mode=" + execMenu.mode() + ", looting=" + execMenu.lootingLevel());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.MANA_QUENCHER_ID).defaultBlockState());
        var quenchMenu = ManaQuencherMenu.fromNetwork(8, player.getInventory(), posBuf(pos));
        quenchMenu.setData(6, 1);
        checks.check(
                "s1.gui.sync.mana_quencher",
                quenchMenu.targetKind().ordinal() == 1,
                "target=" + quenchMenu.targetKind());

        level.setBlockAndUpdate(
                pos, QaChecks.block(AveraConstants.MANA_BOMB_MAKER_ID).defaultBlockState());
        var bombMenu = ManaBombMakerMenu.fromNetwork(9, player.getInventory(), posBuf(pos));
        bombMenu.setData(0, 4200);
        checks.check(
                "s1.gui.sync.mana_bomb_maker",
                bombMenu.unstableMb() == 4200,
                "unstable=" + bombMenu.unstableMb());

        level.setBlockAndUpdate(
                pos,
                QaChecks.block(AveraConstants.MANA_ENCHANTMENT_UPGRADER_ID).defaultBlockState());
        var upgMenu =
                ManaEnchantmentUpgraderMenu.fromNetwork(10, player.getInventory(), posBuf(pos));
        upgMenu.setData(0, 5000);
        upgMenu.setData(7, 1);
        checks.check(
                "s1.gui.sync.mana_enchantment_upgrader",
                upgMenu.unstableMb() == 5000 && upgMenu.isRunning(),
                "unstable=" + upgMenu.unstableMb() + ", running=" + upgMenu.isRunning());

        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    private static FriendlyByteBuf posBuf(BlockPos pos) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBlockPos(pos);
        return buf;
    }
}
