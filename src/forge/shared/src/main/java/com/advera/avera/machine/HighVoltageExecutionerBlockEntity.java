package com.advera.avera.machine;

import com.advera.avera.api.AveraApi;
import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.api.ExecutionerHook;
import com.advera.avera.bridge.AveraBridgePlatform;
import com.advera.avera.bridge.AveraEnergyHelper;
import com.advera.avera.combat.AveraCombatEvents;
import com.advera.avera.combat.AveraDamageSources;
import com.advera.avera.combat.ExecutionerKillTracker;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.CreatureCategoryRule;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionTarget;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.config.AveraConfig;
import com.advera.avera.data.AveraCatalogManager;
import com.advera.avera.registry.AveraRegistries;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * High-Voltage Executioner ({@code avera:high_voltage_executioner}) with a 16,384 FE/t input limit,
 * 800k FE buffer, 3x3x2 zone above, FakePlayer standard damage pipeline respecting BOSS shields &
 * caps, Loot Drop mode (looting 0..3) and Fluid Harvest mode (kill-time nonlinear yield, custom
 * creature fluid outputs, and {@link ExecutionerHook} callbacks).
 */
public class HighVoltageExecutionerBlockEntity extends AveraBaseMachineBlockEntity {

    public static final int LOOT_SLOTS = AveraConstants.EXECUTIONER_LOOT_SLOTS;
    public static final int SLOT_UPGRADE_START = LOOT_SLOTS;
    public static final int UPGRADE_SLOTS = 4;

    private static final GameProfile EXECUTIONER_PROFILE =
            new GameProfile(
                    UUID.fromString("a37e58d2-5a1c-4c36-9b48-2e91f1d6a701"), "[AdveraExecutioner]");

    private static final int[] LOOT_SLOT_INDICES = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    private final FluidTank inorganicTank =
            new FluidTank(AveraConstants.EXECUTIONER_TANK_CAPACITY, fs -> !fs.isEmpty()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final FluidTank organicTank =
            new FluidTank(AveraConstants.EXECUTIONER_TANK_CAPACITY, fs -> !fs.isEmpty()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
    private final AveraDualTankHandler fluidHandler =
            new AveraDualTankHandler(inorganicTank, organicTank, false, true);

    private ExecutionMode mode = ExecutionMode.LOOT_DROP;
    private int lootingLevel = 0;
    private int pulseCooldown = 0;
    private final Set<UUID> activeTargetIds = new HashSet<>();
    private int activeHoldTicks = 0;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int fe = (int) Math.min(Integer.MAX_VALUE, Math.floor(storedFe));
                    int cap = (int) Math.min(Integer.MAX_VALUE, Math.floor(feCapacity()));
                    return switch (index) {
                        case 0 -> AveraBaseMachineMenu.packLo(fe);
                        case 1 -> AveraBaseMachineMenu.packLo(cap);
                        case 2 -> inorganicTank.getFluidAmount();
                        case 3 -> organicTank.getFluidAmount();
                        case 4 -> mode.ordinal();
                        case 5 -> lootingLevel;
                        case 6 -> AveraBaseMachineMenu.packHi(fe);
                        case 7 -> AveraBaseMachineMenu.packHi(cap);
                        case 8 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(inorganicTank.getFluid()));
                        case 9 ->
                                AveraBridgePlatform.fluidRegistryId(
                                        AveraBridgePlatform.fluidId(organicTank.getFluid()));
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 10;
                }
            };

    public HighVoltageExecutionerBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BE.get(), pos, state);
    }

    protected HighVoltageExecutionerBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, LOOT_SLOTS + UPGRADE_SLOTS);
    }

    public FluidTank inorganicTank() {
        return inorganicTank;
    }

    public FluidTank organicTank() {
        return organicTank;
    }

    public ExecutionMode mode() {
        return mode;
    }

    public int lootingLevel() {
        return lootingLevel;
    }

    public void toggleMode() {
        mode =
                mode == ExecutionMode.LOOT_DROP
                        ? ExecutionMode.FLUID_HARVEST
                        : ExecutionMode.LOOT_DROP;
        setChanged();
        syncToClients();
    }

    public void setLootingLevel(int level) {
        this.lootingLevel = ExecutionerEngine.clampLootingLevel(level);
        setChanged();
        syncToClients();
    }

    /** Inserts a captured drop stack into the 9 internal loot slots, returning any leftover. */
    public ItemStack insertLootDrop(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        boolean changed = false;
        for (int i = 0; i < LOOT_SLOTS && !remaining.isEmpty(); i++) {
            ItemStack existing = inventory.getStackInSlot(i);
            if (!existing.isEmpty() && ItemHandlerHelper.canItemStacksStack(existing, remaining)) {
                int limit = Math.min(existing.getMaxStackSize(), inventory.getSlotLimit(i));
                int space = limit - existing.getCount();
                if (space > 0) {
                    int move = Math.min(space, remaining.getCount());
                    existing.grow(move);
                    remaining.shrink(move);
                    changed = true;
                }
            }
        }
        for (int i = 0; i < LOOT_SLOTS && !remaining.isEmpty(); i++) {
            if (inventory.getStackInSlot(i).isEmpty()) {
                int limit = Math.min(remaining.getMaxStackSize(), inventory.getSlotLimit(i));
                int move = Math.min(limit, remaining.getCount());
                inventory.setStackInSlot(i, remaining.split(move));
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
        return remaining;
    }

    @Override
    protected boolean usesPowerGrid() {
        return true;
    }

    @Override
    protected int baseRate() {
        return AveraConstants.EXECUTIONER_FE_RATE;
    }

    @Override
    protected int baseFeCapacity() {
        return AveraConstants.EXECUTIONER_FE_BUFFER;
    }

    @Override
    protected int upgradeSlotStart() {
        return SLOT_UPGRADE_START;
    }

    @Override
    protected int upgradeSlotCount() {
        return UPGRADE_SLOTS;
    }

    @Override
    protected boolean isSlotValid(int slot, ItemStack stack) {
        if (slot < LOOT_SLOTS) {
            return false;
        }
        return super.isSlotValid(slot, stack);
    }

    @Override
    protected int[] automatedSlots(@Nullable Direction side) {
        return LOOT_SLOT_INDICES;
    }

    @Override
    protected boolean canAutomateExtract(int slot, ItemStack stack, @Nullable Direction side) {
        return slot >= 0 && slot < LOOT_SLOTS;
    }

    @Override
    protected @Nullable IFluidHandler exposedFluidHandler(@Nullable Direction side) {
        return fluidHandler;
    }

    private AABB strikeZone() {
        return new AABB(
                worldPosition.getX() - 1.0,
                worldPosition.getY() + 1.0,
                worldPosition.getZ() - 1.0,
                worldPosition.getX() + 2.0,
                worldPosition.getY() + 3.0,
                worldPosition.getZ() + 2.0);
    }

    private static void immobilizeTarget(LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return;
        }
        Vec3 motion = target.getDeltaMovement();
        double clampedY = motion.y > 0.0 ? 0.0 : motion.y;
        if (Math.abs(motion.x) > 1.0E-4 || Math.abs(motion.z) > 1.0E-4 || motion.y > 0.0) {
            target.setDeltaMovement(0.0, clampedY, 0.0);
            target.hurtMarked = true;
        }
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setJumping(false);
        }
        target.addEffect(
                new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 127, true, false, false));
    }

    private void holdActiveTargets(ServerLevel server) {
        List<LivingEntity> inZone = server.getEntitiesOfClass(LivingEntity.class, strikeZone());
        for (LivingEntity entity : inZone) {
            if (entity.isAlive() && activeTargetIds.contains(entity.getUUID())) {
                immobilizeTarget(entity);
            }
        }
    }

    @Override
    protected void tickMachine(ServerLevel server) {
        var upgrades = upgradeStacks();
        if (!upgrades.isEmpty()) {
            AveraEnergyHelper.runItemUpgrades(
                    server, worldPosition, inventory, null, LOOT_SLOT_INDICES, upgrades);
            AveraEnergyHelper.runFluidUpgrades(server, worldPosition, upgrades, fluidHandler, null);
        }

        if (isRedstoneSuppressed()) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
            setLit(false);
            return;
        }

        int minStrikeFe = ExecutionerEngine.strikeEnergyPerTarget(mode, lootingLevel);
        if (storedFe < minStrikeFe) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
        } else if (activeHoldTicks > 0 && !activeTargetIds.isEmpty()) {
            activeHoldTicks--;
            holdActiveTargets(server);
            if (activeHoldTicks == 0) {
                activeTargetIds.clear();
            }
        }

        if (pulseCooldown > 0) {
            pulseCooldown--;
            return;
        }

        int interval = ExecutionerEngine.pulseIntervalTicks(installedUpgrades().overclockers());
        List<LivingEntity> entities = server.getEntitiesOfClass(LivingEntity.class, strikeZone());
        if (entities.isEmpty()) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
            setLit(false);
            pulseCooldown = interval;
            return;
        }

        String dimId = server.dimension().location().toString();
        List<ExecutionTarget> snapshots = new ArrayList<>(entities.size());
        Map<ExecutionTarget, LivingEntity> entityBySnapshot = new HashMap<>(entities.size());
        Map<ExecutionTarget, ExecutionerHook.ExecutionerContext> ctxBySnapshot =
                new HashMap<>(entities.size());
        List<String> blacklistedIds = new ArrayList<>();

        for (LivingEntity entity : entities) {
            if (!entity.isAlive() || entity.isSpectator()) {
                continue;
            }
            EntityType<?> type = entity.getType();
            String entityId = AveraBridgePlatform.entityId(type);
            if (type.is(AveraBridgePlatform.EXECUTIONER_BLACKLIST_TAG)) {
                blacklistedIds.add(entityId);
            }
            ExecutionTarget snapshot = buildSnapshot(entity, entityId);
            ExecutionerHook.ExecutionerContext ctx =
                    new ExecutionerHook.ExecutionerContext(
                            entityId,
                            snapshot.maxHealth(),
                            snapshot.category(),
                            mode,
                            lootingLevel,
                            dimId,
                            worldPosition.getX(),
                            worldPosition.getY(),
                            worldPosition.getZ(),
                            entity,
                            server);
            if (!AveraApi.allowExecution(ctx)) {
                continue;
            }
            snapshots.add(snapshot);
            entityBySnapshot.put(snapshot, entity);
            ctxBySnapshot.put(snapshot, ctx);
        }

        Set<String> blacklist = Set.copyOf(blacklistedIds);
        ExecutionerEngine.PulsePlan plan =
                ExecutionerEngine.planPulse(
                        snapshots,
                        blacklist,
                        mode,
                        lootingLevel,
                        (int) Math.floor(storedFe),
                        AveraConfig.executionerBaseDamage());

        if (plan.selectedTargets().isEmpty()) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
            setLit(false);
            pulseCooldown = interval;
            return;
        }

        consumeFe(plan.totalFeRequired());
        activeTargetIds.clear();
        activeHoldTicks = Math.max(interval + 2, 12);
        FakePlayer fakePlayer = FakePlayerFactory.get(server, EXECUTIONER_PROFILE);
        fakePlayer.setPos(
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        ItemStack heldWeapon = ItemStack.EMPTY;
        if (mode == ExecutionMode.LOOT_DROP && lootingLevel > 0) {
            heldWeapon = new ItemStack(Items.IRON_SWORD);
            heldWeapon.enchant(Enchantments.MOB_LOOTING, lootingLevel);
        }
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, heldWeapon);
        DamageSource source = AveraDamageSources.playerAttack(server, fakePlayer);

        for (ExecutionTarget targetSnap : plan.selectedTargets()) {
            LivingEntity entity = entityBySnapshot.get(targetSnap);
            if (entity == null || !entity.isAlive()) {
                continue;
            }
            ExecutionerHook.ExecutionerContext ctx = ctxBySnapshot.get(targetSnap);
            ExecutionerKillTracker.recordKill(
                    entity.getUUID(),
                    server.dimension(),
                    worldPosition,
                    mode,
                    server.getGameTime());
            AveraCombatEvents.runWithoutKnockback(
                    entity, () -> entity.hurt(source, (float) plan.damagePerTarget()));
            if (entity.isAlive()) {
                activeTargetIds.add(entity.getUUID());
                immobilizeTarget(entity);
            }

            if (!entity.isAlive() || entity.isDeadOrDying()) {
                List<FluidAmount> produced = List.of();
                if (mode == ExecutionMode.FLUID_HARVEST) {
                    List<FluidAmount> baseFluids =
                            ExecutionerEngine.computeKillFluids(
                                    targetSnap,
                                    blacklist,
                                    AveraConfig.playerCreatedIronGolemMultiplier());
                    produced =
                            ctx != null
                                    ? AveraApi.applyExecutionerFluidHooks(ctx, baseFluids)
                                    : baseFluids;
                    for (FluidAmount fa : produced) {
                        AveraDualTankHandler.fillAcross(
                                inorganicTank,
                                organicTank,
                                fa.fluidId(),
                                fa.amountMb(),
                                IFluidHandler.FluidAction.EXECUTE);
                    }
                }
                if (ctx != null) {
                    AveraApi.fireExecutionerPostKill(ctx, produced);
                }
            } else {
                ExecutionerKillTracker.clear(entity.getUUID());
            }

            server.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    entity.getX(),
                    entity.getY() + entity.getBbHeight() * 0.5,
                    entity.getZ(),
                    6,
                    0.25,
                    0.25,
                    0.25,
                    0.05);
        }
        fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        setLit(true);
        pulseCooldown = interval;
    }

    private ExecutionTarget buildSnapshot(LivingEntity entity, String entityId) {
        boolean isPlayer = entity instanceof Player;
        boolean isTamedOrOwned =
                (entity instanceof TamableAnimal tamable && tamable.isTame())
                        || (entity instanceof OwnableEntity ownable
                                && ownable.getOwnerUUID() != null);
        boolean isArmorStand = entity instanceof ArmorStand;
        boolean isPlayerIronGolem = entity instanceof IronGolem golem && golem.isPlayerCreated();

        CreatureCategory category;
        double inorgW = 0.5;
        double orgW = 0.5;
        List<FluidAmount> customOutputs = List.of();
        double yieldMultiplier = 1.0;

        Optional<CreatureCategoryRule> override =
                AveraCatalogManager.catalog().findCreatureRule(entityId);
        if (override.isPresent()) {
            CreatureCategoryRule rule = override.get();
            category = rule.category();
            inorgW = rule.inorganicWeight();
            orgW = rule.organicWeight();
            customOutputs = rule.fluidOutputs();
            yieldMultiplier = rule.yieldMultiplier();
        } else {
            EntityType<?> type = entity.getType();
            if (type.is(AveraBridgePlatform.INORGANIC_MOBS_TAG)) {
                category = CreatureCategory.INORGANIC;
            } else if (type.is(AveraBridgePlatform.HYBRID_MOBS_TAG)) {
                category = CreatureCategory.HYBRID;
            } else if (type.is(AveraBridgePlatform.ORGANIC_MOBS_TAG)) {
                category = CreatureCategory.ORGANIC;
            } else if (entity.getMobType() == MobType.UNDEAD) {
                category = CreatureCategory.HYBRID;
            } else {
                category = CreatureCategory.ORGANIC;
            }
        }

        return new ExecutionTarget(
                entityId,
                entity.getMaxHealth(),
                isPlayer,
                isTamedOrOwned,
                isArmorStand,
                isPlayerIronGolem,
                category,
                inorgW,
                orgW,
                customOutputs,
                yieldMultiplier);
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        collector.statusLine(
                mode == ExecutionMode.LOOT_DROP
                        ? "gui.avera.executioner.mode.loot"
                        : "gui.avera.executioner.mode.fluid");
    }

    @Override
    protected void saveMachineData(CompoundTag tag) {
        tag.put("InorganicTank", inorganicTank.writeToNBT(new CompoundTag()));
        tag.put("OrganicTank", organicTank.writeToNBT(new CompoundTag()));
        tag.putInt("Mode", mode.ordinal());
        tag.putInt("LootingLevel", lootingLevel);
    }

    @Override
    protected void loadMachineData(CompoundTag tag) {
        if (tag.contains("InorganicTank")) {
            inorganicTank.readFromNBT(tag.getCompound("InorganicTank"));
        }
        if (tag.contains("OrganicTank")) {
            organicTank.readFromNBT(tag.getCompound("OrganicTank"));
        }
        int m = tag.getInt("Mode");
        ExecutionMode[] values = ExecutionMode.values();
        mode = m >= 0 && m < values.length ? values[m] : ExecutionMode.LOOT_DROP;
        lootingLevel = ExecutionerEngine.clampLootingLevel(tag.getInt("LootingLevel"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.high_voltage_executioner");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new HighVoltageExecutionerMenu(id, playerInv, this, syncData);
    }
}
