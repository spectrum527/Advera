package com.advera.avera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.catalog.AveraCatalog;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.PresenceFilter;
import com.advera.avera.common.catalog.RecipeCatalogPruner;
import com.advera.avera.common.catalog.WipBlacklist;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ManaAmount;
import com.advera.avera.common.mold.FabricatorIngredient;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldCategory;
import com.advera.avera.common.mold.MoldDurabilityKind;
import com.advera.avera.common.mold.MoldRule;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CatalogPrunerTest {

    private static PresenceFilter filterWith(
            Set<String> mods, Set<String> items, Set<String> entities, Set<String> nonEmptyTags) {
        return new PresenceFilter() {
            @Override
            public boolean isModLoaded(String modId) {
                return mods.contains(modId);
            }

            @Override
            public boolean itemExists(String itemId) {
                return items.contains(itemId);
            }

            @Override
            public boolean entityExists(String entityId) {
                return entities.contains(entityId);
            }

            @Override
            public boolean tagHasEntries(String tagId) {
                return nonEmptyTags.contains(tagId);
            }
        };
    }

    @Test
    void wipBlacklistBlocksAllSixUnimplementedIdsAndDefaultDragonEggs() {
        for (String wip :
                List.of(
                        "twilightforest:cube_of_annihilation",
                        "twilightforest:harbinger_cube",
                        "twilightforest:roving_cube",
                        "twilightforest:adherent",
                        "iceandfire:dread_queen",
                        "iceandfire:black_frost")) {
            assertTrue(WipBlacklist.isWipBlocked(wip), "Expected WIP blocked: " + wip);
            assertTrue(WipBlacklist.isBlockedTarget(wip, true));
        }

        assertTrue(WipBlacklist.isBlockedTarget("iceandfire:dragonegg_red", false));
        assertFalse(WipBlacklist.isBlockedTarget("iceandfire:dragonegg_red", true));
    }

    @Test
    void prunerSilentlyDropsMissingModsMissingItemsWipAndRespectsConfigToggles() {
        PresenceFilter vanillaAndIaf =
                filterWith(
                        Set.of("minecraft", "mhera", "avera", "iceandfire", "aether"),
                        Set.of(
                                "minecraft:rotten_flesh",
                                "minecraft:glass_bottle",
                                "mhera:iridium",
                                "aether:ambrosium_shard",
                                "avera:divine_crystal_dust",
                                "twilightforest:cube_of_annihilation",
                                "twilightforest:fiery_blood",
                                "iceandfire:dragonegg_red",
                                "aether:bronze_dungeon_key"),
                        Set.of("minecraft:zombie", "iceandfire:dread_queen", "cataclysm:ignis"),
                        Set.of("avera:iaf_dragon_scales"));

        List<CreatureCategoryRule> creatures =
                List.of(
                        new CreatureCategoryRule("minecraft:zombie", CreatureCategory.HYBRID, null),
                        new CreatureCategoryRule(
                                "cataclysm:ignis", CreatureCategory.HYBRID, "cataclysm"),
                        new CreatureCategoryRule(
                                "iceandfire:dread_queen", CreatureCategory.HYBRID, "iceandfire"));

        List<ConversionInput> conversions =
                List.of(
                        new ConversionInput(
                                "minecraft:rotten_flesh", 1, ManaAmount.ofOrganic(50), 1, 200, 1.0),
                        new ConversionInput(
                                "minecraft:turtle_scute",
                                1,
                                ManaAmount.ofOrganic(250),
                                3,
                                250,
                                1.35),
                        new ConversionInput(
                                "twilightforest:fiery_blood",
                                1,
                                ManaAmount.ofOrganic(750),
                                4,
                                300,
                                1.6,
                                null,
                                "twilightforest"),
                        new ConversionInput(
                                "#avera:iaf_dragon_scales",
                                1,
                                ManaAmount.ofOrganic(240),
                                3,
                                240,
                                1.35,
                                null,
                                "iceandfire"));

        List<MoldRule> molds =
                List.of(
                        new MoldRule(
                                "twilightforest:cube_of_annihilation",
                                MoldCategory.ASSEMBLING,
                                MoldDurabilityKind.FRAGILE_ARTIFACT,
                                3,
                                16,
                                null),
                        new MoldRule(
                                "iceandfire:dragonegg_red",
                                MoldCategory.CASTING,
                                MoldDurabilityKind.FRAGILE_ARTIFACT,
                                2,
                                16,
                                "iceandfire"));

        List<FabricatorRecipe> fabricatorRecipes =
                List.of(
                        new FabricatorRecipe(
                                "avera:caster/dragonegg_red",
                                AveraConstants.MANA_CASTER_PATH,
                                true,
                                "iceandfire:dragonegg_red",
                                List.of(new FabricatorIngredient("mhera:iridium", 2)),
                                4_000,
                                8_000,
                                128,
                                600,
                                "iceandfire:dragonegg_red",
                                1,
                                "iceandfire"),
                        new FabricatorRecipe(
                                "avera:caster/aether_bronze_key",
                                AveraConstants.MANA_CASTER_PATH,
                                false,
                                null,
                                List.of(new FabricatorIngredient("mhera:iridium", 1)),
                                1_000,
                                0,
                                64,
                                200,
                                "aether:bronze_dungeon_key",
                                1,
                                "aether"));

        List<MheraInjectionRecipe> injections =
                List.of(
                        new MheraInjectionRecipe(
                                "avera:macerator/aether_ambrosium_shard",
                                "macerator",
                                AveraConstants.AETHER_AMBROSIUM_SHARD_ID,
                                1,
                                List.of(
                                        new MheraInjectionRecipe.OutputStack(
                                                AveraConstants.DIVINE_CRYSTAL_DUST_ID, 2)),
                                0,
                                "aether"),
                        new MheraInjectionRecipe(
                                "avera:macerator/missing_item",
                                "macerator",
                                "cataclysm:ancient_metal_ingot",
                                1,
                                List.of(
                                        new MheraInjectionRecipe.OutputStack(
                                                "mhera:bronze_dust", 2)),
                                0,
                                "cataclysm"));

        // Default toggles: dragonEgg=false, aetherKeyRecasting=true
        RecipeCatalogPruner.PruneResult defaultResult =
                RecipeCatalogPruner.pruneAll(
                        creatures,
                        conversions,
                        molds,
                        fabricatorRecipes,
                        injections,
                        vanillaAndIaf,
                        false,
                        true);
        AveraCatalog catalog = defaultResult.catalog();

        assertEquals(Set.of("minecraft:zombie"), catalog.creatureCategories().keySet());
        assertEquals(Set.of("minecraft:rotten_flesh"), catalog.manaConversionsByItem().keySet());
        assertEquals(1, catalog.tagManaConversions().size());
        assertTrue(catalog.moldRules().isEmpty());
        assertEquals(1, catalog.fabricatorRecipes().size());
        assertEquals(
                "aether:bronze_dungeon_key", catalog.fabricatorRecipes().get(0).outputItemId());
        assertEquals(1, catalog.mheraInjectionsFor("macerator").size());
        assertEquals(
                defaultResult.totalEvaluated() - defaultResult.totalKept(),
                defaultResult.totalSkipped());

        // Flipped toggles: dragonEgg=true, aetherKeyRecasting=false
        RecipeCatalogPruner.PruneResult flipped =
                RecipeCatalogPruner.pruneAll(
                        creatures,
                        conversions,
                        molds,
                        fabricatorRecipes,
                        injections,
                        vanillaAndIaf,
                        true,
                        false);
        assertTrue(flipped.catalog().findMoldRule("iceandfire:dragonegg_red").isPresent());
        assertEquals(1, flipped.catalog().fabricatorRecipes().size());
        assertEquals(
                "iceandfire:dragonegg_red",
                flipped.catalog().fabricatorRecipes().get(0).outputItemId());
    }
}
