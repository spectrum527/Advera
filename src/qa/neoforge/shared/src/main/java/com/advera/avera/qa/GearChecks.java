package com.advera.avera.qa;

import com.advera.avera.common.gear.RadiantGear;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;

/** In-world regression cases for real recipe manager, brewing mixes, attributes and hit events. */
final class GearChecks {
    private static final String COPPER = "avera:radiant_copper_";

    private static ItemStack item(String id) {
        return new ItemStack(QaChecks.item(id));
    }

    private static ItemStack craft(ServerLevel level, ItemStack... parts) {
        var grid = CraftingInput.of(2, parts.length / 2, List.of(parts));
        return level.getServer()
                .getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(holder -> GearTestPlatform.assemble(level, holder.value(), grid))
                .orElse(ItemStack.EMPTY);
    }

    private static double attribute(ItemStack stack, net.minecraft.core.Holder<Attribute> key) {
        return stack.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().stream()
                .filter(e -> e.attribute().equals(key))
                .mapToDouble(e -> e.modifier().amount())
                .sum();
    }

    static void run(ServerLevel level, QaChecks checks) {
        for (String name :
                List.of("radiant_copper_solution", "radiant_copper_ingot", "ominous_powder")) {
            checks.check(
                    "gear.chem." + name,
                    ChemicalReactionRecipes.all().stream()
                            .anyMatch(r -> r.id().equals("avera:chemical_reaction/" + name)));
        }
        var recipe = ProcessingMachine.recipe("macerator", COPPER + "ingot", tag -> false);
        checks.check(
                "gear.macerator",
                recipe != null
                        && recipe.output().equals(COPPER + "dust")
                        && recipe.outputCount() == 1);
        var ingot = item(COPPER + "ingot");
        if (QaChecks.hasItem("aether:netherite_gloves") || Boolean.getBoolean("avera.qa.aether")) {
            var gloves = craft(level, item("aether:netherite_gloves"), ingot);
            checks.check(
                    "gear.aether.gloves",
                    gloves.is(QaChecks.item(COPPER + "gloves"))
                            && gloves.getMaxDamage() == 3048
                            && gloves.getItem().getClass()
                                    == QaChecks.item("aether:netherite_gloves").getClass()
                            && AveraPlatform.hasItemTag(gloves, "aether:accessories_gloves"),
                    gloves.toString());
        } else checks.check("gear.aether.optional", !QaChecks.hasItem(COPPER + "gloves"));
        var kinds = new ArrayList<>(RadiantGear.BASIC);
        if (QaChecks.hasItem("minecraft:netherite_spear")) kinds.addAll(RadiantGear.MODERN);
        for (var kind : kinds) {
            var base =
                    item(
                            "minecraft:"
                                    + (Set.of("trident", "shield", "bow", "crossbow").contains(kind)
                                            ? ""
                                            : "netherite_")
                                    + kind);
            base.set(DataComponents.CUSTOM_NAME, Component.literal("Aster"));
            if (base.getMaxDamage() > 0) base.setDamageValue(7);
            AveraPlatform.setEnchantmentLevel(level, base, "minecraft:unbreaking", 2);
            var upgraded =
                    kind.equals("trident")
                            ? craft(level, base, ingot, ingot, ingot)
                            : craft(level, ingot, base);
            checks.check(
                    "gear.upgrade." + kind,
                    upgraded.is(QaChecks.item(COPPER + kind))
                            && upgraded.getHoverName().getString().equals("Aster")
                            && upgraded.getDamageValue() == base.getDamageValue()
                            && AveraPlatform.enchantmentLevel(
                                            level, upgraded, "minecraft:unbreaking")
                                    == 2,
                    "result="
                            + upgraded
                            + ", durability="
                            + upgraded.getMaxDamage()
                            + ", original="
                            + base.getMaxDamage());
            if (base.getMaxDamage() > 0)
                checks.check(
                        "gear.durability." + kind, upgraded.getMaxDamage() > base.getMaxDamage());
            if (Set.of("sword", "axe", "pickaxe", "shovel", "hoe", "spear").contains(kind)) {
                double speed = attribute(upgraded, Attributes.ATTACK_SPEED);
                checks.check(
                        "gear.stats." + kind,
                        attribute(upgraded, Attributes.ATTACK_DAMAGE)
                                        == attribute(base, Attributes.ATTACK_DAMAGE)
                                && speed > attribute(base, Attributes.ATTACK_SPEED),
                        "speed="
                                + speed
                                + ", damage="
                                + attribute(upgraded, Attributes.ATTACK_DAMAGE));
            }
            if (Set.of("helmet", "chestplate", "leggings", "boots").contains(kind)) {
                for (var stat :
                        List.of(
                                Attributes.ARMOR,
                                Attributes.ARMOR_TOUGHNESS,
                                Attributes.KNOCKBACK_RESISTANCE))
                    checks.check(
                            "gear.armor." + kind + "." + stat.value().getDescriptionId(),
                            attribute(upgraded, stat) == attribute(base, stat));
            }
            GearTestPlatform.checkProperties(checks, kind, upgraded);
        }
        checks.check(
                "gear.no_shortcut",
                craft(level, new ItemStack(Items.TRIDENT), ingot).isEmpty()
                        && craft(level, new ItemStack(Items.DIAMOND_SWORD), ingot).isEmpty());
        var saber = item("avera:quantum_saber");
        var saberGrid =
                CraftingInput.of(
                        3,
                        2,
                        List.of(
                                ItemStack.EMPTY,
                                item("mhera:lapotron_crystal"),
                                ItemStack.EMPTY,
                                ingot,
                                item("mhera:nano_saber"),
                                ingot));
        var crafted =
                level.getServer()
                        .getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, saberGrid, level)
                        .map(r -> GearTestPlatform.assemble(level, r.value(), saberGrid))
                        .orElse(ItemStack.EMPTY);
        checks.check("gear.craft.saber", crafted.is(saber.getItem()));
        SaberChecks.exercise(level, checks, crafted);
        var stone = Blocks.STONE.defaultBlockState();
        checks.check(
                "gear.mining",
                item(COPPER + "pickaxe").getDestroySpeed(stone)
                        > new ItemStack(Items.NETHERITE_PICKAXE).getDestroySpeed(stone));
        checks.check(
                "gear.shield_damage",
                attribute(item(COPPER + "shield"), Attributes.ATTACK_DAMAGE) == 7);
        for (var brew : RadiantGear.BREWS) {
            var engine = level.potionBrewing();
            var bottle = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
            var base = engine.mix(item("avera:" + brew.ingredient()), bottle);
            var extended = engine.mix(new ItemStack(Items.REDSTONE), base.copy());
            var strong = engine.mix(new ItemStack(Items.GLOWSTONE_DUST), base.copy());
            int index = 0;
            for (var stack : List.of(base, extended, strong)) {
                var effects = stack.get(DataComponents.POTION_CONTENTS).getAllEffects().iterator();
                checks.check(
                        "gear.brew." + brew.name() + index, effects.hasNext(), stack.toString());
                var effect = effects.next();
                checks.check(
                        "gear.effect." + brew.name() + index,
                        effect.getEffect()
                                        .equals(
                                                brew.name().equals("defense")
                                                        ? GearTestPlatform.resistance()
                                                        : MobEffects.BAD_OMEN)
                                && effect.getDuration() == new int[] {3600, 9600, 1800}[index]
                                && effect.getAmplifier() == (index == 2 ? 1 : 0),
                        effect.toString());
                index++;
            }
        }
        var player = AveraPlatform.getFakePlayer(level);
        for (String kind : List.of("bow", "crossbow")) {
            for (String first : List.of("minecraft:infinity", "minecraft:mending")) {
                var weapon = item(COPPER + kind);
                var book = new ItemStack(Items.ENCHANTED_BOOK);
                AveraPlatform.setEnchantmentLevel(level, weapon, first, 1);
                AveraPlatform.setEnchantmentLevel(
                        level,
                        book,
                        first.endsWith("mending") ? "minecraft:infinity" : "minecraft:mending",
                        1);
                var event = GearTestPlatform.anvil(weapon, book, player);
                NeoForge.EVENT_BUS.post(event);
                var output = event.getOutput();
                checks.check(
                        "gear.anvil." + kind + "." + first,
                        AveraPlatform.enchantmentLevel(level, output, "minecraft:infinity") == 1
                                && AveraPlatform.enchantmentLevel(
                                                level, output, "minecraft:mending")
                                        == 1,
                        output.toString());
            }
        }
        // Legacy versions finish loading on release. The 26.x versions do it during use.
        for (boolean infinite : List.of(false, true)) {
            var bow = item(COPPER + "crossbow");
            if (infinite) AveraPlatform.setEnchantmentLevel(level, bow, "minecraft:infinity", 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, bow);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 2));
            int arrows = player.getInventory().countItem(Items.ARROW);
            bow.getItem().use(level, player, InteractionHand.MAIN_HAND);
            int duration = bow.getUseDuration(player);
            for (int t = 1; t <= 30; t++) bow.getItem().onUseTick(level, player, bow, duration - t);
            bow.getItem().releaseUsing(bow, level, player, duration - 30);
            int spent = arrows - player.getInventory().countItem(Items.ARROW);
            checks.check(
                    "gear.crossbow." + (infinite ? "infinite" : "normal"),
                    CrossbowItem.isCharged(bow) && spent == (infinite ? 0 : 1),
                    "spent=" + spent + ", charged=" + CrossbowItem.isCharged(bow));
            player.stopUsingItem();
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        combat(level, checks);
    }

    private static void combat(ServerLevel level, QaChecks checks) {
        var player = AveraPlatform.getFakePlayer(level);
        player.setPos(22, 65, 50);
        var mob = QaPlatform.spawnZombie(level, 20, 65, 50);
        for (var slot :
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET)) {
            mob.setItemSlot(
                    slot,
                    item(
                            COPPER
                                    + switch (slot) {
                                        case HEAD -> "helmet";
                                        case CHEST -> "chestplate";
                                        case LEGS -> "leggings";
                                        default -> "boots";
                                    }));
        }
        AveraPlatform.hurtEntity(mob, level, level.damageSources().playerAttack(player), 5);
        checks.check("gear.suit", player.hasEffect(MobEffects.WEAKNESS));
        player.removeEffect(MobEffects.WEAKNESS);
        mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        mob.invulnerableTime = 0;
        AveraPlatform.hurtEntity(mob, level, level.damageSources().playerAttack(player), 5);
        checks.check("gear.partial_suit", !player.hasEffect(MobEffects.WEAKNESS));
        mob.discard();
        float baseline = 0;
        for (String id : List.of("minecraft:bow", COPPER + "bow", COPPER + "crossbow")) {
            var target = QaPlatform.spawnZombie(level, 20, 65, 50);
            for (var slot :
                    List.of(
                            EquipmentSlot.HEAD,
                            EquipmentSlot.CHEST,
                            EquipmentSlot.LEGS,
                            EquipmentSlot.FEET)) target.setItemSlot(slot, ItemStack.EMPTY);
            target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            target.getAttributes().getInstance(Attributes.ARMOR).setBaseValue(12);
            var arrow = GearTestPlatform.arrow(level, player, item(id));
            float before = target.getHealth();
            AveraPlatform.hurtEntity(target, level, level.damageSources().arrow(arrow, player), 6);
            float lost = before - target.getHealth();
            if (id.startsWith("minecraft:")) baseline = lost;
            else
                checks.check(
                        "gear.arrow." + id,
                        baseline > 0 && baseline < 6 && Math.abs(lost - 1.5 * baseline) < .01,
                        "base=" + baseline + ", total=" + lost);
            target.discard();
        }
        var spear = item(COPPER + "trident");
        AveraPlatform.setEnchantmentLevel(level, spear, "minecraft:channeling", 1);
        GearTestPlatform.checkChanneling(level, player, spear, checks);
        spear = item(COPPER + "trident");
        AveraPlatform.setEnchantmentLevel(level, spear, "minecraft:riptide", 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, spear);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        spear.getItem().use(level, player, InteractionHand.MAIN_HAND);
        checks.check("gear.riptide.start", player.isUsingItem() && !player.isInWaterOrRain());
        spear.getItem().releaseUsing(spear, level, player, spear.getUseDuration(player) - 15);
        checks.check(
                "gear.riptide.launch",
                player.isAutoSpinAttack() && player.getDeltaMovement().length() > 1.0);
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
}
