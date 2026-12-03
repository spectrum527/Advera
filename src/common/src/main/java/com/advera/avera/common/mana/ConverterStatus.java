package com.advera.avera.common.mana;

/** Operational status of a mana converter machine on a given tick. */
public enum ConverterStatus {
    /** No valid input or insufficient input count. */
    IDLE,
    /** Valid input present, but sunlight or thermal energy is unavailable. */
    NO_ENERGY_SOURCE,
    /** Actively progressing toward completion. */
    RUNNING,
    /** Paused because one or both output tanks lack space for the full conversion output. */
    OUTPUT_FULL
}
