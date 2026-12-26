package com.advera.avera.qa;

import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.power.FeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Exercise the host saber crafted with radiant copper, including its player tick and save data. */
final class SaberChecks {
    private static final BlockPos STORAGE = new BlockPos(42, QaChecks.FLOOR_Y + 1, 68);

    private static void stats(QaChecks checks, String name, ItemStack saber, int expected) {
        double[] values = new double[2];
        saber.forEachModifier(
                EquipmentSlot.MAINHAND,
                (key, modifier) -> {
                    if (key.equals(Attributes.ATTACK_DAMAGE)) values[0] += modifier.amount();
                    if (key.equals(Attributes.ATTACK_SPEED)) values[1] += modifier.amount();
                });
        checks.check(
                "gear.saber." + name,
                values[0] == expected
                        && Math.abs(values[1] + 2.4) < .0001
                        && !saber.isDamageableItem()
                        && saber.getDamageValue() == 0,
                "damage=" + values[0] + ", speed=" + values[1] + ", FE=" + FeItems.stored(saber));
    }

    static void exercise(ServerLevel level, QaChecks checks, ItemStack saber) {
        var player = AveraPlatform.getFakePlayer(level);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, saber);
        var item = saber.getItem();
        var nano = new ItemStack(QaChecks.item("mhera:nano_saber"));
        checks.check(
                "gear.saber.battery",
                FeItems.canCharge(saber)
                        && !FeItems.canDischarge(saber)
                        && FeItems.capacity(saber) == 640000
                        && FeItems.capacity(saber) == FeItems.capacity(nano)
                        && FeItems.stored(saber) == 0);
        item.use(level, player, hand);
        checks.check(
                "gear.saber.charge_limit",
                FeItems.charge(saber, 10000) == 2000 && FeItems.charge(nano, 10000) == 2000);
        stats(checks, "empty_did_not_start", saber, 4);
        item.use(level, player, hand);
        stats(checks, "on", saber, 20);
        item.use(level, player, hand);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        checks.check("gear.saber.no_standby_cost_when_off", FeItems.stored(saber) == 2000);
        stats(checks, "off", saber, 4);
        item.use(level, player, hand);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        checks.check(
                "gear.saber.idle",
                FeItems.stored(saber) == 1744,
                "remaining=" + FeItems.stored(saber));
        var target = QaPlatform.spawnCow(level, 21, 65, 50);
        AveraPlatform.hurtEntity(target, level, level.damageSources().playerAttack(player), 4);
        target.discard();
        checks.check(
                "gear.saber.strike",
                FeItems.stored(saber) == 144,
                "remaining=" + FeItems.stored(saber));
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        FeItems.charge(saber, 1456);
        stats(checks, "auto_off", saber, 4);
        item.use(level, player, hand);
        var next = QaPlatform.spawnCow(level, 21, 65, 50);
        AveraPlatform.hurtEntity(next, level, level.damageSources().playerAttack(player), 4);
        next.discard();
        checks.check(
                "gear.saber.empty_after_strike",
                FeItems.stored(saber) == 0 && saber.getCount() == 1);
        FeItems.charge(saber, 1876);
        stats(checks, "depleted_did_not_restart", saber, 4);
        item.use(level, player, hand);
        stats(checks, "recharged", saber, 20);
        level.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(STORAGE)).setItem(0, saber.copy());
        player.setItemInHand(hand, ItemStack.EMPTY);
    }

    static void read(ServerLevel level, QaChecks checks) {
        var chest = (ChestBlockEntity) level.getBlockEntity(STORAGE);
        ItemStack stack = chest.getItem(0);
        checks.check(
                "gear.saber.persisted_charge",
                stack.is(QaChecks.item("mhera:quantum_saber")) && FeItems.stored(stack) == 1876);
        stats(checks, "persisted_switch", stack, 20);
    }
}
