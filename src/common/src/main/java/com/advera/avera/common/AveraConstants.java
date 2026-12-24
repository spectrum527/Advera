package com.advera.avera.common;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Single source of truth for all Advera registry IDs, fluid definitions, machine electrical specs,
 * and gameplay constants shared across all loader targets.
 */
public final class AveraConstants {

    public static final String MOD_ID = "avera";
    public static final String CREATIVE_TAB_PATH = "main";
    public static final String CREATIVE_TAB_ID = id(CREATIVE_TAB_PATH);

    /** Standard bucket / cell volume in millibuckets. */
    public static final int FLUID_UNIT_MB = 1_000;

    // -------------------------------------------------------------------------
    // Compatibility values for ProcessingUpgrades.stats; never restrict FE transport
    // -------------------------------------------------------------------------
    public static final int TIER_LV = 1;
    public static final int TIER_MV = 2;
    public static final int TIER_HV = 3;
    public static final int TIER_EV = 4;

    // -------------------------------------------------------------------------
    // Machine IDs (10 machines)
    // -------------------------------------------------------------------------
    public static final String SOLAR_MANA_CONVERTER_PATH = "solar_mana_converter";
    public static final String THERMAL_MANA_CONVERTER_PATH = "thermal_mana_converter";
    public static final String MANA_FLUID_GENERATOR_PATH = "mana_fluid_generator";
    public static final String MOLD_PRESS_PATH = "mold_press";
    public static final String MANA_CASTER_PATH = "mana_caster";
    public static final String MANA_ASSEMBLER_PATH = "mana_assembler";
    public static final String HIGH_VOLTAGE_EXECUTIONER_PATH = "high_voltage_executioner";
    public static final String MANA_QUENCHER_PATH = "mana_quencher";
    public static final String MANA_BOMB_MAKER_PATH = "mana_bomb_maker";
    public static final String MANA_ENCHANTMENT_UPGRADER_PATH = "mana_enchantment_upgrader";

    public static final String SOLAR_MANA_CONVERTER_ID = id(SOLAR_MANA_CONVERTER_PATH);
    public static final String THERMAL_MANA_CONVERTER_ID = id(THERMAL_MANA_CONVERTER_PATH);
    public static final String MANA_FLUID_GENERATOR_ID = id(MANA_FLUID_GENERATOR_PATH);
    public static final String MOLD_PRESS_ID = id(MOLD_PRESS_PATH);
    public static final String MANA_CASTER_ID = id(MANA_CASTER_PATH);
    public static final String MANA_ASSEMBLER_ID = id(MANA_ASSEMBLER_PATH);
    public static final String HIGH_VOLTAGE_EXECUTIONER_ID = id(HIGH_VOLTAGE_EXECUTIONER_PATH);
    public static final String MANA_QUENCHER_ID = id(MANA_QUENCHER_PATH);
    public static final String MANA_BOMB_MAKER_ID = id(MANA_BOMB_MAKER_PATH);
    public static final String MANA_ENCHANTMENT_UPGRADER_ID = id(MANA_ENCHANTMENT_UPGRADER_PATH);

    public static final List<String> ALL_MACHINE_PATHS =
            List.of(
                    SOLAR_MANA_CONVERTER_PATH,
                    THERMAL_MANA_CONVERTER_PATH,
                    MANA_FLUID_GENERATOR_PATH,
                    MOLD_PRESS_PATH,
                    MANA_CASTER_PATH,
                    MANA_ASSEMBLER_PATH,
                    HIGH_VOLTAGE_EXECUTIONER_PATH,
                    MANA_QUENCHER_PATH,
                    MANA_BOMB_MAKER_PATH,
                    MANA_ENCHANTMENT_UPGRADER_PATH);

    // -------------------------------------------------------------------------
    // Fluid, Cell, and Bucket IDs + physical/visual specs
    // -------------------------------------------------------------------------
    public static final String INORGANIC_MANA_PATH = "inorganic_mana";
    public static final String RADIANT_COPPER_SOLUTION_PATH = "radiant_copper_solution";
    public static final String ORGANIC_MANA_PATH = "organic_mana";
    public static final String UNSTABLE_MANA_PATH = "unstable_mana";
    public static final String HEALING_HOT_SPRING_PATH = "healing_hot_spring";

    public static final String FLOWING_INORGANIC_MANA_PATH = "flowing_inorganic_mana";
    public static final String FLOWING_RADIANT_COPPER_SOLUTION_PATH =
            "flowing_radiant_copper_solution";
    public static final String FLOWING_ORGANIC_MANA_PATH = "flowing_organic_mana";
    public static final String FLOWING_UNSTABLE_MANA_PATH = "flowing_unstable_mana";
    public static final String FLOWING_HEALING_HOT_SPRING_PATH = "flowing_healing_hot_spring";

    public static final String INORGANIC_MANA_ID = id(INORGANIC_MANA_PATH);
    public static final String RADIANT_COPPER_SOLUTION_ID = id(RADIANT_COPPER_SOLUTION_PATH);
    public static final String ORGANIC_MANA_ID = id(ORGANIC_MANA_PATH);
    public static final String UNSTABLE_MANA_ID = id(UNSTABLE_MANA_PATH);
    public static final String HEALING_HOT_SPRING_ID = id(HEALING_HOT_SPRING_PATH);

    public static final String FLOWING_INORGANIC_MANA_ID = id(FLOWING_INORGANIC_MANA_PATH);
    public static final String FLOWING_RADIANT_COPPER_SOLUTION_ID =
            id(FLOWING_RADIANT_COPPER_SOLUTION_PATH);
    public static final String FLOWING_ORGANIC_MANA_ID = id(FLOWING_ORGANIC_MANA_PATH);
    public static final String FLOWING_UNSTABLE_MANA_ID = id(FLOWING_UNSTABLE_MANA_PATH);
    public static final String FLOWING_HEALING_HOT_SPRING_ID = id(FLOWING_HEALING_HOT_SPRING_PATH);

    public static final String INORGANIC_MANA_CELL_PATH = "inorganic_mana_cell";
    public static final String RADIANT_COPPER_SOLUTION_CELL_PATH = "radiant_copper_solution_cell";
    public static final String ORGANIC_MANA_CELL_PATH = "organic_mana_cell";
    public static final String UNSTABLE_MANA_CELL_PATH = "unstable_mana_cell";
    public static final String HEALING_HOT_SPRING_CELL_PATH = "healing_hot_spring_cell";

    public static final String INORGANIC_MANA_CELL_ID = id(INORGANIC_MANA_CELL_PATH);
    public static final String RADIANT_COPPER_SOLUTION_CELL_ID =
            id(RADIANT_COPPER_SOLUTION_CELL_PATH);
    public static final String ORGANIC_MANA_CELL_ID = id(ORGANIC_MANA_CELL_PATH);
    public static final String UNSTABLE_MANA_CELL_ID = id(UNSTABLE_MANA_CELL_PATH);
    public static final String HEALING_HOT_SPRING_CELL_ID = id(HEALING_HOT_SPRING_CELL_PATH);

    public static final String INORGANIC_MANA_BUCKET_PATH = "inorganic_mana_bucket";
    public static final String RADIANT_COPPER_SOLUTION_BUCKET_PATH =
            "radiant_copper_solution_bucket";
    public static final String ORGANIC_MANA_BUCKET_PATH = "organic_mana_bucket";
    public static final String UNSTABLE_MANA_BUCKET_PATH = "unstable_mana_bucket";
    public static final String HEALING_HOT_SPRING_BUCKET_PATH = "healing_hot_spring_bucket";

    public static final String INORGANIC_MANA_BUCKET_ID = id(INORGANIC_MANA_BUCKET_PATH);
    public static final String RADIANT_COPPER_SOLUTION_BUCKET_ID =
            id(RADIANT_COPPER_SOLUTION_BUCKET_PATH);
    public static final String ORGANIC_MANA_BUCKET_ID = id(ORGANIC_MANA_BUCKET_PATH);
    public static final String UNSTABLE_MANA_BUCKET_ID = id(UNSTABLE_MANA_BUCKET_PATH);
    public static final String HEALING_HOT_SPRING_BUCKET_ID = id(HEALING_HOT_SPRING_BUCKET_PATH);

    public static final int INORGANIC_MANA_COLOR = 0xFF58C4E8;
    public static final int RADIANT_COPPER_SOLUTION_COLOR = 0xFFF93E31;
    public static final int ORGANIC_MANA_COLOR = 0xFF38D478;
    public static final int UNSTABLE_MANA_COLOR = 0xFFD4388C;
    public static final int HEALING_HOT_SPRING_COLOR = 0xFF78E8D8;

    /**
     * Physical and registry specification for an Advera fluid.
     *
     * @param path registry path without namespace
     * @param id full fluid ID
     * @param flowingPath flowing fluid registry path
     * @param flowingId full flowing fluid ID
     * @param cellPath named cell item path
     * @param cellId full named cell item ID
     * @param bucketPath bucket item path
     * @param bucketId full bucket item ID
     * @param argbColor tint color in ARGB format
     * @param density fluid density (kg/m^3)
     * @param viscosity fluid viscosity
     * @param temperatureKelvin temperature in Kelvin
     * @param lightLevel emitted block light level (0..15)
     * @param canConvertToSource whether 2x2 infinite source conversion is permitted (always false)
     */
    public record FluidProperties(
            String path,
            String id,
            String flowingPath,
            String flowingId,
            String cellPath,
            String cellId,
            String bucketPath,
            String bucketId,
            int argbColor,
            int density,
            int viscosity,
            int temperatureKelvin,
            int lightLevel,
            boolean canConvertToSource) {}

    public static final FluidProperties INORGANIC_MANA_PROPS =
            new FluidProperties(
                    INORGANIC_MANA_PATH,
                    INORGANIC_MANA_ID,
                    FLOWING_INORGANIC_MANA_PATH,
                    FLOWING_INORGANIC_MANA_ID,
                    INORGANIC_MANA_CELL_PATH,
                    INORGANIC_MANA_CELL_ID,
                    INORGANIC_MANA_BUCKET_PATH,
                    INORGANIC_MANA_BUCKET_ID,
                    INORGANIC_MANA_COLOR,
                    1_500,
                    2_000,
                    320,
                    7,
                    false);

    public static final FluidProperties RADIANT_COPPER_SOLUTION_PROPS =
            new FluidProperties(
                    RADIANT_COPPER_SOLUTION_PATH,
                    RADIANT_COPPER_SOLUTION_ID,
                    FLOWING_RADIANT_COPPER_SOLUTION_PATH,
                    FLOWING_RADIANT_COPPER_SOLUTION_ID,
                    RADIANT_COPPER_SOLUTION_CELL_PATH,
                    RADIANT_COPPER_SOLUTION_CELL_ID,
                    RADIANT_COPPER_SOLUTION_BUCKET_PATH,
                    RADIANT_COPPER_SOLUTION_BUCKET_ID,
                    RADIANT_COPPER_SOLUTION_COLOR,
                    1_500,
                    2_000,
                    320,
                    7,
                    false);

    public static final FluidProperties ORGANIC_MANA_PROPS =
            new FluidProperties(
                    ORGANIC_MANA_PATH,
                    ORGANIC_MANA_ID,
                    FLOWING_ORGANIC_MANA_PATH,
                    FLOWING_ORGANIC_MANA_ID,
                    ORGANIC_MANA_CELL_PATH,
                    ORGANIC_MANA_CELL_ID,
                    ORGANIC_MANA_BUCKET_PATH,
                    ORGANIC_MANA_BUCKET_ID,
                    ORGANIC_MANA_COLOR,
                    1_100,
                    1_800,
                    310,
                    7,
                    false);

    public static final FluidProperties UNSTABLE_MANA_PROPS =
            new FluidProperties(
                    UNSTABLE_MANA_PATH,
                    UNSTABLE_MANA_ID,
                    FLOWING_UNSTABLE_MANA_PATH,
                    FLOWING_UNSTABLE_MANA_ID,
                    UNSTABLE_MANA_CELL_PATH,
                    UNSTABLE_MANA_CELL_ID,
                    UNSTABLE_MANA_BUCKET_PATH,
                    UNSTABLE_MANA_BUCKET_ID,
                    UNSTABLE_MANA_COLOR,
                    1_600,
                    2_200,
                    450,
                    10,
                    false);

    public static final FluidProperties HEALING_HOT_SPRING_PROPS =
            new FluidProperties(
                    HEALING_HOT_SPRING_PATH,
                    HEALING_HOT_SPRING_ID,
                    FLOWING_HEALING_HOT_SPRING_PATH,
                    FLOWING_HEALING_HOT_SPRING_ID,
                    HEALING_HOT_SPRING_CELL_PATH,
                    HEALING_HOT_SPRING_CELL_ID,
                    HEALING_HOT_SPRING_BUCKET_PATH,
                    HEALING_HOT_SPRING_BUCKET_ID,
                    HEALING_HOT_SPRING_COLOR,
                    1_020,
                    1_050,
                    315,
                    5,
                    false);

    public static final List<FluidProperties> ALL_FLUIDS =
            List.of(
                    INORGANIC_MANA_PROPS,
                    ORGANIC_MANA_PROPS,
                    UNSTABLE_MANA_PROPS,
                    HEALING_HOT_SPRING_PROPS,
                    RADIANT_COPPER_SOLUTION_PROPS);

    private static final Map<String, FluidProperties> FLUID_BY_PATH =
            ALL_FLUIDS.stream()
                    .collect(
                            Collectors.toUnmodifiableMap(
                                    FluidProperties::path, Function.identity()));

    private static final Map<String, FluidProperties> FLUID_BY_ID =
            ALL_FLUIDS.stream()
                    .collect(
                            Collectors.toUnmodifiableMap(FluidProperties::id, Function.identity()));

    // -------------------------------------------------------------------------
    // World fluid contact behavior constants
    // -------------------------------------------------------------------------
    public static final int UNSTABLE_MANA_BURN_INTERVAL_TICKS = 20;
    public static final float UNSTABLE_MANA_BURN_DAMAGE = 2.0f;

    public static final int HEALING_SPRING_INTERVAL_TICKS = 20;
    public static final float HEALING_SPRING_HEAL_AMOUNT = 2.0f;
    public static final int HEALING_SPRING_REGEN_DURATION_TICKS = 40;
    public static final int HEALING_SPRING_REGEN_AMPLIFIER = 1;

    public static final int HEALING_BOMB_FLUID_COST_MB = 100;
    public static final int HEALING_BOMB_FE_PER_TICK = 16;
    public static final int HEALING_BOMB_DURATION_TICKS = 100;
    public static final double HEALING_BOMB_RADIUS = 4.0;
    public static final float HEALING_BOMB_INSTANT_HEAL = 4.0f;
    public static final int HEALING_BOMB_REGEN_DURATION_TICKS = 60;
    public static final int HEALING_BOMB_REGEN_AMPLIFIER = 1;
    public static final int HEALING_BOMB_COOLDOWN_TICKS = 15;

    public static final int MANA_COOLANT_CELL_60K_HEAT_CAPACITY = 60_000;

    // -------------------------------------------------------------------------
    // Materials, throwables, reactor components, and molds
    // -------------------------------------------------------------------------
    public static final String AETHER_AMBROSIUM_SHARD_ID = "aether:ambrosium_shard";
    public static final String AETHER_ENCHANTED_GRAVITITE_ID = "aether:enchanted_gravitite";
    public static final String DIVINE_CRYSTAL_DUST_PATH = "divine_crystal_dust";
    public static final String ANTI_GRAVITY_SHARD_PATH = "anti_gravity_shard";
    public static final String UNSTABLE_MANA_BOMB_PATH = "unstable_mana_bomb";
    public static final String HEALING_SPRING_BOMB_PATH = "healing_spring_bomb";
    public static final String MANA_COOLANT_CELL_60K_PATH = "mana_coolant_cell_60k";

    public static final String DIVINE_CRYSTAL_DUST_ID = id(DIVINE_CRYSTAL_DUST_PATH);
    public static final String ANTI_GRAVITY_SHARD_ID = id(ANTI_GRAVITY_SHARD_PATH);
    public static final String UNSTABLE_MANA_BOMB_ID = id(UNSTABLE_MANA_BOMB_PATH);
    public static final String HEALING_SPRING_BOMB_ID = id(HEALING_SPRING_BOMB_PATH);
    public static final String MANA_COOLANT_CELL_60K_ID = id(MANA_COOLANT_CELL_60K_PATH);

    public static final String CASTING_MOLD_PATH = "casting_mold";
    public static final String ASSEMBLY_MOLD_PATH = "assembly_mold";
    public static final String FRAGILE_CASTING_MOLD_PATH = "fragile_casting_mold";
    public static final String FRAGILE_ASSEMBLY_MOLD_PATH = "fragile_assembly_mold";
    public static final String MOLD_BLUEPRINT_COMPONENT_PATH = "mold_blueprint";

    public static final String CASTING_MOLD_ID = id(CASTING_MOLD_PATH);
    public static final String ASSEMBLY_MOLD_ID = id(ASSEMBLY_MOLD_PATH);
    public static final String FRAGILE_CASTING_MOLD_ID = id(FRAGILE_CASTING_MOLD_PATH);
    public static final String FRAGILE_ASSEMBLY_MOLD_ID = id(FRAGILE_ASSEMBLY_MOLD_PATH);
    public static final String MOLD_BLUEPRINT_COMPONENT_ID = id(MOLD_BLUEPRINT_COMPONENT_PATH);

    public static final List<String> ALL_MOLD_PATHS =
            List.of(
                    CASTING_MOLD_PATH,
                    ASSEMBLY_MOLD_PATH,
                    FRAGILE_CASTING_MOLD_PATH,
                    FRAGILE_ASSEMBLY_MOLD_PATH);

    // -------------------------------------------------------------------------
    // BOSS rematch seals (11 total: 8 Twilight Forest + 3 Aether)
    // -------------------------------------------------------------------------
    public static final String TF_NAGA_SEAL_PATH = "tf_naga_seal";
    public static final String TF_LICH_SEAL_PATH = "tf_lich_seal";
    public static final String TF_MINOSHROOM_SEAL_PATH = "tf_minoshroom_seal";
    public static final String TF_HYDRA_SEAL_PATH = "tf_hydra_seal";
    public static final String TF_KNIGHT_PHANTOM_SEAL_PATH = "tf_knight_phantom_seal";
    public static final String TF_UR_GHAST_SEAL_PATH = "tf_ur_ghast_seal";
    public static final String TF_ALPHA_YETI_SEAL_PATH = "tf_alpha_yeti_seal";
    public static final String TF_SNOW_QUEEN_SEAL_PATH = "tf_snow_queen_seal";

    public static final String AETHER_SLIDER_SEAL_PATH = "aether_slider_seal";
    public static final String AETHER_VALKYRIE_QUEEN_SEAL_PATH = "aether_valkyrie_queen_seal";
    public static final String AETHER_SUN_SPIRIT_SEAL_PATH = "aether_sun_spirit_seal";

    public static final String TF_NAGA_SEAL_ID = id(TF_NAGA_SEAL_PATH);
    public static final String TF_LICH_SEAL_ID = id(TF_LICH_SEAL_PATH);
    public static final String TF_MINOSHROOM_SEAL_ID = id(TF_MINOSHROOM_SEAL_PATH);
    public static final String TF_HYDRA_SEAL_ID = id(TF_HYDRA_SEAL_PATH);
    public static final String TF_KNIGHT_PHANTOM_SEAL_ID = id(TF_KNIGHT_PHANTOM_SEAL_PATH);
    public static final String TF_UR_GHAST_SEAL_ID = id(TF_UR_GHAST_SEAL_PATH);
    public static final String TF_ALPHA_YETI_SEAL_ID = id(TF_ALPHA_YETI_SEAL_PATH);
    public static final String TF_SNOW_QUEEN_SEAL_ID = id(TF_SNOW_QUEEN_SEAL_PATH);

    public static final String AETHER_SLIDER_SEAL_ID = id(AETHER_SLIDER_SEAL_PATH);
    public static final String AETHER_VALKYRIE_QUEEN_SEAL_ID = id(AETHER_VALKYRIE_QUEEN_SEAL_PATH);
    public static final String AETHER_SUN_SPIRIT_SEAL_ID = id(AETHER_SUN_SPIRIT_SEAL_PATH);

    public static final List<String> ALL_BOSS_SEAL_PATHS =
            List.of(
                    TF_NAGA_SEAL_PATH,
                    TF_LICH_SEAL_PATH,
                    TF_MINOSHROOM_SEAL_PATH,
                    TF_HYDRA_SEAL_PATH,
                    TF_KNIGHT_PHANTOM_SEAL_PATH,
                    TF_UR_GHAST_SEAL_PATH,
                    TF_ALPHA_YETI_SEAL_PATH,
                    TF_SNOW_QUEEN_SEAL_PATH,
                    AETHER_SLIDER_SEAL_PATH,
                    AETHER_VALKYRIE_QUEEN_SEAL_PATH,
                    AETHER_SUN_SPIRIT_SEAL_PATH);

    // -------------------------------------------------------------------------
    // Enchantments (2) and Damage Types (3)
    // -------------------------------------------------------------------------
    public static final String ARCANE_STRIKE_PATH = "arcane_strike";
    public static final String DECAY_PATH = "decay";

    public static final String ARCANE_STRIKE_ID = id(ARCANE_STRIKE_PATH);
    public static final String DECAY_ID = id(DECAY_PATH);

    public static final String DAMAGE_ARCANE_STRIKE_PATH = "arcane_strike";
    public static final String DAMAGE_UNSTABLE_MANA_BURN_PATH = "unstable_mana_burn";
    public static final String DAMAGE_UNSTABLE_MANA_EXPLOSION_PATH = "unstable_mana_explosion";

    public static final String DAMAGE_ARCANE_STRIKE_ID = id(DAMAGE_ARCANE_STRIKE_PATH);
    public static final String DAMAGE_UNSTABLE_MANA_BURN_ID = id(DAMAGE_UNSTABLE_MANA_BURN_PATH);
    public static final String DAMAGE_UNSTABLE_MANA_EXPLOSION_ID =
            id(DAMAGE_UNSTABLE_MANA_EXPLOSION_PATH);

    // -------------------------------------------------------------------------
    // Machine buffers, tank capacities, and electrical defaults
    // -------------------------------------------------------------------------
    public static final int SOLAR_CONVERTER_TANK_CAPACITY = 8_000;

    public static final int THERMAL_CONVERTER_TANK_CAPACITY = 16_000;
    public static final int THERMAL_HEAT_BUFFER_MAX = 10_000;
    public static final int THERMAL_MAX_HEAT_PULL_PER_TICK = 100;
    public static final int THERMAL_HEAT_PER_OPERATION = 1_200;

    public static final int GENERATOR_FE_BUFFER = 2_000_000;
    public static final int GENERATOR_TANK_CAPACITY = 16_000;
    public static final int GENERATOR_FE_RATE = 2_048;
    public static final int GENERATOR_TIER = TIER_HV;

    public static final int MOLD_PRESS_FE_BUFFER = 64_000;
    public static final int MOLD_PRESS_FE_RATE = 4_096;
    public static final int MOLD_PRESS_TIER = TIER_LV;
    public static final int MOLD_PRESS_FE_PER_TICK = 64;
    public static final int MOLD_PRESS_DURATION_TICKS = 200;

    public static final int FABRICATOR_FE_BUFFER = 512_000;
    public static final int FABRICATOR_FE_RATE = 32_768;
    public static final int FABRICATOR_TIER = TIER_MV;
    public static final int FABRICATOR_TANK_CAPACITY = 16_000;

    public static final int EXECUTIONER_FE_BUFFER = 800_000;
    public static final int EXECUTIONER_FE_RATE = 16_384;
    public static final int EXECUTIONER_TIER = TIER_HV;
    public static final int EXECUTIONER_TANK_CAPACITY = 16_000;
    public static final int EXECUTIONER_LOOT_SLOTS = 9;

    public static final int QUENCHER_FE_BUFFER = 4_000_000;
    public static final int QUENCHER_FE_RATE = 262_144;
    public static final int QUENCHER_TIER = TIER_EV;
    public static final int QUENCHER_TANK_CAPACITY = 16_000;

    public static final int BOMB_MAKER_FE_BUFFER = 64_000;
    public static final int BOMB_MAKER_FE_RATE = 4_096;
    public static final int BOMB_MAKER_TIER = TIER_LV;
    public static final int BOMB_MAKER_TANK_CAPACITY = 8_000;

    public static final int UPGRADER_FE_BUFFER = 2_000_000;
    public static final int UPGRADER_FE_RATE = 65_536;
    public static final int UPGRADER_TIER = TIER_HV;
    public static final int UPGRADER_TANK_CAPACITY = 16_000;

    /** Only the first four I/O upgrades affect the shared FE throughput. */
    public static long transferRate(long base, int upgrades) {
        if (base < 0) throw new IllegalArgumentException("Negative FE transfer rate");
        return Math.multiplyExact(base, 1L << (2 * Math.max(0, Math.min(4, upgrades))));
    }

    /** Use the recipe's unmodified demand. Overclocking changes consumption, not input rate. */
    public static long inputRate(long baseDemand, int upgrades) {
        return transferRate(Math.max(4096L, Math.multiplyExact(64L, baseDemand)), upgrades);
    }

    private AveraConstants() {}

    /**
     * Qualifies a registry path with the {@code avera:} namespace.
     *
     * @param path registry path without namespace
     * @return qualified ID {@code avera:<path>}
     */
    public static String id(String path) {
        return MOD_ID + ":" + path;
    }

    /**
     * Looks up fluid properties by registry path (e.g. {@code inorganic_mana}).
     *
     * @param path fluid path
     * @return matching fluid properties if present
     */
    public static Optional<FluidProperties> fluidByPath(String path) {
        return Optional.ofNullable(FLUID_BY_PATH.get(path));
    }

    /**
     * Looks up fluid properties by full namespaced ID (e.g. {@code avera:inorganic_mana}).
     *
     * @param fluidId full fluid ID
     * @return matching fluid properties if present
     */
    public static Optional<FluidProperties> fluidById(String fluidId) {
        return Optional.ofNullable(FLUID_BY_ID.get(fluidId));
    }
}
