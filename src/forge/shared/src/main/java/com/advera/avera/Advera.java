package com.advera.avera;

import com.advera.avera.api.AveraApi;
import com.advera.avera.api.FluidContactEffect;
import com.advera.avera.bridge.AveraChemicalBridge;
import com.advera.avera.bridge.AveraMachineraExtension;
import com.advera.avera.client.AveraClientSetup;
import com.advera.avera.combat.AveraCombatEvents;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.alchemy.UnstableManaBurnPolicy;
import com.advera.avera.compat.AveraCompatBootstrap;
import com.advera.avera.config.AveraConfig;
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.entity.HealingSpringBombEntity;
import com.advera.avera.entity.UnstableManaBombEntity;
import com.advera.avera.machine.AveraElectricalTooltips;
import com.advera.avera.network.AveraNetwork;
import com.advera.avera.registry.AveraRegistries;
import com.machinera.mhera.equipment.ArmorEffects;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Main Forge 1.19.2 entry point for Advera ({@code avera}). */
@Mod(AveraConstants.MOD_ID)
public final class Advera {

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

    public Advera() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, AveraConfig.SPEC);
        AveraMachineraExtension.registerNamedCells();
        AveraMachineraExtension.registerReactorComponents();
        AveraApi.registerFluidContactEffect(
                AveraConstants.UNSTABLE_MANA_ID, UNSTABLE_MANA_SUIT_PROTECTION);
        AveraApi.discoverProviders();
        AveraRegistries.register(modBus);
        com.advera.avera.gear.GearRegistration.install(modBus);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onInterModEnqueue);
        modBus.addListener(this::onConfigReload);

        MinecraftForge.EVENT_BUS.register(new AveraCombatEvents());
        MinecraftForge.EVENT_BUS.addListener(this::onAddReloadListeners);
        MinecraftForge.EVENT_BUS.addListener(AveraElectricalTooltips::onItemTooltip);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> AveraClientSetup.register(modBus));
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    AveraNetwork.register();
                    AveraChemicalBridge.registerAddonRecipes();
                    AveraCatalogManager.loadBundledDefaults();
                    DispenserBlock.registerBehavior(
                            AveraRegistries.UNSTABLE_MANA_BOMB.get(),
                            new AbstractProjectileDispenseBehavior() {
                                @Override
                                protected Projectile getProjectile(
                                        Level level, Position position, ItemStack stack) {
                                    UnstableManaBombEntity bomb =
                                            new UnstableManaBombEntity(
                                                    level,
                                                    position.x(),
                                                    position.y(),
                                                    position.z());
                                    ItemStack single = stack.copy();
                                    single.setCount(1);
                                    bomb.setItem(single);
                                    return bomb;
                                }

                                @Override
                                protected float getPower() {
                                    return 1.35F;
                                }

                                @Override
                                protected float getUncertainty() {
                                    return 4.0F;
                                }
                            });
                    DispenserBlock.registerBehavior(
                            AveraRegistries.HEALING_SPRING_BOMB.get(),
                            new AbstractProjectileDispenseBehavior() {
                                @Override
                                protected Projectile getProjectile(
                                        Level level, Position position, ItemStack stack) {
                                    HealingSpringBombEntity bomb =
                                            new HealingSpringBombEntity(
                                                    level,
                                                    position.x(),
                                                    position.y(),
                                                    position.z());
                                    ItemStack single = stack.copy();
                                    single.setCount(1);
                                    bomb.setItem(single);
                                    return bomb;
                                }

                                @Override
                                protected float getPower() {
                                    return 1.35F;
                                }

                                @Override
                                protected float getUncertainty() {
                                    return 4.0F;
                                }
                            });
                });
    }

    private void onInterModEnqueue(InterModEnqueueEvent event) {
        AveraCompatBootstrap.enqueueImc();
    }

    private void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == AveraConfig.SPEC) {
            AveraCatalogManager.repruneCurrent(false);
        }
    }

    private void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(AveraCatalogManager.createReloadListener());
    }
}
