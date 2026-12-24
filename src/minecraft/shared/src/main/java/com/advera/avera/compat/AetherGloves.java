package com.advera.avera.compat;

import java.lang.reflect.Constructor;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import org.slf4j.LoggerFactory;

/**
 * Soft link to the native glove slot. Never put the Aether or its accessory API on the compile
 * classpath.
 */
public final class AetherGloves {
    private static final String GLOVES = "com.aetherteam.aether.item.accessories.gloves.GlovesItem";

    private AetherGloves() {}

    /** Resolve the version's public constructor before adding a registry entry. */
    public static boolean available() {
        try {
            return constructor() != null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    private static Constructor<?> constructor() throws ClassNotFoundException {
        for (var factory :
                Class.forName(GLOVES, false, AetherGloves.class.getClassLoader())
                        .getConstructors()) {
            var args = factory.getParameterTypes();
            if (args.length == 5
                    && args[1] == double.class
                    && args[2] == String.class
                    && args[4] == Item.Properties.class) return factory;
        }
        return null;
    }

    /**
     * Use Aether’s iron glove texture with the new armor material and the native +1 attack bonus.
     */
    public static Item create(Object material, Item.Properties properties) {
        try {
            var factory = constructor();
            Object sound = SoundEvents.ARMOR_EQUIP_NETHERITE;
            if (factory.getParameterTypes()[3] == Supplier.class)
                sound = (Supplier<Object>) () -> SoundEvents.ARMOR_EQUIP_NETHERITE;
            var item = (Item) factory.newInstance(material, 1.0, "iron_gloves", sound, properties);
            item.getClass()
                    .getMethod("setRenderTexture", String.class, String.class)
                    .invoke(item, "aether", "iron_gloves");
            return item;
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException e) {
            LoggerFactory.getLogger(AetherGloves.class).warn("Aether glove API unavailable", e);
            return new Item(properties);
        }
    }

    /**
     * Newer Aether versions use Accessories, older versions expose Curios directly through the
     * item.
     */
    public static void bind(Item gloves) {
        try {
            var api = Class.forName("io.wispforest.accessories.api.AccessoriesAPI");
            for (var method : api.getMethods()) {
                var args = method.getParameterTypes();
                if (method.getName().equals("registerAccessory")
                        && args.length == 2
                        && args[0].isInstance(gloves)
                        && args[1].isInstance(gloves)) {
                    method.invoke(null, gloves, gloves);
                    return;
                }
            }
        } catch (ClassNotFoundException ignored) {
            // The Curios version has no separate registration step.
        } catch (ReflectiveOperationException | LinkageError e) {
            LoggerFactory.getLogger(AetherGloves.class)
                    .warn("Unable to bind radiant copper gloves", e);
        }
    }
}
