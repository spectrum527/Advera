package com.advera.avera.api;

import com.advera.avera.common.alchemy.BombMakerRecipe;
import com.advera.avera.common.alchemy.UpgraderOverride;
import com.advera.avera.common.catalog.MheraInjectionRecipe;
import com.advera.avera.common.catalog.WipBlacklist;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.mana.ConversionInput;
import com.advera.avera.common.mana.ManaGeneratorFuel;
import com.advera.avera.common.mold.FabricatorRecipe;
import com.advera.avera.common.mold.MoldRule;
import com.advera.avera.common.mold.MoldType;
import com.advera.avera.common.quench.QuenchRecipe;

/**
 * Registration facade handed to {@link AveraExtensionProvider#register(AveraCatalogRegistry)} (and
 * backed by {@link AveraApi}) so external addons can register data entries, custom types, and
 * gameplay hooks programmatically with full persistence across datapack reloads.
 */
public interface AveraCatalogRegistry {

    /** Registers a creature category / fluid-yield rule for the High-Voltage Executioner. */
    void addCreatureCategory(CreatureCategoryRule rule);

    /** Registers a material conversion recipe for the Solar &amp; Thermal Mana Converters. */
    void addManaConversion(ConversionInput conversion);

    /** Registers a Mold Press imprinting rule. */
    void addMoldRule(MoldRule rule);

    /** Registers a Mana Caster / Mana Assembler / custom fabricator recipe. */
    void addFabricatorRecipe(FabricatorRecipe recipe);

    /** Registers a Machinera processing/workshop injection recipe. */
    void addMheraInjection(MheraInjectionRecipe recipe);

    /** Registers a single-fluid or dual-fluid resonance fuel for the Mana Fluid Generator. */
    void addGeneratorFuel(ManaGeneratorFuel fuel);

    /** Registers a sequential weapon quenching enchantment recipe for the Mana Quencher. */
    void addQuenchRecipe(QuenchRecipe recipe);

    /** Registers a fluid condensation recipe for the Mana Bomb Maker. */
    void addBombMakerRecipe(BombMakerRecipe recipe);

    /** Registers a custom {@link MoldType} for the Mold Press and fabricators. */
    void addMoldType(MoldType moldType);

    /** Registers a per-enchantment override rule for the Mana Enchantment Upgrader. */
    void addUpgraderOverride(UpgraderOverride override);

    /** Registers or overrides a BOSS rematch seal definition. */
    void addBossSeal(BossSealDefinition definition);

    /** Registers a High-Voltage Executioner execution / yield / post-kill hook. */
    void addExecutionerHook(ExecutionerHook hook);

    /** Registers a BOSS rematch seal summon / post-spawn hook. */
    void addBossSpawnHook(BossSpawnHook hook);

    /** Registers a world-fluid contact effect hook for {@code fluidId} (or {@code "*"}). */
    void addFluidContactEffect(String fluidId, FluidContactEffect effect);

    /** Registers a custom {@link WipBlacklist.Policy} hook. */
    void addWipBlacklistPolicy(WipBlacklist.Policy policy);
}
