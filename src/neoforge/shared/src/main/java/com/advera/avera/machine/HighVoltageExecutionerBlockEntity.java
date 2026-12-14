package com.advera.avera.machine;

import com.advera.avera.AveraConfig;
import com.advera.avera.AveraRegistries;
import com.advera.avera.api.AveraApi;
import com.advera.avera.api.AveraTelemetryProvider;
import com.advera.avera.api.ExecutionerHook;
import com.advera.avera.bridge.AveraExternalRecipes;
import com.advera.avera.combat.AveraCombatEvents;
import com.advera.avera.common.AveraConstants;
import com.advera.avera.common.execution.CreatureCategory;
import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.common.execution.ExecutionTarget;
import com.advera.avera.common.execution.ExecutionerEngine;
import com.advera.avera.common.mana.FluidAmount;
import com.advera.avera.gui.HighVoltageExecutionerMenu;
import com.advera.avera.platform.AveraDataReader;
import com.advera.avera.platform.AveraDataWriter;
import com.advera.avera.platform.AveraFluidTankView;
import com.advera.avera.platform.AveraPlatform;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * High-Voltage Executioner ({@code avera:high_voltage_executioner}): 800,000 FE buffer, 3x3x2
 * strike zone above block, Loot Drop (Looting 0..3 @ 256*2^L FE) and Fluid Harvest (kill-only
 * nonlinear yield, cancels drops &amp; XP) modes, 9 loot slots, dual 16,000 mB dynamic output
 * tanks, extensible {@link ExecutionerHook} callbacks, and 4 upgrades.
 */
public class HighVoltageExecutionerBlockEntity extends AveraMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer {

    public static final int SLOT_LOOT_START = 0;
    public static final int LOOT_COUNT = AveraConstants.EXECUTIONER_LOOT_SLOTS;
    public static final int SLOT_UPGRADE_START = LOOT_COUNT;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = LOOT_COUNT + UPGRADE_COUNT;

    private static final int[] LOOT_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    private final SimpleManaTank inorganicTank =
            SimpleManaTank.filtered(
                    id -> true,
                    AveraConstants.EXECUTIONER_TANK_CAPACITY,
                    AveraConstants.INORGANIC_MANA_ID);
    private final SimpleManaTank organicTank =
            SimpleManaTank.filtered(
                    id -> true,
                    AveraConstants.EXECUTIONER_TANK_CAPACITY,
                    AveraConstants.ORGANIC_MANA_ID);

    private long storedFe;
    private int workCost;
    private int demand;

    @Override
    public long feStored() {
        return storedFe;
    }

    @Override
    public long feCapacity() {
        return Math.max(storedFe, Math.max(workCost, bufferSize()));
    }

    private ExecutionMode mode = ExecutionMode.LOOT_DROP;
    private int lootingLevel;
    private int pulseCooldown;
    private int activeGlowTicks;
    private final Set<UUID> activeTargetIds = new HashSet<>();
    private int activeHoldTicks;

    public HighVoltageExecutionerBlockEntity(BlockPos pos, BlockState state) {
        this(AveraRegistries.HIGH_VOLTAGE_EXECUTIONER_BE.get(), pos, state);
    }

    protected HighVoltageExecutionerBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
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

    @Override
    public void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        demand = 0;
        workCost = 0;
        boolean changed = false;

        changed |=
                runFluidEjectorUpgrades(
                        level, SLOT_UPGRADE_START, UPGRADE_COUNT, inorganicTank, organicTank);
        for (int slot = SLOT_LOOT_START; slot < SLOT_LOOT_START + LOOT_COUNT; slot++) {
            if (!items.get(slot).isEmpty()) {
                changed |=
                        runItemAutomation(
                                level, -1, slot, SLOT_UPGRADE_START, UPGRADE_COUNT, s -> false);
            }
        }

        if (activeGlowTicks > 0) {
            activeGlowTicks--;
        }

        if (isDisabledByRedstone(level, SLOT_UPGRADE_START, UPGRADE_COUNT)) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
            syncLitState(level, state, false);
            if (changed) setChanged();
            return;
        }

        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        int interval = ExecutionerEngine.pulseIntervalTicks(up.overclockers());

        int minStrikeFe = ExecutionerEngine.strikeEnergyPerTarget(mode, lootingLevel);
        if (storedFe < minStrikeFe) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
        } else if (activeHoldTicks > 0 && !activeTargetIds.isEmpty()) {
            activeHoldTicks--;
            holdActiveTargets(level);
            if (activeHoldTicks == 0) {
                activeTargetIds.clear();
            }
        }

        if (pulseCooldown > 0) {
            pulseCooldown--;
        }
        if (pulseCooldown <= 0) {
            pulseCooldown = interval;
            if (executePulse(level, interval)) {
                activeGlowTicks = Math.max(interval, 10);
                changed = true;
            }
        }

        syncLitState(level, state, activeGlowTicks > 0);
        if (changed) {
            setChanged();
        }
    }

    @Override
    protected void appendMachineTelemetry(AveraTelemetryProvider.Collector collector) {
        collector.statusLine(
                mode == ExecutionMode.FLUID_HARVEST
                        ? "gui.avera.executioner.mode.fluid"
                        : "gui.avera.executioner.mode.loot");
    }

    private void holdActiveTargets(ServerLevel level) {
        List<LivingEntity> inZone = level.getEntitiesOfClass(LivingEntity.class, strikeZone());
        for (LivingEntity entity : inZone) {
            if (entity.isAlive() && activeTargetIds.contains(entity.getUUID())) {
                AveraPlatform.applyExecutionerImmobilize(entity);
            }
        }
    }

    private ExecutionerHook.ExecutionerContext hookContext(
            ServerLevel level, LivingEntity entity, ExecutionTarget target) {
        return new ExecutionerHook.ExecutionerContext(
                target.entityId(),
                target.maxHealth(),
                target.category(),
                mode,
                lootingLevel,
                AveraPlatform.dimensionId(level),
                worldPosition.getX(),
                worldPosition.getY(),
                worldPosition.getZ(),
                entity,
                level);
    }

    private boolean executePulse(ServerLevel level, int interval) {
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, strikeZone());
        if (entities.isEmpty()) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
            return false;
        }

        var targets = new ArrayList<ExecutionTarget>(entities.size());
        var byTarget = new HashMap<ExecutionTarget, LivingEntity>(entities.size());
        var blacklist = new HashSet<String>();
        boolean hasHooks = !AveraApi.executionerHooks().isEmpty();

        for (LivingEntity entity : entities) {
            if (!entity.isAlive() || entity.isSpectator()) {
                continue;
            }
            String eid = AveraPlatform.entityId(entity);
            if (AveraPlatform.hasEntityTag(entity, "avera:executioner_blacklist")) {
                blacklist.add(eid);
            }
            ExecutionTarget snapshot = buildTargetSnapshot(entity, eid);
            if (hasHooks && !AveraApi.allowExecution(hookContext(level, entity, snapshot))) {
                continue;
            }
            targets.add(snapshot);
            byTarget.put(snapshot, entity);
        }

        var plan =
                ExecutionerEngine.planPulse(
                        targets,
                        blacklist,
                        mode,
                        lootingLevel,
                        (int) Math.floor(storedFe),
                        AveraConfig.executionerBaseDamage());
        if (plan.selectedTargets().isEmpty()) {
            activeTargetIds.clear();
            activeHoldTicks = 0;
            return false;
        }

        storedFe = Math.max(0L, storedFe - plan.totalFeRequired());
        activeTargetIds.clear();
        activeHoldTicks = Math.max(interval + 2, 12);
        var fakePlayer = AveraPlatform.getFakePlayer(level);
        fakePlayer.setPos(
                worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5);

        ItemStack lootingTool = ItemStack.EMPTY;
        if (mode == ExecutionMode.LOOT_DROP && lootingLevel > 0) {
            lootingTool = new ItemStack(Items.DIAMOND_SWORD);
            AveraPlatform.setEnchantmentLevel(
                    level, lootingTool, "minecraft:looting", lootingLevel);
        }

        for (ExecutionTarget target : plan.selectedTargets()) {
            LivingEntity living = byTarget.get(target);
            if (living == null || !living.isAlive()) {
                continue;
            }
            boolean wasAlive = living.isAlive();
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, lootingTool.copy());
            AveraCombatEvents.beginExecutionStrike(living.getUUID(), this, mode);
            try {
                // Standard playerAttack via FakePlayer strictly respects BOSS shields & damage
                // caps, while suppressing knockback so targets stay inside the execution zone.
                var source = level.damageSources().playerAttack(fakePlayer);
                AveraCombatEvents.runWithoutKnockback(
                        living,
                        () ->
                                AveraPlatform.hurtEntity(
                                        living, level, source, (float) plan.damagePerTarget()));
            } finally {
                AveraCombatEvents.endExecutionStrike(living.getUUID());
                fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            if (living.isAlive()) {
                activeTargetIds.add(living.getUUID());
                AveraPlatform.applyExecutionerImmobilize(living);
            }

            level.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    living.getX(),
                    living.getY() + living.getBbHeight() * 0.5,
                    living.getZ(),
                    6,
                    0.25,
                    0.35,
                    0.25,
                    0.04);

            // Kill-only nonlinear fluid harvest in FLUID_HARVEST mode + post-kill hooks
            if (wasAlive && !living.isAlive()) {
                List<FluidAmount> producedFluids = List.of();
                if (mode == ExecutionMode.FLUID_HARVEST) {
                    producedFluids =
                            ExecutionerEngine.computeKillFluids(
                                    target,
                                    blacklist,
                                    AveraConfig.playerCreatedIronGolemMultiplier());
                    if (hasHooks) {
                        producedFluids =
                                AveraApi.applyExecutionerFluidHooks(
                                        hookContext(level, living, target), producedFluids);
                    }
                    for (FluidAmount fa : producedFluids) {
                        if (fa != null && fa.amountMb() > 0) {
                            SimpleManaTank.fillAcross(
                                    fa.fluidId(), fa.amountMb(), false, inorganicTank, organicTank);
                        }
                    }
                }
                if (hasHooks) {
                    AveraApi.fireExecutionerPostKill(
                            hookContext(level, living, target), producedFluids);
                }
            }
        }
        return true;
    }

    private static ExecutionTarget buildTargetSnapshot(LivingEntity entity, String entityId) {
        boolean isPlayer = entity instanceof Player;
        boolean isTamedOrOwned = AveraPlatform.isTamedOrOwned(entity);
        boolean isArmorStand = entity instanceof ArmorStand;
        boolean isPlayerIronGolem = AveraPlatform.isPlayerCreatedIronGolem(entity);

        CreatureCategory category;
        double inorgWeight = 0.5;
        double orgWeight = 0.5;
        List<FluidAmount> customOutputs = List.of();
        double yieldMultiplier = 1.0;

        var ruleOpt = AveraExternalRecipes.catalog().findCreatureRule(entityId);
        if (ruleOpt.isPresent()) {
            var rule = ruleOpt.get();
            category = rule.category();
            inorgWeight = rule.inorganicWeight();
            orgWeight = rule.organicWeight();
            customOutputs = rule.fluidOutputs();
            yieldMultiplier = rule.yieldMultiplier();
        } else if (AveraPlatform.hasEntityTag(entity, "avera:inorganic_mobs")) {
            category = CreatureCategory.INORGANIC;
            inorgWeight = 1.0;
            orgWeight = 0.0;
        } else if (AveraPlatform.hasEntityTag(entity, "avera:hybrid_mobs")) {
            category = CreatureCategory.HYBRID;
        } else if (AveraPlatform.hasEntityTag(entity, "avera:organic_mobs")) {
            category = CreatureCategory.ORGANIC;
            inorgWeight = 0.0;
            orgWeight = 1.0;
        } else if (AveraPlatform.isUndead(entity)) {
            // Aligned with Forge 1.19.2: default undead mobs classify as HYBRID.
            category = CreatureCategory.HYBRID;
        } else {
            category = CreatureCategory.ORGANIC;
            inorgWeight = 0.0;
            orgWeight = 1.0;
        }

        return new ExecutionTarget(
                entityId,
                entity.getMaxHealth(),
                isPlayer,
                isTamedOrOwned,
                isArmorStand,
                isPlayerIronGolem,
                category,
                inorgWeight,
                orgWeight,
                customOutputs,
                yieldMultiplier);
    }

    /**
     * Inserts collected loot drops into the 9 internal loot slots; returns uninserted remainder.
     */
    public ItemStack insertLoot(ItemStack incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = incoming.copy();
        for (int i = SLOT_LOOT_START;
                i < SLOT_LOOT_START + LOOT_COUNT && !remaining.isEmpty();
                i++) {
            ItemStack existing = items.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int space = existing.getMaxStackSize() - existing.getCount();
                if (space > 0) {
                    int move = Math.min(space, remaining.getCount());
                    existing.grow(move);
                    remaining.shrink(move);
                }
            }
        }
        for (int i = SLOT_LOOT_START;
                i < SLOT_LOOT_START + LOOT_COUNT && !remaining.isEmpty();
                i++) {
            if (items.get(i).isEmpty()) {
                int move = Math.min(remaining.getMaxStackSize(), remaining.getCount());
                items.set(i, remaining.split(move));
            }
        }
        if (remaining.getCount() != incoming.getCount()) {
            setChanged();
        }
        return remaining;
    }

    public void toggleMode() {
        this.mode =
                this.mode == ExecutionMode.LOOT_DROP
                        ? ExecutionMode.FLUID_HARVEST
                        : ExecutionMode.LOOT_DROP;
        setChanged();
    }

    public void setLootingLevel(int level) {
        this.lootingLevel = ExecutionerEngine.clampLootingLevel(level);
        setChanged();
    }

    private int bufferSize() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return (int)
                Math.min(
                        Integer.MAX_VALUE,
                        AveraConstants.EXECUTIONER_FE_BUFFER + 40_000L * up.storage());
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SINK_PORTS;
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return !isRemoved() && lastTick == level.getServer().getTickCount();
    }

    @Override
    public double receive(double offered) {
        long cap = feCapacity();
        double free = Math.max(0.0, cap - storedFe);
        long accepted =
                Double.isFinite(offered) && offered > 0 ? (long) Math.min(free, offered) : 0;
        if (accepted > 0.0) {
            storedFe += accepted;
            setChanged();
        }
        return accepted;
    }

    @Override
    public long maxExtract() {
        return 0;
    }

    @Override
    public long maxReceive() {
        var up = installedUpgrades(SLOT_UPGRADE_START, UPGRADE_COUNT);
        return demand > 0
                ? AveraConstants.inputRate(demand, up.transformers())
                : AveraConstants.transferRate(
                        AveraConstants.EXECUTIONER_FE_RATE, up.transformers());
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(storedFe, feCapacity());
    }

    @Override
    public AveraFluidTankView fluidCapabilityTank(Direction side) {
        return SimpleManaTank.viewOf(this::setChanged, false, true, inorganicTank, organicTank);
    }

    @Override
    public List<FluidContents> fluidContents() {
        return SimpleManaTank.contentsList(inorganicTank, organicTank);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? LOOT_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= SLOT_UPGRADE_START && isAnySupportedUpgrade(stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= SLOT_LOOT_START
                && slot < SLOT_LOOT_START + LOOT_COUNT
                && MachineAccess.allowsOutput(this, side);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.avera.high_voltage_executioner");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inv, Player player) {
        return new HighVoltageExecutionerMenu(containerId, inv, this);
    }

    @Override
    protected void saveState(AveraDataWriter out) {
        out.putItems("avera_items", items);
        inorganicTank.save(out, "avera_inorg");
        organicTank.save(out, "avera_org");
        out.putLong("fe", storedFe);
        out.putString("avera_mode", mode.name());
        out.putInt("avera_looting", lootingLevel);
    }

    @Override
    protected void loadState(AveraDataReader in) {
        in.loadItems("avera_items", items);
        inorganicTank.load(in, "avera_inorg");
        organicTank.load(in, "avera_org");
        storedFe = Math.max(0L, in.getLong("fe", 0));
        String modeStr = in.getString("avera_mode", ExecutionMode.LOOT_DROP.name());
        try {
            mode = ExecutionMode.valueOf(modeStr);
        } catch (IllegalArgumentException ex) {
            mode = ExecutionMode.LOOT_DROP;
        }
        lootingLevel = ExecutionerEngine.clampLootingLevel(in.getInt("avera_looting", 0));
    }

    public int inorganicMb() {
        return inorganicTank.amount();
    }

    public int organicMb() {
        return organicTank.amount();
    }

    public String tank0FluidId() {
        return inorganicTank.fluidId();
    }

    public String tank1FluidId() {
        return organicTank.fluidId();
    }

    public long storedFe() {
        return storedFe;
    }

    public ExecutionMode mode() {
        return mode;
    }

    public int lootingLevel() {
        return lootingLevel;
    }
}
