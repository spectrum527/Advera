package com.advera.avera.config;

import com.advera.avera.common.config.AveraConfigDefaults;
import com.advera.avera.common.config.AveraConfigDefaults.AveraConfigSnapshot;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraftforge.common.ForgeConfigSpec;

/** Forge 1.19.2 server/common configuration mirroring {@link AveraConfigDefaults}. */
public final class AveraConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_DRAGON_EGG_REPLICATION;
    public static final ForgeConfigSpec.DoubleValue PLAYER_CREATED_IRON_GOLEM_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue ENABLE_AETHER_KEY_RECASTING;
    public static final ForgeConfigSpec.DoubleValue EXECUTIONER_BASE_DAMAGE;
    public static final ForgeConfigSpec.IntValue ENCHANT_UPGRADER_MAX_OVERCAP;
    public static final ForgeConfigSpec.IntValue ENCHANT_UPGRADER_GLOBAL_HARD_CAP;
    public static final ForgeConfigSpec.IntValue BOMB_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue BOMB_CENTER_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue BOMB_RADIUS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>>
            EXTRA_FORBIDDEN_UPGRADE_ENCHANTMENTS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("gameplay");
        ENABLE_DRAGON_EGG_REPLICATION =
                builder.comment(
                                "Allow fragile mold imprinting and casting of Ice and Fire dragon eggs (default: false).")
                        .define(
                                "enableDragonEggReplication",
                                AveraConfigDefaults.ENABLE_DRAGON_EGG_REPLICATION);
        PLAYER_CREATED_IRON_GOLEM_MULTIPLIER =
                builder.comment(
                                "Fluid harvest yield multiplier for player-created Iron Golems in the High-Voltage Executioner.")
                        .defineInRange(
                                "playerCreatedIronGolemMultiplier",
                                AveraConfigDefaults.PLAYER_CREATED_IRON_GOLEM_MULTIPLIER,
                                0.0,
                                10.0);
        ENABLE_AETHER_KEY_RECASTING =
                builder.comment(
                                "Allow moldless recasting of Aether dungeon keys when The Aether is loaded.")
                        .define(
                                "enableAetherKeyRecasting",
                                AveraConfigDefaults.ENABLE_AETHER_KEY_RECASTING);
        EXECUTIONER_BASE_DAMAGE =
                builder.comment(
                                "Base damage per pulse per target dealt by the High-Voltage Executioner.")
                        .defineInRange(
                                "executionerBaseDamage",
                                AveraConfigDefaults.EXECUTIONER_BASE_DAMAGE,
                                1.0,
                                100.0);
        builder.pop();

        builder.push("enchantment_upgrader");
        ENCHANT_UPGRADER_MAX_OVERCAP =
                builder.comment(
                                "Maximum levels above an enchantment's vanilla max level allowed by the Mana Enchantment Upgrader.")
                        .defineInRange(
                                "enchantUpgraderMaxOvercap",
                                AveraConfigDefaults.ENCHANT_UPGRADER_MAX_OVERCAP,
                                0,
                                10);
        ENCHANT_UPGRADER_GLOBAL_HARD_CAP =
                builder.comment(
                                "Global maximum level ceiling enforced by the Mana Enchantment Upgrader.")
                        .defineInRange(
                                "enchantUpgraderGlobalHardCap",
                                AveraConfigDefaults.ENCHANT_UPGRADER_GLOBAL_HARD_CAP,
                                1,
                                20);
        EXTRA_FORBIDDEN_UPGRADE_ENCHANTMENTS =
                builder.comment(
                                "Additional enchantment IDs forbidden from being upgraded in the Mana Enchantment Upgrader (avera:arcane_strike and avera:decay are always forbidden).")
                        .defineListAllowEmpty(
                                List.of("extraForbiddenEnchantments"),
                                List::of,
                                o -> o instanceof String s && s.contains(":"));
        builder.pop();

        builder.push("mana_bomb");
        BOMB_COOLDOWN_TICKS =
                builder.comment("Item cooldown in ticks after throwing an Unstable Mana Bomb.")
                        .defineInRange(
                                "bombCooldownTicks",
                                AveraConfigDefaults.BOMB_COOLDOWN_TICKS,
                                0,
                                200);
        BOMB_CENTER_DAMAGE =
                builder.comment("Armor-bypassing magic damage at center of Unstable Mana Bomb.")
                        .defineInRange(
                                "bombCenterDamage",
                                AveraConfigDefaults.BOMB_CENTER_DAMAGE,
                                1.0,
                                200.0);
        BOMB_RADIUS =
                builder.comment(
                                "Blast radius in blocks of Unstable Mana Bomb (never breaks blocks).")
                        .defineInRange("bombRadius", AveraConfigDefaults.BOMB_RADIUS, 1.0, 16.0);
        builder.pop();

        SPEC = builder.build();
    }

    private AveraConfig() {}

    public static boolean enableDragonEggReplication() {
        return SPEC.isLoaded()
                ? ENABLE_DRAGON_EGG_REPLICATION.get()
                : AveraConfigDefaults.ENABLE_DRAGON_EGG_REPLICATION;
    }

    public static double playerCreatedIronGolemMultiplier() {
        return SPEC.isLoaded()
                ? PLAYER_CREATED_IRON_GOLEM_MULTIPLIER.get()
                : AveraConfigDefaults.PLAYER_CREATED_IRON_GOLEM_MULTIPLIER;
    }

    public static boolean enableAetherKeyRecasting() {
        return SPEC.isLoaded()
                ? ENABLE_AETHER_KEY_RECASTING.get()
                : AveraConfigDefaults.ENABLE_AETHER_KEY_RECASTING;
    }

    public static double executionerBaseDamage() {
        return SPEC.isLoaded()
                ? EXECUTIONER_BASE_DAMAGE.get()
                : AveraConfigDefaults.EXECUTIONER_BASE_DAMAGE;
    }

    public static int enchantUpgraderMaxOvercap() {
        return SPEC.isLoaded()
                ? ENCHANT_UPGRADER_MAX_OVERCAP.get()
                : AveraConfigDefaults.ENCHANT_UPGRADER_MAX_OVERCAP;
    }

    public static int enchantUpgraderGlobalHardCap() {
        return SPEC.isLoaded()
                ? ENCHANT_UPGRADER_GLOBAL_HARD_CAP.get()
                : AveraConfigDefaults.ENCHANT_UPGRADER_GLOBAL_HARD_CAP;
    }

    public static int bombCooldownTicks() {
        return SPEC.isLoaded()
                ? BOMB_COOLDOWN_TICKS.get()
                : AveraConfigDefaults.BOMB_COOLDOWN_TICKS;
    }

    public static double bombCenterDamage() {
        return SPEC.isLoaded() ? BOMB_CENTER_DAMAGE.get() : AveraConfigDefaults.BOMB_CENTER_DAMAGE;
    }

    public static double bombRadius() {
        return SPEC.isLoaded() ? BOMB_RADIUS.get() : AveraConfigDefaults.BOMB_RADIUS;
    }

    public static Set<String> extraForbiddenEnchantments() {
        if (!SPEC.isLoaded()) {
            return Set.of();
        }
        return EXTRA_FORBIDDEN_UPGRADE_ENCHANTMENTS.get().stream()
                .map(Object::toString)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static AveraConfigSnapshot snapshot() {
        return new AveraConfigSnapshot(
                enableDragonEggReplication(),
                playerCreatedIronGolemMultiplier(),
                enableAetherKeyRecasting(),
                executionerBaseDamage(),
                enchantUpgraderMaxOvercap(),
                enchantUpgraderGlobalHardCap(),
                bombCooldownTicks(),
                bombCenterDamage(),
                bombRadius());
    }
}
