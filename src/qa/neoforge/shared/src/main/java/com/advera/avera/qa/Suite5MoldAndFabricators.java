package com.advera.avera.qa;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.mold.MoldBlueprint;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.item.MoldItem;
import com.advera.avera.machine.AbstractFabricatorBlockEntity;
import com.advera.avera.machine.ManaAssemblerBlockEntity;
import com.advera.avera.machine.ManaCasterBlockEntity;
import com.advera.avera.machine.MoldPressBlockEntity;
import com.advera.avera.platform.AveraPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Suite 5: Verifies Mold Press (template NOT consumed + complete NBT/enchantment/damage stripping),
 * Mana Caster moldless {@code avera:divine_crystal_wafer} crafting, fragile mold use decrement in
 * Mana Caster, and Mana Assembler crafting with an assembly mold.
 */
final class Suite5MoldAndFabricators {

    private static final int Y = QaChecks.FLOOR_Y + 1;
    private static final BlockPos PRESS_CHESTPLATE_POS = new BlockPos(6, Y, 36);
    private static final BlockPos PRESS_FRAGILE_POS = new BlockPos(10, Y, 36);
    private static final BlockPos PRESS_ELYTRA_POS = new BlockPos(14, Y, 36);
    private static final BlockPos CASTER_WAFER_POS = new BlockPos(18, Y, 36);
    private static final BlockPos CASTER_FRAGILE_POS = new BlockPos(22, Y, 36);
    private static final BlockPos ASSEMBLER_ELYTRA_POS = new BlockPos(26, Y, 36);

    private static final int CASTER_OUTPUT_SLOT = 4;
    private static final int ASSEMBLER_OUTPUT_SLOT = 5;

    private boolean initialized;
    private boolean phase2Started;
    private int startTick;
    private int phase2StartTick;

    boolean tick(ServerLevel level, int tick, QaChecks checks) {
        if (!initialized) {
            setupPhase1(level, checks);
            initialized = true;
            startTick = tick;
            return false;
        }

        MoldPressBlockEntity pressChest =
                (MoldPressBlockEntity) level.getBlockEntity(PRESS_CHESTPLATE_POS);
        MoldPressBlockEntity pressFragile =
                (MoldPressBlockEntity) level.getBlockEntity(PRESS_FRAGILE_POS);
        MoldPressBlockEntity pressElytra =
                (MoldPressBlockEntity) level.getBlockEntity(PRESS_ELYTRA_POS);
        ManaCasterBlockEntity casterWafer =
                (ManaCasterBlockEntity) level.getBlockEntity(CASTER_WAFER_POS);

        // Keep phase-1 machines topped up with EU
        pressChest.receive(1_000.0);
        pressFragile.receive(1_000.0);
        pressElytra.receive(1_000.0);
        casterWafer.receive(5_000.0);

        if (!phase2Started) {
            boolean pressesDone =
                    !pressChest.getItem(MoldPressBlockEntity.SLOT_OUTPUT).isEmpty()
                            && !pressFragile.getItem(MoldPressBlockEntity.SLOT_OUTPUT).isEmpty()
                            && !pressElytra.getItem(MoldPressBlockEntity.SLOT_OUTPUT).isEmpty();
            boolean waferDone = !casterWafer.getItem(CASTER_OUTPUT_SLOT).isEmpty();
            if (!(pressesDone && waferDone)) {
                if (tick - startTick > 500) {
                    throw new AssertionError(
                            "Suite 5 phase 1 timed out: pressChest="
                                    + pressChest.progressTicks()
                                    + ", pressFragile="
                                    + pressFragile.progressTicks()
                                    + ", pressElytra="
                                    + pressElytra.progressTicks()
                                    + ", casterWafer="
                                    + casterWafer.progressTicks());
                }
                return false;
            }

            // Assert Mold Press NBT stripping & template preservation
            ItemStack preservedTemplate = pressChest.getItem(MoldPressBlockEntity.SLOT_TEMPLATE);
            checks.check(
                    "s5.press.template_not_consumed",
                    preservedTemplate.is(Items.DIAMOND_CHESTPLATE)
                            && preservedTemplate.getCount() == 1
                            && AveraPlatform.enchantmentLevel(
                                            level, preservedTemplate, "minecraft:protection")
                                    == 4
                            && preservedTemplate.getDamageValue() == 42
                            && preservedTemplate.has(DataComponents.CUSTOM_NAME),
                    "count="
                            + preservedTemplate.getCount()
                            + ", prot="
                            + AveraPlatform.enchantmentLevel(
                                    level, preservedTemplate, "minecraft:protection"));

            ItemStack chestMold = pressChest.getItem(MoldPressBlockEntity.SLOT_OUTPUT);
            MoldBlueprint chestBp = MoldItem.readBlueprint(chestMold);
            checks.check(
                    "s5.press.mold_stripped_all_nbt",
                    AveraConstants.CASTING_MOLD_ID.equals(AveraPlatform.itemId(chestMold))
                            && chestBp != null
                            && "minecraft:diamond_chestplate".equals(chestBp.targetItemId())
                            && chestBp.category() == MoldCategory.CASTING
                            && chestBp.durabilityKind() == MoldDurabilityKind.INFINITE
                            && AveraPlatform.listItemEnchantments(level, chestMold).isEmpty()
                            && !chestMold.has(DataComponents.CUSTOM_NAME)
                            && chestMold.getDamageValue() == 0,
                    "mold=" + AveraPlatform.itemId(chestMold) + ", bp=" + chestBp);

            // Assert fragile mold imprint
            ItemStack fragileMold = pressFragile.getItem(MoldPressBlockEntity.SLOT_OUTPUT);
            MoldBlueprint fragileBp = MoldItem.readBlueprint(fragileMold);
            checks.check(
                    "s5.press.fragile_mold_imprinted",
                    AveraConstants.FRAGILE_CASTING_MOLD_ID.equals(
                                    AveraPlatform.itemId(fragileMold))
                            && fragileBp != null
                            && "minecraft:enchanted_golden_apple".equals(fragileBp.targetItemId())
                            && fragileBp.isFragile()
                            && fragileBp.maxUses() == 3
                            && fragileBp.remainingUses() == 3,
                    "bp=" + fragileBp);

            // Assert assembly mold imprint
            ItemStack elytraMold = pressElytra.getItem(MoldPressBlockEntity.SLOT_OUTPUT);
            MoldBlueprint elytraBp = MoldItem.readBlueprint(elytraMold);
            checks.check(
                    "s5.press.assembly_mold_imprinted",
                    AveraConstants.ASSEMBLY_MOLD_ID.equals(AveraPlatform.itemId(elytraMold))
                            && elytraBp != null
                            && "minecraft:elytra".equals(elytraBp.targetItemId())
                            && elytraBp.category() == MoldCategory.ASSEMBLING,
                    "bp=" + elytraBp);

            // Assert moldless divine_crystal_wafer casting
            ItemStack waferOut = casterWafer.getItem(CASTER_OUTPUT_SLOT);
            checks.check(
                    "s5.caster.moldless_divine_crystal_wafer",
                    AveraConstants.DIVINE_CRYSTAL_WAFER_ID.equals(AveraPlatform.itemId(waferOut))
                            && waferOut.getCount() == 2
                            && casterWafer.getItem(AbstractFabricatorBlockEntity.SLOT_MOLD)
                                    .isEmpty(),
                    AveraPlatform.itemId(waferOut) + " x" + waferOut.getCount());

            // Start Phase 2: Fragile mold casting + Assembler elytra crafting
            setupPhase2(level, fragileMold.copy(), elytraMold.copy(), checks);
            phase2Started = true;
            phase2StartTick = tick;
            return false;
        }

        ManaCasterBlockEntity casterFragile =
                (ManaCasterBlockEntity) level.getBlockEntity(CASTER_FRAGILE_POS);
        ManaAssemblerBlockEntity assembler =
                (ManaAssemblerBlockEntity) level.getBlockEntity(ASSEMBLER_ELYTRA_POS);

        casterFragile.receive(10_000.0);
        assembler.receive(10_000.0);

        boolean fragileDone = !casterFragile.getItem(CASTER_OUTPUT_SLOT).isEmpty();
        boolean assemblerDone = !assembler.getItem(ASSEMBLER_OUTPUT_SLOT).isEmpty();
        if (!(fragileDone && assemblerDone)) {
            if (tick - phase2StartTick > 1_400) {
                throw new AssertionError(
                        "Suite 5 phase 2 timed out: casterFragile="
                                + casterFragile.progressTicks()
                                + "/"
                                + casterFragile.totalTicks()
                                + ", assembler="
                                + assembler.progressTicks()
                                + "/"
                                + assembler.totalTicks());
            }
            return false;
        }

        ItemStack appleOut = casterFragile.getItem(CASTER_OUTPUT_SLOT);
        MoldBlueprint decrementedBp =
                MoldItem.readBlueprint(
                        casterFragile.getItem(AbstractFabricatorBlockEntity.SLOT_MOLD));
        checks.check(
                "s5.caster.fragile_mold_crafted_and_decremented",
                appleOut.is(Items.ENCHANTED_GOLDEN_APPLE)
                        && decrementedBp != null
                        && decrementedBp.remainingUses() == 2
                        && decrementedBp.maxUses() == 3,
                "out="
                        + AveraPlatform.itemId(appleOut)
                        + ", remainingUses="
                        + (decrementedBp == null ? -1 : decrementedBp.remainingUses()));

        ItemStack elytraOut = assembler.getItem(ASSEMBLER_OUTPUT_SLOT);
        MoldBlueprint retainedElytraBp =
                MoldItem.readBlueprint(assembler.getItem(AbstractFabricatorBlockEntity.SLOT_MOLD));
        checks.check(
                "s5.assembler.elytra_crafted_infinite_mold_retained",
                elytraOut.is(Items.ELYTRA)
                        && retainedElytraBp != null
                        && !retainedElytraBp.isFragile(),
                "out=" + AveraPlatform.itemId(elytraOut));

        return true;
    }

    private void setupPhase1(ServerLevel level, QaChecks checks) {
        QaChecks.placeBlock(
                level, PRESS_CHESTPLATE_POS, AveraConstants.MOLD_PRESS_ID, Direction.SOUTH);
        QaChecks.placeBlock(
                level, PRESS_FRAGILE_POS, AveraConstants.MOLD_PRESS_ID, Direction.SOUTH);
        QaChecks.placeBlock(level, PRESS_ELYTRA_POS, AveraConstants.MOLD_PRESS_ID, Direction.SOUTH);
        QaChecks.placeBlock(level, CASTER_WAFER_POS, AveraConstants.MANA_CASTER_ID, Direction.SOUTH);

        // 1. Enchanted, renamed, damaged diamond chestplate -> infinite casting mold
        MoldPressBlockEntity pressChest =
                (MoldPressBlockEntity) level.getBlockEntity(PRESS_CHESTPLATE_POS);
        ItemStack fancyChest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        AveraPlatform.setEnchantmentLevel(level, fancyChest, "minecraft:protection", 4);
        fancyChest.set(DataComponents.CUSTOM_NAME, Component.literal("Ancient Heirloom Armor"));
        fancyChest.setDamageValue(42);
        pressChest.setItem(MoldPressBlockEntity.SLOT_CLAY, new ItemStack(Items.CLAY_BALL, 16));
        pressChest.setItem(MoldPressBlockEntity.SLOT_TEMPLATE, fancyChest);
        pressChest.receive(16_000.0);

        // 2. Enchanted Golden Apple -> fragile casting mold (max_uses=3, clay=16)
        MoldPressBlockEntity pressFragile =
                (MoldPressBlockEntity) level.getBlockEntity(PRESS_FRAGILE_POS);
        pressFragile.setItem(MoldPressBlockEntity.SLOT_CLAY, new ItemStack(Items.CLAY_BALL, 16));
        pressFragile.setItem(
                MoldPressBlockEntity.SLOT_TEMPLATE, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        pressFragile.receive(16_000.0);

        // 3. Elytra -> infinite assembly mold
        MoldPressBlockEntity pressElytra =
                (MoldPressBlockEntity) level.getBlockEntity(PRESS_ELYTRA_POS);
        pressElytra.setItem(MoldPressBlockEntity.SLOT_CLAY, new ItemStack(Items.CLAY_BALL, 16));
        pressElytra.setItem(MoldPressBlockEntity.SLOT_TEMPLATE, new ItemStack(Items.ELYTRA));
        pressElytra.receive(16_000.0);

        // 4. Moldless divine_crystal_wafer in Mana Caster
        ManaCasterBlockEntity casterWafer =
                (ManaCasterBlockEntity) level.getBlockEntity(CASTER_WAFER_POS);
        int inorg =
                AveraPlatform.pushFluidToNeighbor(
                        level,
                        CASTER_WAFER_POS,
                        Direction.UP,
                        AveraConstants.INORGANIC_MANA_ID,
                        2_000);
        int org =
                AveraPlatform.pushFluidToNeighbor(
                        level,
                        CASTER_WAFER_POS,
                        Direction.UP,
                        AveraConstants.ORGANIC_MANA_ID,
                        2_000);
        checks.check(
                "s5.caster_wafer.fluids_loaded",
                inorg == 2_000 && org == 2_000,
                "inorg=" + inorg + ", org=" + org);
        casterWafer.setItem(1, AveraPlatform.itemStack("mhera:energy_crystal", 1));
        casterWafer.setItem(2, AveraPlatform.itemStack("mhera:silicon_dioxide_dust", 2));
        casterWafer.setItem(3, AveraPlatform.itemStack("mhera:gold_plate", 2));
        casterWafer.receive(100_000.0);
    }

    private void setupPhase2(
            ServerLevel level, ItemStack fragileMold, ItemStack elytraMold, QaChecks checks) {
        QaChecks.placeBlock(
                level, CASTER_FRAGILE_POS, AveraConstants.MANA_CASTER_ID, Direction.SOUTH);
        QaChecks.placeBlock(
                level, ASSEMBLER_ELYTRA_POS, AveraConstants.MANA_ASSEMBLER_ID, Direction.SOUTH);

        ManaCasterBlockEntity casterFragile =
                (ManaCasterBlockEntity) level.getBlockEntity(CASTER_FRAGILE_POS);
        AveraPlatform.pushFluidToNeighbor(
                level, CASTER_FRAGILE_POS, Direction.UP, AveraConstants.INORGANIC_MANA_ID, 4_000);
        AveraPlatform.pushFluidToNeighbor(
                level, CASTER_FRAGILE_POS, Direction.UP, AveraConstants.ORGANIC_MANA_ID, 6_000);
        casterFragile.setItem(AbstractFabricatorBlockEntity.SLOT_MOLD, fragileMold);
        casterFragile.setItem(1, AveraPlatform.itemStack("mhera:dense_gold_plate", 2));
        casterFragile.setItem(2, AveraPlatform.itemStack("mhera:iridium_shard", 2));
        casterFragile.setItem(3, new ItemStack(Items.APPLE, 1));
        casterFragile.receive(128_000.0);

        ManaAssemblerBlockEntity assembler =
                (ManaAssemblerBlockEntity) level.getBlockEntity(ASSEMBLER_ELYTRA_POS);
        AveraPlatform.pushFluidToNeighbor(
                level,
                ASSEMBLER_ELYTRA_POS,
                Direction.UP,
                AveraConstants.INORGANIC_MANA_ID,
                4_000);
        AveraPlatform.pushFluidToNeighbor(
                level, ASSEMBLER_ELYTRA_POS, Direction.UP, AveraConstants.ORGANIC_MANA_ID, 4_000);
        assembler.setItem(AbstractFabricatorBlockEntity.SLOT_MOLD, elytraMold);
        assembler.setItem(1, AveraPlatform.itemStack("mhera:carbon_plate", 4));
        assembler.setItem(2, new ItemStack(Items.PHANTOM_MEMBRANE, 4));
        assembler.setItem(3, AveraPlatform.itemStack("mhera:electric_motor", 1));
        assembler.receive(128_000.0);

        checks.check("s5.phase2.machines_staged", true, "fragileCaster+assembler ready");
    }
}
