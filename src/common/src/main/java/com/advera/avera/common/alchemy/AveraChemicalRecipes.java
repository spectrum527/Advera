package com.advera.avera.common.alchemy;

import com.advera.avera.common.AveraConstants;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java definitions for Advera's Machinera Chemical Reaction Pool recipes registered via {@code
 * ChemicalReactionRecipes.registerAddon(...)}.
 */
public final class AveraChemicalRecipes {

    public static final String UNSTABLE_MANA_RECIPE_ID = "avera:chemical_reaction/unstable_mana";
    public static final String HEALING_HOT_SPRING_RECIPE_ID =
            "avera:chemical_reaction/healing_hot_spring";
    public static final String ENCHANTED_GRAVITITE_RECIPE_ID =
            "avera:chemical_reaction/enchanted_gravitite";

    public static final String MHERA_HOT_WATER_ID = "mhera:hot_water";
    public static final String MINECRAFT_LAVA_ID = "minecraft:lava";
    public static final String FORGE_SULFUR_DUST_TAG = "forge:dusts/sulfur";
    public static final String COMMON_SULFUR_DUST_TAG = "c:dusts/sulfur";

    /**
     * Fluid ingredient or output specification.
     *
     * @param fluidId full fluid registry ID
     * @param amountMb volume in millibuckets
     */
    public record FluidSpec(String fluidId, int amountMb) {
        public FluidSpec {
            Objects.requireNonNull(fluidId, "fluidId");
            if (fluidId.isBlank() || amountMb < 1) {
                throw new IllegalArgumentException(
                        "Invalid FluidSpec: " + fluidId + "@" + amountMb);
            }
        }
    }

    /**
     * Item or tag ingredient/output specification.
     *
     * @param itemOrTagId item ID or tag ID (without leading {@code #})
     * @param count required or produced count
     * @param isTag whether {@code itemOrTagId} denotes a tag
     */
    public record ItemSpec(String itemOrTagId, int count, boolean isTag) {
        public ItemSpec {
            Objects.requireNonNull(itemOrTagId, "itemOrTagId");
            if (itemOrTagId.isBlank() || count < 1) {
                throw new IllegalArgumentException(
                        "Invalid ItemSpec: " + itemOrTagId + "@" + count);
            }
        }

        public static ItemSpec item(String itemId, int count) {
            return new ItemSpec(itemId, count, false);
        }

        public static ItemSpec tag(String tagId, int count) {
            String normalized = tagId.startsWith("#") ? tagId.substring(1) : tagId;
            return new ItemSpec(normalized, count, true);
        }

        /** Returns {@code #tagId} for tags or the raw item ID for items. */
        public String prefixedId() {
            return isTag ? "#" + itemOrTagId : itemOrTagId;
        }
    }

    /**
     * Pure Java Chemical Reaction Pool recipe descriptor.
     *
     * @param id recipe ID
     * @param fluidInputs required fluid inputs
     * @param itemInputs required item/tag inputs
     * @param fluidOutputs produced fluid outputs
     * @param itemOutputs produced item outputs
     * @param durationTicks processing time in ticks
     * @param energyPerTick FE consumed per tick
     * @param heatTier required heating level, or {@code none} for the standard pool
     * @param requiredMods mods that Machinera must find before enabling the recipe
     */
    public record ChemicalRecipeSpec(
            String id,
            List<FluidSpec> fluidInputs,
            List<ItemSpec> itemInputs,
            List<FluidSpec> fluidOutputs,
            List<ItemSpec> itemOutputs,
            int durationTicks,
            int energyPerTick,
            String heatTier,
            List<String> requiredMods) {

        /** Defines a recipe with no optional mod requirements. */
        public ChemicalRecipeSpec(
                String id,
                List<FluidSpec> fluidInputs,
                List<ItemSpec> itemInputs,
                List<FluidSpec> fluidOutputs,
                List<ItemSpec> itemOutputs,
                int durationTicks,
                int energyPerTick,
                String heatTier) {
            this(
                    id,
                    fluidInputs,
                    itemInputs,
                    fluidOutputs,
                    itemOutputs,
                    durationTicks,
                    energyPerTick,
                    heatTier,
                    List.of());
        }

        public ChemicalRecipeSpec(
                String id,
                List<FluidSpec> fluidInputs,
                List<ItemSpec> itemInputs,
                List<FluidSpec> fluidOutputs,
                List<ItemSpec> itemOutputs,
                int durationTicks,
                int energyPerTick) {
            this(
                    id,
                    fluidInputs,
                    itemInputs,
                    fluidOutputs,
                    itemOutputs,
                    durationTicks,
                    energyPerTick,
                    "none");
        }

        public ChemicalRecipeSpec {
            Objects.requireNonNull(id, "id");
            fluidInputs = List.copyOf(Objects.requireNonNull(fluidInputs, "fluidInputs"));
            itemInputs = List.copyOf(Objects.requireNonNull(itemInputs, "itemInputs"));
            fluidOutputs = List.copyOf(Objects.requireNonNull(fluidOutputs, "fluidOutputs"));
            itemOutputs = List.copyOf(Objects.requireNonNull(itemOutputs, "itemOutputs"));
            requiredMods = List.copyOf(requiredMods);
            heatTier =
                    heatTier == null || heatTier.isBlank()
                            ? "none"
                            : heatTier.trim().toLowerCase(java.util.Locale.ROOT);
            if (!heatTier.equals("none")
                    && !heatTier.equals("low")
                    && !heatTier.equals("medium")
                    && !heatTier.equals("high")) {
                throw new IllegalArgumentException("Invalid heatTier for " + id + ": " + heatTier);
            }
            if (durationTicks < 1 || energyPerTick < 0) {
                throw new IllegalArgumentException("Invalid duration/energy for " + id);
            }
        }

        /** Returns whether this recipe requires Machinera's Heated Chemical Reaction Pool. */
        public boolean isHeated() {
            return !"none".equals(heatTier);
        }

        /**
         * Returns whether this recipe requires Machinera's Fluid Tank Expansion Upgrade (more than
         * 2 fluid inputs or more than 2 fluid outputs).
         *
         * @return {@code true} if fluid tank expansion is required
         */
        public boolean requiresFluidExpansion() {
            return fluidInputs.size() > 2 || fluidOutputs.size() > 2;
        }

        /** Returns total FE cost including the heat surcharge. */
        public int totalFe() {
            return Math.multiplyExact(
                    durationTicks,
                    Math.addExact(
                            energyPerTick,
                            switch (heatTier) {
                                case "low" -> 64;
                                case "medium" -> 160;
                                case "high" -> 352;
                                default -> 0;
                            }));
        }
    }

    private AveraChemicalRecipes() {}

    /**
     * Unstable Mana Fluid recipe: {@code 500 mB inorganic_mana + 500 mB organic_mana + 500 mB lava
     * -> 1000 mB unstable_mana} ({@code 160t @ 64 FE/t}, requires Fluid Tank Expansion).
     *
     * @return unstable mana chemical reaction recipe DTO
     */
    public static ChemicalRecipeSpec unstableMana() {
        return new ChemicalRecipeSpec(
                UNSTABLE_MANA_RECIPE_ID,
                List.of(
                        new FluidSpec(AveraConstants.INORGANIC_MANA_ID, 500),
                        new FluidSpec(AveraConstants.ORGANIC_MANA_ID, 500),
                        new FluidSpec(MINECRAFT_LAVA_ID, 500)),
                List.of(),
                List.of(new FluidSpec(AveraConstants.UNSTABLE_MANA_ID, 1_000)),
                List.of(),
                160,
                64);
    }

    /**
     * Healing Hot Spring Water recipe: {@code 1000 mB mhera:hot_water + 2x sulfur dust tag + 1x
     * avera:divine_crystal_dust -> 1000 mB healing_hot_spring} ({@code 160t @ 48 FE/t}).
     *
     * @param forgeTags {@code true} for Forge 1.19.2 ({@code forge:dusts/sulfur}), {@code false}
     *     for NeoForge 1.21+/26.x ({@code c:dusts/sulfur})
     * @return healing hot spring chemical reaction recipe DTO
     */
    public static ChemicalRecipeSpec healingHotSpring(boolean forgeTags) {
        String sulfurTag = forgeTags ? FORGE_SULFUR_DUST_TAG : COMMON_SULFUR_DUST_TAG;
        return new ChemicalRecipeSpec(
                HEALING_HOT_SPRING_RECIPE_ID,
                List.of(new FluidSpec(MHERA_HOT_WATER_ID, 1_000)),
                List.of(
                        ItemSpec.tag(sulfurTag, 2),
                        ItemSpec.item(AveraConstants.DIVINE_CRYSTAL_DUST_ID, 1)),
                List.of(new FluidSpec(AveraConstants.HEALING_HOT_SPRING_ID, 1_000)),
                List.of(),
                160,
                48,
                "low");
    }

    /** Refines a shard and Ambrosium dust into two Enchanted Gravitite in the standard pool. */
    public static ChemicalRecipeSpec enchantedGravitite(boolean forgeTags) {
        String namespace = forgeTags ? "forge:" : "c:";
        return new ChemicalRecipeSpec(
                ENCHANTED_GRAVITITE_RECIPE_ID,
                List.of(new FluidSpec("mhera:sodium_hydroxide", 1_000)),
                List.of(
                        ItemSpec.tag(namespace + "shards/anti_gravity", 1),
                        ItemSpec.tag(namespace + "dusts/ambrosium", 1)),
                List.of(),
                List.of(ItemSpec.item(AveraConstants.AETHER_ENCHANTED_GRAVITITE_ID, 2)),
                160,
                64,
                "none",
                List.of("aether"));
    }

    /** Returns all recipe definitions, including those gated by Machinera's presence filter. */
    public static List<ChemicalRecipeSpec> all(boolean forgeTags) {
        return List.of(
                unstableMana(),
                healingHotSpring(forgeTags),
                enchantedGravitite(forgeTags),
                new ChemicalRecipeSpec(
                        "avera:chemical_reaction/radiant_copper_solution",
                        List.of(
                                new FluidSpec("mhera:sulfuric_acid", 200),
                                new FluidSpec(AveraConstants.UNSTABLE_MANA_ID, 200)),
                        List.of(ItemSpec.item("minecraft:copper_block", 1)),
                        List.of(new FluidSpec(AveraConstants.RADIANT_COPPER_SOLUTION_ID, 100)),
                        List.of(),
                        160,
                        64,
                        "medium"),
                new ChemicalRecipeSpec(
                        "avera:chemical_reaction/radiant_copper_ingot",
                        List.of(new FluidSpec(AveraConstants.RADIANT_COPPER_SOLUTION_ID, 200)),
                        List.of(ItemSpec.item("minecraft:netherite_scrap", 1)),
                        List.of(),
                        List.of(ItemSpec.item("avera:radiant_copper_ingot", 1)),
                        160,
                        64),
                new ChemicalRecipeSpec(
                        "avera:chemical_reaction/ominous_powder",
                        List.of(new FluidSpec("mhera:sodium_hydroxide", 200)),
                        List.of(
                                ItemSpec.item("avera:radiant_copper_dust", 1),
                                ItemSpec.item("mhera:organic_toxic_powder", 1),
                                ItemSpec.item("minecraft:fermented_spider_eye", 1)),
                        List.of(new FluidSpec("minecraft:water", 200)),
                        List.of(ItemSpec.item("avera:ominous_powder", 1)),
                        120,
                        48));
    }
}
