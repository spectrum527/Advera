package com.advera.avera.combat;

import com.advera.avera.common.execution.ExecutionMode;
import com.advera.avera.machine.HighVoltageExecutionerBlockEntity;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Tracks recent High-Voltage Executioner kills so {@code LivingDropsEvent} and {@code
 * LivingExperienceDropEvent} can cleanly cancel drops/XP on fluid-harvest kills or route drops into
 * the Executioner's 9 loot slots.
 */
public final class ExecutionerKillTracker {

    public record KillRecord(
            ResourceKey<Level> dimension, BlockPos pos, ExecutionMode mode, long gameTime) {}

    private static final Map<UUID, KillRecord> RECENT_KILLS = new ConcurrentHashMap<>();

    private ExecutionerKillTracker() {}

    public static void recordKill(
            UUID entityId,
            ResourceKey<Level> dimension,
            BlockPos pos,
            ExecutionMode mode,
            long time) {
        RECENT_KILLS.put(entityId, new KillRecord(dimension, pos.immutable(), mode, time));
        if (RECENT_KILLS.size() > 256) {
            RECENT_KILLS.entrySet().removeIf(e -> time - e.getValue().gameTime() > 40L);
        }
    }

    public static KillRecord lookup(UUID entityId, long currentGameTime) {
        KillRecord rec = RECENT_KILLS.get(entityId);
        if (rec == null) {
            return null;
        }
        if (currentGameTime - rec.gameTime() > 20L) {
            RECENT_KILLS.remove(entityId);
            return null;
        }
        return rec;
    }

    public static HighVoltageExecutionerBlockEntity resolveExecutioner(
            Level level, KillRecord record) {
        if (level == null || record == null || !level.dimension().equals(record.dimension())) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(record.pos());
        return be instanceof HighVoltageExecutionerBlockEntity exec ? exec : null;
    }

    public static void clear(UUID entityId) {
        RECENT_KILLS.remove(entityId);
    }
}
