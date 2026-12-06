package com.advera.avera;

import com.advera.avera.api.AveraCatalogRegistry;
import com.advera.avera.api.AveraExtensionProvider;
import com.advera.avera.api.BossSealDefinition;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.quench.QuenchRecipe;
import java.util.List;
import java.util.Set;

/**
 * Sample external-addon {@link AveraExtensionProvider} discovered via {@link
 * java.util.ServiceLoader} during {@link ExtensibilityApiTest}.
 */
public final class TestSpiExtensionProvider implements AveraExtensionProvider {

    public static final String PROVIDER_ID = "testaddon:spi_provider";
    public static final String FUEL_ID = "testaddon:plasma_resonance";
    public static final String QUENCH_ENCHANT_ID = "testaddon:soul_cleave";
    public static final String BOMB_RECIPE_ID = "testaddon:frost_bomb";
    public static final String MOLD_TYPE_ID = "testaddon:forging";
    public static final String OVERRIDE_ENCHANT_ID = "testaddon:overcharged";
    public static final String BOSS_SEAL_ITEM_ID = "testaddon:frost_seal";
    public static final String BOSS_ENTITY_ID = "testaddon:frost_boss";

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public void register(AveraCatalogRegistry registry) {
        registry.addGeneratorFuel(
                ManaGeneratorFuel.dual(
                        FUEL_ID,
                        "testaddon:plasma_mana",
                        2,
                        AveraConstants.ORGANIC_MANA_ID,
                        1,
                        600,
                        "gui.testaddon.generator.plasma",
                        null));
        registry.addQuenchRecipe(
                QuenchRecipe.symmetric(
                        QUENCH_ENCHANT_ID,
                        2,
                        List.of(1500, 3500),
                        List.of(60_000, 180_000),
                        List.of(120, 240),
                        Set.of("minecraft:fire_aspect"),
                        "enchantment.testaddon.soul_cleave",
                        null));
        registry.addBombMakerRecipe(
                new BombMakerRecipe(
                        BOMB_RECIPE_ID,
                        "testaddon:cryo_mana",
                        20,
                        4,
                        80,
                        "testaddon:cryo_bomb",
                        2,
                        null));
        registry.addMoldType(
                new MoldType(
                        MOLD_TYPE_ID,
                        "testaddon:mana_forge",
                        "testaddon:forge_mold",
                        "testaddon:fragile_forge_mold",
                        "minecraft:iron_ingot",
                        2,
                        4));
        registry.addUpgraderOverride(
                new UpgraderOverride(
                        OVERRIDE_ENCHANT_ID, false, 3, 2.0, "#testaddon:catalysts", null));
        registry.addBossSeal(new BossSealDefinition(BOSS_SEAL_ITEM_ID, null, BOSS_ENTITY_ID));
    }
}
