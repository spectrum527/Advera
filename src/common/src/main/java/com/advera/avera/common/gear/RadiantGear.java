package com.advera.avera.common.gear;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Shared upgrade costs, baseline attributes and brewing times. */
public final class RadiantGear {
    public static final String PREFIX = "radiant_copper_";
    public static final String INGOT = PREFIX + "ingot";
    public static final String DUST = PREFIX + "dust";
    public static final String POWDER = "ominous_powder";
    public static final int ENCHANTABILITY = 24;
    public static final int TOOL_USES = 3048;
    public static final int ARMOR_FACTOR = 56;
    public static final float MINING_SPEED = 12;
    public static final int WEAKNESS_TICKS = 100;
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

    /** Exact input IDs and their local output paths. Platforms only expose registered pairs. */
    public static final Map<String, String> UPGRADES = upgrades();

    private RadiantGear() {}

    private static Map<String, String> upgrades() {
        var pairs = new LinkedHashMap<String, String>();
        for (String kind : BASIC) {
            String prefix = VANILLA.contains(kind) ? "minecraft:" : "minecraft:netherite_";
            pairs.put(prefix + kind, PREFIX + kind);
        }
        for (String kind : MODERN) pairs.put("minecraft:netherite_" + kind, PREFIX + kind);
        pairs.put("aether:netherite_gloves", PREFIX + "gloves");
        return Collections.unmodifiableMap(pairs);
    }

    /** Number of ingots consumed by one successful smithing operation. */
    public static int ingotCost(String source) {
        return source.equals("minecraft:trident") ? 3 : 1;
    }

    /** Accept exact registry keys and sufficient ingots in the addition stack. */
    public static String upgrade(String source, int ingots) {
        return ingots >= ingotCost(source) ? UPGRADES.get(source) : null;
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
