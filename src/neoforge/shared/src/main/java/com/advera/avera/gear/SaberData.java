package com.advera.avera.gear;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The switch is absent when off, so 26.x can use the standard has_component predicate. */
final class SaberData {
    private static final DeferredRegister<DataComponentType<?>> TYPES =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, "avera");
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FE =
            TYPES.register(
                    "saber_fe",
                    () ->
                            DataComponentType.<Integer>builder()
                                    .persistent(Codec.INT)
                                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                                    .build());
    private static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ACTIVE =
            TYPES.register(
                    "saber_active",
                    () ->
                            DataComponentType.<Boolean>builder()
                                    .persistent(Codec.BOOL)
                                    .networkSynchronized(ByteBufCodecs.BOOL)
                                    .build());

    static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    static int charge(ItemStack stack) {
        return stack.getOrDefault(FE.get(), 0);
    }

    static void charge(ItemStack stack, int value) {
        if (value > 0) stack.set(FE.get(), value);
        else stack.remove(FE.get());
    }

    static boolean active(ItemStack stack) {
        return stack.getOrDefault(ACTIVE.get(), false);
    }

    static void active(ItemStack stack, boolean enabled) {
        if (enabled) stack.set(ACTIVE.get(), true);
        else stack.remove(ACTIVE.get());
    }
}
