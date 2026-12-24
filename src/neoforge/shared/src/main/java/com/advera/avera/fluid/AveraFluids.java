package com.advera.avera.fluid;

import com.advera.avera.api.FluidContactEffect;
import com.advera.avera.api.FluidContactEffectRegistry;
import com.advera.avera.combat.AveraCombatEvents;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.AveraConstants.FluidProperties;
import com.advera.avera.platform.AveraClientPlatform;
import com.advera.avera.platform.AveraFluidSpec;
import com.advera.avera.platform.AveraLiquidBlockBase;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.logistics.CellItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers Advera fluids ({@code inorganic_mana}, {@code organic_mana}, {@code unstable_mana},
 * {@code healing_hot_spring}, {@code radiant_copper_solution}), their flowing states, custom fluid
 * blocks (all disallowing 2x2 infinite source conversion), named Machinera-compatible cells, and
 * buckets.
 */
public final class AveraFluids {

    private static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, AveraConstants.MOD_ID);
    private static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, AveraConstants.MOD_ID);
    private static final DeferredRegister.Blocks FLUID_BLOCKS =
            DeferredRegister.createBlocks(AveraConstants.MOD_ID);
    private static final DeferredRegister.Items FLUID_ITEMS =
            DeferredRegister.createItems(AveraConstants.MOD_ID);

    // ---- 1. Inorganic Mana ----
    public static final DeferredHolder<FluidType, FluidType> INORGANIC_MANA_TYPE =
            registerFluidType(AveraConstants.INORGANIC_MANA_PROPS);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> INORGANIC_MANA_SOURCE =
            FLUIDS.register(
                    AveraConstants.INORGANIC_MANA_PATH,
                    () -> new BaseFlowingFluid.Source(inorganicProps()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> INORGANIC_MANA_FLOWING =
            FLUIDS.register(
                    AveraConstants.FLOWING_INORGANIC_MANA_PATH,
                    () -> new BaseFlowingFluid.Flowing(inorganicProps()));
    public static final DeferredBlock<AveraLiquidBlockBase> INORGANIC_MANA_BLOCK =
            registerLiquidBlock(
                    AveraConstants.INORGANIC_MANA_PROPS,
                    INORGANIC_MANA_SOURCE,
                    FluidEffectKind.NONE);
    public static final DeferredHolder<Item, BucketItem> INORGANIC_MANA_BUCKET =
            registerBucket(AveraConstants.INORGANIC_MANA_BUCKET_PATH, INORGANIC_MANA_SOURCE);

    public static final DeferredHolder<FluidType, FluidType> RADIANT_COPPER_SOLUTION_TYPE =
            registerFluidType(AveraConstants.RADIANT_COPPER_SOLUTION_PROPS);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source>
            RADIANT_COPPER_SOLUTION_SOURCE =
                    FLUIDS.register(
                            AveraConstants.RADIANT_COPPER_SOLUTION_PATH,
                            () -> new BaseFlowingFluid.Source(solutionProps()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing>
            RADIANT_COPPER_SOLUTION_FLOWING =
                    FLUIDS.register(
                            AveraConstants.FLOWING_RADIANT_COPPER_SOLUTION_PATH,
                            () -> new BaseFlowingFluid.Flowing(solutionProps()));
    public static final DeferredBlock<AveraLiquidBlockBase> RADIANT_COPPER_SOLUTION_BLOCK =
            registerLiquidBlock(
                    AveraConstants.RADIANT_COPPER_SOLUTION_PROPS,
                    RADIANT_COPPER_SOLUTION_SOURCE,
                    FluidEffectKind.NONE);
    public static final DeferredHolder<Item, BucketItem> RADIANT_COPPER_SOLUTION_BUCKET =
            registerBucket(
                    AveraConstants.RADIANT_COPPER_SOLUTION_BUCKET_PATH,
                    RADIANT_COPPER_SOLUTION_SOURCE);

    // ---- 2. Organic Mana ----
    public static final DeferredHolder<FluidType, FluidType> ORGANIC_MANA_TYPE =
            registerFluidType(AveraConstants.ORGANIC_MANA_PROPS);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> ORGANIC_MANA_SOURCE =
            FLUIDS.register(
                    AveraConstants.ORGANIC_MANA_PATH,
                    () -> new BaseFlowingFluid.Source(organicProps()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> ORGANIC_MANA_FLOWING =
            FLUIDS.register(
                    AveraConstants.FLOWING_ORGANIC_MANA_PATH,
                    () -> new BaseFlowingFluid.Flowing(organicProps()));
    public static final DeferredBlock<AveraLiquidBlockBase> ORGANIC_MANA_BLOCK =
            registerLiquidBlock(
                    AveraConstants.ORGANIC_MANA_PROPS, ORGANIC_MANA_SOURCE, FluidEffectKind.NONE);
    public static final DeferredHolder<Item, BucketItem> ORGANIC_MANA_BUCKET =
            registerBucket(AveraConstants.ORGANIC_MANA_BUCKET_PATH, ORGANIC_MANA_SOURCE);

    // ---- 3. Unstable Mana ----
    public static final DeferredHolder<FluidType, FluidType> UNSTABLE_MANA_TYPE =
            registerFluidType(AveraConstants.UNSTABLE_MANA_PROPS);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> UNSTABLE_MANA_SOURCE =
            FLUIDS.register(
                    AveraConstants.UNSTABLE_MANA_PATH,
                    () -> new BaseFlowingFluid.Source(unstableProps()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> UNSTABLE_MANA_FLOWING =
            FLUIDS.register(
                    AveraConstants.FLOWING_UNSTABLE_MANA_PATH,
                    () -> new BaseFlowingFluid.Flowing(unstableProps()));
    public static final DeferredBlock<AveraLiquidBlockBase> UNSTABLE_MANA_BLOCK =
            registerLiquidBlock(
                    AveraConstants.UNSTABLE_MANA_PROPS,
                    UNSTABLE_MANA_SOURCE,
                    FluidEffectKind.UNSTABLE_BURN);
    public static final DeferredHolder<Item, BucketItem> UNSTABLE_MANA_BUCKET =
            registerBucket(AveraConstants.UNSTABLE_MANA_BUCKET_PATH, UNSTABLE_MANA_SOURCE);

    // ---- 4. Healing Hot Spring ----
    public static final DeferredHolder<FluidType, FluidType> HEALING_HOT_SPRING_TYPE =
            registerFluidType(AveraConstants.HEALING_HOT_SPRING_PROPS);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> HEALING_HOT_SPRING_SOURCE =
            FLUIDS.register(
                    AveraConstants.HEALING_HOT_SPRING_PATH,
                    () -> new BaseFlowingFluid.Source(healingProps()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> HEALING_HOT_SPRING_FLOWING =
            FLUIDS.register(
                    AveraConstants.FLOWING_HEALING_HOT_SPRING_PATH,
                    () -> new BaseFlowingFluid.Flowing(healingProps()));
    public static final DeferredBlock<AveraLiquidBlockBase> HEALING_HOT_SPRING_BLOCK =
            registerLiquidBlock(
                    AveraConstants.HEALING_HOT_SPRING_PROPS,
                    HEALING_HOT_SPRING_SOURCE,
                    FluidEffectKind.HEALING_SPRING);
    public static final DeferredHolder<Item, BucketItem> HEALING_HOT_SPRING_BUCKET =
            registerBucket(
                    AveraConstants.HEALING_HOT_SPRING_BUCKET_PATH, HEALING_HOT_SPRING_SOURCE);

    // ---- Named Fluid Cells (stack 64, registered via CellFamily.registerNamedCell SPI) ----
    public static final DeferredHolder<Item, CellItem> INORGANIC_MANA_CELL =
            FLUID_ITEMS.registerItem(AveraConstants.INORGANIC_MANA_CELL_PATH, CellItem::new);
    public static final DeferredHolder<Item, CellItem> RADIANT_COPPER_SOLUTION_CELL =
            FLUID_ITEMS.registerItem(
                    AveraConstants.RADIANT_COPPER_SOLUTION_CELL_PATH, CellItem::new);
    public static final DeferredHolder<Item, CellItem> ORGANIC_MANA_CELL =
            FLUID_ITEMS.registerItem(AveraConstants.ORGANIC_MANA_CELL_PATH, CellItem::new);
    public static final DeferredHolder<Item, CellItem> UNSTABLE_MANA_CELL =
            FLUID_ITEMS.registerItem(AveraConstants.UNSTABLE_MANA_CELL_PATH, CellItem::new);
    public static final DeferredHolder<Item, CellItem> HEALING_HOT_SPRING_CELL =
            FLUID_ITEMS.registerItem(AveraConstants.HEALING_HOT_SPRING_CELL_PATH, CellItem::new);

    public static final List<AveraFluidSpec> ALL_SPECS =
            List.of(
                    specFor(
                            AveraConstants.INORGANIC_MANA_PROPS,
                            INORGANIC_MANA_TYPE,
                            INORGANIC_MANA_SOURCE,
                            INORGANIC_MANA_FLOWING),
                    specFor(
                            AveraConstants.ORGANIC_MANA_PROPS,
                            ORGANIC_MANA_TYPE,
                            ORGANIC_MANA_SOURCE,
                            ORGANIC_MANA_FLOWING),
                    specFor(
                            AveraConstants.UNSTABLE_MANA_PROPS,
                            UNSTABLE_MANA_TYPE,
                            UNSTABLE_MANA_SOURCE,
                            UNSTABLE_MANA_FLOWING),
                    specFor(
                            AveraConstants.HEALING_HOT_SPRING_PROPS,
                            HEALING_HOT_SPRING_TYPE,
                            HEALING_HOT_SPRING_SOURCE,
                            HEALING_HOT_SPRING_FLOWING),
                    specFor(
                            AveraConstants.RADIANT_COPPER_SOLUTION_PROPS,
                            RADIANT_COPPER_SOLUTION_TYPE,
                            RADIANT_COPPER_SOLUTION_SOURCE,
                            RADIANT_COPPER_SOLUTION_FLOWING));

    private AveraFluids() {}

    public static void register(IEventBus modBus, Dist dist) {
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        FLUID_BLOCKS.register(modBus);
        FLUID_ITEMS.register(modBus);
        if (dist == Dist.CLIENT) {
            AveraClientPlatform.registerFluidClientExtensions(modBus, ALL_SPECS);
        }
    }

    private static AveraFluidSpec specFor(
            FluidProperties props,
            DeferredHolder<FluidType, FluidType> type,
            DeferredHolder<Fluid, BaseFlowingFluid.Source> source,
            DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing) {
        return new AveraFluidSpec(
                props.path(),
                "block/fluid/" + props.path() + "_still",
                "block/fluid/" + props.path() + "_flow",
                props.density(),
                props.viscosity(),
                props.temperatureKelvin(),
                props.lightLevel(),
                props.argbColor(),
                type,
                source,
                flowing);
    }

    private static DeferredHolder<FluidType, FluidType> registerFluidType(FluidProperties props) {
        return FLUID_TYPES.register(props.path(), () -> AveraPlatform.createFluidType(props));
    }

    private static DeferredBlock<AveraLiquidBlockBase> registerLiquidBlock(
            FluidProperties props,
            DeferredHolder<Fluid, BaseFlowingFluid.Source> source,
            FluidEffectKind effectKind) {
        return FLUID_BLOCKS.registerBlock(
                props.path(),
                blockProps ->
                        new AveraEffectLiquidBlock(
                                source.get(),
                                AveraPlatform.fluidNonSolid(blockProps)
                                        .noLootTable()
                                        .liquid()
                                        .replaceable()
                                        .strength(100.0F)
                                        .lightLevel(s -> props.lightLevel()),
                                props.id(),
                                effectKind));
    }

    private static DeferredHolder<Item, BucketItem> registerBucket(
            String path, DeferredHolder<Fluid, BaseFlowingFluid.Source> source) {
        return FLUID_ITEMS.registerItem(
                path,
                props ->
                        new BucketItem(
                                source.get(), props.stacksTo(1).craftRemainder(Items.BUCKET)));
    }

    private static BaseFlowingFluid.Properties inorganicProps() {
        return new BaseFlowingFluid.Properties(
                        INORGANIC_MANA_TYPE, INORGANIC_MANA_SOURCE, INORGANIC_MANA_FLOWING)
                .block(INORGANIC_MANA_BLOCK)
                .bucket(INORGANIC_MANA_BUCKET)
                .tickRate(6);
    }

    private static BaseFlowingFluid.Properties solutionProps() {
        return new BaseFlowingFluid.Properties(
                        RADIANT_COPPER_SOLUTION_TYPE,
                        RADIANT_COPPER_SOLUTION_SOURCE,
                        RADIANT_COPPER_SOLUTION_FLOWING)
                .block(RADIANT_COPPER_SOLUTION_BLOCK)
                .bucket(RADIANT_COPPER_SOLUTION_BUCKET)
                .tickRate(6);
    }

    private static BaseFlowingFluid.Properties organicProps() {
        return new BaseFlowingFluid.Properties(
                        ORGANIC_MANA_TYPE, ORGANIC_MANA_SOURCE, ORGANIC_MANA_FLOWING)
                .block(ORGANIC_MANA_BLOCK)
                .bucket(ORGANIC_MANA_BUCKET)
                .tickRate(6);
    }

    private static BaseFlowingFluid.Properties unstableProps() {
        return new BaseFlowingFluid.Properties(
                        UNSTABLE_MANA_TYPE, UNSTABLE_MANA_SOURCE, UNSTABLE_MANA_FLOWING)
                .block(UNSTABLE_MANA_BLOCK)
                .bucket(UNSTABLE_MANA_BUCKET)
                .tickRate(8);
    }

    private static BaseFlowingFluid.Properties healingProps() {
        return new BaseFlowingFluid.Properties(
                        HEALING_HOT_SPRING_TYPE,
                        HEALING_HOT_SPRING_SOURCE,
                        HEALING_HOT_SPRING_FLOWING)
                .block(HEALING_HOT_SPRING_BLOCK)
                .bucket(HEALING_HOT_SPRING_BUCKET)
                .tickRate(5);
    }

    private enum FluidEffectKind {
        NONE,
        UNSTABLE_BURN,
        HEALING_SPRING
    }

    private static final class AveraEffectLiquidBlock extends AveraLiquidBlockBase {
        private final String fluidId;
        private final FluidEffectKind effectKind;

        AveraEffectLiquidBlock(
                FlowingFluid fluid,
                BlockBehaviour.Properties properties,
                String fluidId,
                FluidEffectKind kind) {
            super(fluid, properties);
            this.fluidId = fluidId;
            this.effectKind = kind;
        }

        @Override
        protected void onEntityInsideFluid(
                BlockState state, Level level, BlockPos pos, Entity entity) {
            if (effectKind == FluidEffectKind.HEALING_SPRING
                    && !level.isClientSide()
                    && entity.isOnFire()) {
                entity.extinguishFire();
            }
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                return;
            }
            boolean isEnemy = living instanceof Enemy;
            boolean isHealingBlacklisted =
                    AveraPlatform.hasEntityTag(living, "avera:healing_spring_blacklist");
            if (!level.isClientSide()) {
                var outcomes =
                        FluidContactEffectRegistry.evaluate(
                                new FluidContactEffect.FluidContactContext(
                                        fluidId,
                                        AveraPlatform.entityId(living),
                                        living instanceof Player,
                                        isEnemy,
                                        AveraPlatform.isTamedOrOwned(living),
                                        isHealingBlacklisted,
                                        living.tickCount,
                                        living,
                                        level));
                boolean cancelDefault = false;
                for (var outcome : outcomes) {
                    if (outcome.cancelDefault()) {
                        cancelDefault = true;
                    }
                    if (outcome.damageAmount() > 0.0f && level instanceof ServerLevel server) {
                        String dmgType =
                                outcome.damageTypeId() == null || outcome.damageTypeId().isBlank()
                                        ? AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_ID
                                        : outcome.damageTypeId();
                        var src = AveraPlatform.damageSource(server, dmgType, null, null);
                        AveraCombatEvents.runWithoutKnockback(
                                living,
                                () ->
                                        AveraPlatform.hurtEntity(
                                                living, server, src, outcome.damageAmount()));
                    }
                    if (outcome.healAmount() > 0.0f) {
                        living.heal(outcome.healAmount());
                    }
                    for (var eff : outcome.statusEffects()) {
                        AveraPlatform.applyStatusEffect(
                                living,
                                eff.effectId(),
                                eff.durationTicks(),
                                eff.amplifier(),
                                eff.ambient(),
                                eff.visible());
                    }
                }
                if (cancelDefault) {
                    return;
                }
            }
            if (effectKind == FluidEffectKind.NONE) {
                return;
            }
            if (effectKind == FluidEffectKind.UNSTABLE_BURN) {
                if (level instanceof ServerLevel server
                        && living.tickCount % AveraConstants.UNSTABLE_MANA_BURN_INTERVAL_TICKS
                                == 0) {
                    var source =
                            AveraPlatform.damageSource(
                                    server,
                                    AveraConstants.DAMAGE_UNSTABLE_MANA_BURN_ID,
                                    null,
                                    null);
                    AveraCombatEvents.runWithoutKnockback(
                            living,
                            () ->
                                    AveraPlatform.hurtEntity(
                                            living,
                                            server,
                                            source,
                                            AveraConstants.UNSTABLE_MANA_BURN_DAMAGE));
                }
            } else if (effectKind == FluidEffectKind.HEALING_SPRING) {
                // STRICT: NEVER heal hostile mobs or entities in #avera:healing_spring_blacklist.
                if (isEnemy || isHealingBlacklisted) {
                    return;
                }
                if (level.isClientSide()) {
                    if (level.getRandom().nextInt(5) == 0) {
                        level.addParticle(
                                ParticleTypes.CAMPFIRE_COSY_SMOKE,
                                living.getX() + (level.getRandom().nextDouble() - 0.5) * 0.6,
                                living.getY() + 0.6,
                                living.getZ() + (level.getRandom().nextDouble() - 0.5) * 0.6,
                                0.0,
                                0.04,
                                0.0);
                    }
                    return;
                }
                if (living.tickCount % AveraConstants.HEALING_SPRING_INTERVAL_TICKS == 0) {
                    living.heal(AveraConstants.HEALING_SPRING_HEAL_AMOUNT);
                    living.addEffect(
                            new MobEffectInstance(
                                    MobEffects.REGENERATION,
                                    AveraConstants.HEALING_SPRING_REGEN_DURATION_TICKS,
                                    AveraConstants.HEALING_SPRING_REGEN_AMPLIFIER,
                                    true,
                                    true));
                    living.removeEffect(MobEffects.POISON);
                    living.removeEffect(MobEffects.WITHER);
                    if (level instanceof ServerLevel server) {
                        server.sendParticles(
                                ParticleTypes.CLOUD,
                                living.getX(),
                                living.getY() + 0.7,
                                living.getZ(),
                                2,
                                0.25,
                                0.15,
                                0.25,
                                0.01);
                    }
                }
            }
        }
    }
}
