package com.advera.avera.common.config;

/**
 * Default configuration values for Advera shared across NeoForge and Forge server/common configs.
 */
public final class AveraConfigDefaults {

    public static final boolean ENABLE_DRAGON_EGG_REPLICATION = false;
    public static final double PLAYER_CREATED_IRON_GOLEM_MULTIPLIER = 0.5;
    public static final boolean ENABLE_AETHER_KEY_RECASTING = true;
    public static final double EXECUTIONER_BASE_DAMAGE = 8.0;
    public static final int ENCHANT_UPGRADER_MAX_OVERCAP = 3;
    public static final int ENCHANT_UPGRADER_GLOBAL_HARD_CAP = 10;
    public static final int BOMB_COOLDOWN_TICKS = 15;
    public static final double BOMB_CENTER_DAMAGE = 30.0;
    public static final double BOMB_RADIUS = 4.0;

    private AveraConfigDefaults() {}

    /**
     * Immutable runtime snapshot of configurable gameplay parameters.
     *
     * @param enableDragonEggReplication whether Ice and Fire dragon egg fragile molds are active
     * @param playerCreatedIronGolemMultiplier fluid harvest multiplier for player-built iron golems
     * @param enableAetherKeyRecasting whether Aether dungeon key recasting recipes are active
     * @param executionerBaseDamage base damage per pulse per target in the High-Voltage Executioner
     * @param enchantUpgraderMaxOvercap maximum levels allowed above vanilla max enchantment level
     * @param enchantUpgraderGlobalHardCap global ceiling for enchantment upgrader target levels
     * @param bombCooldownTicks item throw cooldown in ticks for Unstable Mana Bombs
     * @param bombCenterDamage center magic damage of Unstable Mana Bombs
     * @param bombRadius explosion radius in blocks for Unstable Mana Bombs
     */
    public record AveraConfigSnapshot(
            boolean enableDragonEggReplication,
            double playerCreatedIronGolemMultiplier,
            boolean enableAetherKeyRecasting,
            double executionerBaseDamage,
            int enchantUpgraderMaxOvercap,
            int enchantUpgraderGlobalHardCap,
            int bombCooldownTicks,
            double bombCenterDamage,
            double bombRadius) {

        /**
         * Returns a snapshot populated with all canonical defaults.
         *
         * @return default configuration snapshot
         */
        public static AveraConfigSnapshot defaults() {
            return new AveraConfigSnapshot(
                    ENABLE_DRAGON_EGG_REPLICATION,
                    PLAYER_CREATED_IRON_GOLEM_MULTIPLIER,
                    ENABLE_AETHER_KEY_RECASTING,
                    EXECUTIONER_BASE_DAMAGE,
                    ENCHANT_UPGRADER_MAX_OVERCAP,
                    ENCHANT_UPGRADER_GLOBAL_HARD_CAP,
                    BOMB_COOLDOWN_TICKS,
                    BOMB_CENTER_DAMAGE,
                    BOMB_RADIUS);
        }
    }
}
