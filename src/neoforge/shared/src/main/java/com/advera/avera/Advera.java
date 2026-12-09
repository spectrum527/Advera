package com.advera.avera;

import com.advera.avera.api.AveraApi;
import com.advera.avera.api.FluidContactEffect;
import com.advera.avera.bridge.AveraDataLoader;
import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.bridge.AveraMachineraExtension;
import com.advera.avera.combat.AveraCombatEvents;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.AveraChemicalRecipes;
import com.advera.avera.common.alchemy.UnstableManaBurnPolicy;
import com.advera.avera.fluid.AveraFluids;
import com.advera.avera.item.HealingSpringBombEntity;
import com.advera.avera.item.UnstableManaBombEntity;
import com.advera.avera.machine.AveraElectricalTooltips;
import com.advera.avera.network.AveraMachineActionPayload;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.HeatTier;
import com.machinera.mhera.equipment.ArmorEffects;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main NeoForge entry point for Advera ({@code avera}).
 *
 * <p>Requires only Machinera ({@code mhera >= 3.0.0}); all adventure mods ({@code twilightforest},
 * {@code aether}, {@code cataclysm}, {@code iceandfire}) and optional utility mods (JEI, EMI, Jade,
 * WTHIT, TOP, Wikiera) are strictly optional soft integrations.
 */
@Mod(AveraConstants.MOD_ID)
public final class Advera {

    public static final String MOD_ID = AveraConstants.MOD_ID;
    private static final Logger LOG = LoggerFactory.getLogger(Advera.class);

    private static final FluidContactEffect UNSTABLE_MANA_SUIT_PROTECTION =
            context -> {
                if (!(context.entityHandle() instanceof LivingEntity living)) {
                    return FluidContactEffect.FluidContactOutcome.PASS;
                }
                var tier = ArmorEffects.wornCompleteSuit(living);
                if (tier == null) {
                    return FluidContactEffect.FluidContactOutcome.PASS;
                }
                var protection =
                        switch (tier) {
                            case QUANTUM -> UnstableManaBurnPolicy.SuitProtection.IMMUNE;
                            case HAZMAT, NANO -> UnstableManaBurnPolicy.SuitProtection.HALF_DAMAGE;
                            default -> UnstableManaBurnPolicy.SuitProtection.NONE;
                        };
                return UnstableManaBurnPolicy.evaluateBurn(protection, context.entityTickCount());
            };

    public Advera(IEventBus modBus, ModContainer container, Dist dist) {
        AveraConfig.register(container);
        AveraMachineraExtension.registerNamedCells();
        AveraMachineraExtension.registerReactorComponents();
        AveraApi.registerFluidContactEffect(
                AveraConstants.UNSTABLE_MANA_ID, UNSTABLE_MANA_SUIT_PROTECTION);
        int spiCount = AveraApi.discoverProviders();
        if (spiCount > 0) {
            LOG.info("Discovered {} Advera SPI extension provider(s)", spiCount);
        }
        registerChemicalPoolRecipes();

        AveraFluids.register(modBus, dist);
        AveraRegistries.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, Advera::onCommonSetup);
        AveraPlatform.registerServerboundPayload(
                modBus,
                AveraMachineActionPayload.TYPE,
                AveraMachineActionPayload.CODEC,
                AveraMachineActionPayload::handle);

        IEventBus gameBus = NeoForge.EVENT_BUS;
        AveraPlatform.registerWrenchListener(gameBus);
        AveraPlatform.registerReloadListener(gameBus, "avera_data", new AveraDataLoader());
        AveraCombatEvents.register(gameBus);
        gameBus.addListener(
                net.neoforged.neoforge.event.entity.player.ItemTooltipEvent.class,
                AveraElectricalTooltips::onItemTooltip);

        if (dist == Dist.CLIENT) {
            AveraClientSetup.install(modBus);
        }

        installOptionalCompat(modBus, gameBus, dist);

        var metadata = container.getModInfo();
        LOG.info("Initialized {} {}", metadata.getDisplayName(), metadata.getVersion());
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    AveraExternalRecipes.ensureDefaultsLoaded();
                    DispenserBlock.registerBehavior(
                            AveraRegistries.UNSTABLE_MANA_BOMB.get(),
                            new DefaultDispenseItemBehavior() {
                                @Override
                                protected ItemStack execute(BlockSource source, ItemStack stack) {
                                    Direction direction =
                                            source.state().getValue(DispenserBlock.FACING);
                                    Position position = DispenserBlock.getDispensePosition(source);
                                    UnstableManaBombEntity bomb =
                                            new UnstableManaBombEntity(
                                                    AveraRegistries.UNSTABLE_MANA_BOMB_ENTITY.get(),
                                                    position.x(),
                                                    position.y(),
                                                    position.z(),
                                                    source.level(),
                                                    stack.copyWithCount(1));
                                    bomb.shoot(
                                            direction.getStepX(),
                                            direction.getStepY() + 0.1F,
                                            direction.getStepZ(),
                                            1.35F,
                                            4.0F);
                                    source.level().addFreshEntity(bomb);
                                    stack.shrink(1);
                                    return stack;
                                }

                                @Override
                                protected void playSound(BlockSource source) {
                                    source.level().levelEvent(1002, source.pos(), 0);
                                }
                            });
                    DispenserBlock.registerBehavior(
                            AveraRegistries.HEALING_SPRING_BOMB.get(),
                            new DefaultDispenseItemBehavior() {
                                @Override
                                protected ItemStack execute(BlockSource source, ItemStack stack) {
                                    Direction direction =
                                            source.state().getValue(DispenserBlock.FACING);
                                    Position position = DispenserBlock.getDispensePosition(source);
                                    HealingSpringBombEntity bomb =
                                            new HealingSpringBombEntity(
                                                    AveraRegistries.HEALING_SPRING_BOMB_ENTITY
                                                            .get(),
                                                    position.x(),
                                                    position.y(),
                                                    position.z(),
                                                    source.level(),
                                                    stack.copyWithCount(1));
                                    bomb.shoot(
                                            direction.getStepX(),
                                            direction.getStepY() + 0.1F,
                                            direction.getStepZ(),
                                            1.35F,
                                            4.0F);
                                    source.level().addFreshEntity(bomb);
                                    stack.shrink(1);
                                    return stack;
                                }

                                @Override
                                protected void playSound(BlockSource source) {
                                    source.level().levelEvent(1002, source.pos(), 0);
                                }
                            });
                });
    }

    /**
     * Registers Advera's two Chemical Reaction Pool recipes (Unstable Mana Fluid and Healing Hot
     * Spring Water) via Machinera >= 2.2.0's official addon API (zero Mixin).
     */
    private static void registerChemicalPoolRecipes() {
        var recipes =
                AveraChemicalRecipes.all(false).stream()
                        .map(
                                spec ->
                                        new ChemicalReactionRecipe(
                                                spec.id(),
                                                spec.fluidInputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemInputs().stream()
                                                        .map(
                                                                i ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemIngredient(
                                                                                i.prefixedId(),
                                                                                i.count()))
                                                        .toList(),
                                                spec.fluidOutputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemOutputs().stream()
                                                        .map(
                                                                o ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemOutput(
                                                                                o.itemOrTagId(),
                                                                                o.count()))
                                                        .toList(),
                                                spec.durationTicks(),
                                                spec.energyPerTick(),
                                                java.util.List.of(),
                                                HeatTier.byId(spec.heatTier())))
                        .toList();
        ChemicalReactionRecipes.registerAddon(recipes);
    }

    private static void installOptionalCompat(IEventBus modBus, IEventBus gameBus, Dist dist) {
        try {
            var cls =
                    Class.forName(
                            "com.advera.avera.compat.AveraCompatModule",
                            true,
                            Advera.class.getClassLoader());
            cls.getMethod("install", IEventBus.class, IEventBus.class, Dist.class)
                    .invoke(null, modBus, gameBus, dist);
        } catch (ClassNotFoundException ignored) {
            LOG.debug("Advera compat module not present");
        } catch (ReflectiveOperationException ex) {
            LOG.warn("Failed to install optional Advera compat module: {}", ex.getMessage());
        }
    }
}
