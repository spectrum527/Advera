package com.advera.avera.common.execution;

/** Operating mode of the High-Voltage Executioner ({@code avera:high_voltage_executioner}). */
public enum ExecutionMode {
    /** Drops loot into internal inventory with configurable looting level 0..3. */
    LOOT_DROP,
    /** Suppresses drops/XP and harvests mana fluid once at the moment of kill (fixed L=0 EU). */
    FLUID_HARVEST
}
