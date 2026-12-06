package com.advera.avera;

import com.advera.avera.common.config.AveraConfigDefaults;
import com.advera.avera.common.config.AveraConfigDefaults.AveraConfigSnapshot;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** NeoForge common configuration for Advera exposing all {@link AveraConfigDefaults} knobs. */
public final class AveraConfig {

    private static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue ENABLE_DRAGON_EGG_REPLICATION;
    private static final ModConfigSpec.DoubleValue PLAYER_CREATED_IRON_GOLEM_MULTIPLIER;
    private static final ModConfigSpec.BooleanValue ENABLE_AETHER_KEY_RECASTING;
    private static final ModConfigSpec.DoubleValue EXECUTIONER_BASE_DAMAGE;
    private static final ModConfigSpec.IntValue ENCHANT_UPGRADER_MAX_OVERCAP;
    private static final ModConfigSpec.IntValue ENCHANT_UPGRADER_GLOBAL_HARD_CAP;
    private static final ModConfigSpec.ConfigValue<List<? extends String>>
            EXTRA_FORBIDDEN_ENCHANTMENTS;
    private static final ModConfigSpec.IntValue BOMB_COOLDOWN_TICKS;
    private static final ModConfigSpec.DoubleValue BOMB_CENTER_DAMAGE;
    private static final ModConfigSpec.DoubleValue BOMB_RADIUS;

    static {
        var b = new ModConfigSpec.Builder();
        b.push("balance");
        ENABLE_DRAGON_EGG_REPLICATION =
                b.comment("Enable fragile mold replication for Ice and Fire dragon eggs.")
                        .define(
                                "enableDragonEggReplication",
                                AveraConfigDefaults.ENABLE_DRAGON_EGG_REPLICATION);
        PLAYER_CREATED_IRON_GOLEM_MULTIPLIER =
                b.comment("Fluid harvest multiplier for player-built Iron Golems.")
                        .defineInRange(
                                "playerCreatedIronGolemMultiplier",
                                AveraConfigDefaults.PLAYER_CREATED_IRON_GOLEM_MULTIPLIER,
                                0.0,
                                1.0);
        ENABLE_AETHER_KEY_RECASTING =
                b.comment("Enable moldless recasting recipes for Aether dungeon keys.")
                        .define(
                                "enableAetherKeyRecasting",
                                AveraConfigDefaults.ENABLE_AETHER_KEY_RECASTING);
        EXECUTIONER_BASE_DAMAGE =
                b.comment("Base damage per pulse per target in the High-Voltage Executioner.")
                        .defineInRange(
                                "executionerBaseDamage",
                                AveraConfigDefaults.EXECUTIONER_BASE_DAMAGE,
                                1.0,
                                100.0);
        b.pop();

        b.push("enchantment_upgrader");
        ENCHANT_UPGRADER_MAX_OVERCAP =
                b.comment("Maximum enchantment levels above vanilla max level.")
                        .defineInRange(
                                "enchantUpgraderMaxOvercap",
                                AveraConfigDefaults.ENCHANT_UPGRADER_MAX_OVERCAP,
                                0,
                                10);
        ENCHANT_UPGRADER_GLOBAL_HARD_CAP =
                b.comment("Global hard cap on upgraded enchantment level.")
                        .defineInRange(
                                "enchantUpgraderGlobalHardCap",
                                AveraConfigDefaults.ENCHANT_UPGRADER_GLOBAL_HARD_CAP,
                                1,
                                20);
        EXTRA_FORBIDDEN_ENCHANTMENTS =
                b.comment(
                                "Additional enchantment IDs forbidden in the Mana Enchantment"
                                        + " Upgrader (unioned with"
                                        + " #avera:upgrade_forbidden_enchantments).")
                        .defineListAllowEmpty(
                                "extraForbiddenEnchantments",
                                List::of,
                                () -> "",
                                o -> o instanceof String s && !s.isBlank());
        b.pop();

        b.push("unstable_mana_bomb");
        BOMB_COOLDOWN_TICKS =
                b.comment("Throw cooldown in ticks for Unstable Mana Bombs.")
                        .defineInRange(
                                "bombCooldownTicks",
                                AveraConfigDefaults.BOMB_COOLDOWN_TICKS,
                                0,
                                200);
        BOMB_CENTER_DAMAGE =
                b.comment("Center magic damage of Unstable Mana Bombs.")
                        .defineInRange(
                                "bombCenterDamage",
                                AveraConfigDefaults.BOMB_CENTER_DAMAGE,
                                1.0,
                                200.0);
        BOMB_RADIUS =
                b.comment("Blast radius in blocks for Unstable Mana Bombs.")
                        .defineInRange("bombRadius", AveraConfigDefaults.BOMB_RADIUS, 1.0, 16.0);
        b.pop();

        SPEC = b.build();
    }

    private AveraConfig() {}

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
    }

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

    public static Set<String> extraForbiddenEnchantments() {
        if (!SPEC.isLoaded()) {
            return Set.of();
        }
        Set<String> ids = new LinkedHashSet<>();
        for (String s : EXTRA_FORBIDDEN_ENCHANTMENTS.get()) {
            if (s != null && !s.isBlank()) {
                ids.add(s.trim());
            }
        }
        return Set.copyOf(ids);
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
