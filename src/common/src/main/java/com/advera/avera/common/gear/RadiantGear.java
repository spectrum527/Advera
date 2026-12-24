package com.advera.avera.common.gear;

import java.util.List;
import java.util.Set;

/** Shared upgrade costs, baseline attributes and brewing times. */
public final class RadiantGear {
    public static final String PREFIX = "radiant_copper_";
    public static final String INGOT = PREFIX + "ingot";
    public static final String DUST = PREFIX + "dust";
    public static final String POWDER = "ominous_powder";
    public static final String SABER = "quantum_saber";
    public static final int ENCHANTABILITY = 24;
    public static final int TOOL_USES = 3048;
    public static final int ARMOR_FACTOR = 56;
    public static final float MINING_SPEED = 12;
    public static final int WEAKNESS_TICKS = 100;
    public static final int SABER_DAMAGE = 20;
    public static final float SWORD_SPEED = -2.4f;
    public static final int BOW_USES = 1152;
    public static final int CROSSBOW_USES = 1395;
    public static final int TRIDENT_USES = 1000;
    public static final int SHIELD_USES = 1344;

    public static final List<String> BASIC =
            List.of(
                    "sword",
                    "axe",
                    "pickaxe",
                    "shovel",
                    "hoe",
                    "helmet",
                    "chestplate",
                    "leggings",
                    "boots",
                    "bow",
                    "crossbow",
                    "shield",
                    "trident");
    public static final List<String> MODERN = List.of("spear", "horse_armor", "nautilus_armor");
    private static final Set<String> VANILLA = Set.of("bow", "crossbow", "shield", "trident");

    private RadiantGear() {}

    /**
     * Accept exact registry keys only. The caller checks the output is available in this version.
     */
    public static String upgrade(String source, int ingots) {
        if (ingots != (source.equals("minecraft:trident") ? 3 : 1)) return null;
        if ("aether:netherite_gloves".equals(source)) return PREFIX + "gloves";
        if (!source.startsWith("minecraft:")) return null;
        String path = source.substring("minecraft:".length());
        if (VANILLA.contains(path)) return PREFIX + path;
        if (!path.startsWith("netherite_")) return null;
        String kind = path.substring("netherite_".length());
        return (BASIC.contains(kind) && !VANILLA.contains(kind)) || MODERN.contains(kind)
                ? PREFIX + kind
                : null;
    }

    /** Half the projectile damage left after mitigation and absorption. */
    public static float magicDamage(float damage) {
        return Float.isFinite(damage) && damage > 0 ? damage * .5f : 0;
    }

    /** One brewing profile, including the vanilla long and strong variants. */
    public record Brew(String name, String ingredient, int duration, int extended, int strong) {}

    public static final List<Brew> BREWS =
            List.of(
                    new Brew("defense", DUST, 3600, 9600, 1800),
                    new Brew("ominous", POWDER, 3600, 9600, 1800));
}
