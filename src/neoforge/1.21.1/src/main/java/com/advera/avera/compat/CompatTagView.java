package com.advera.avera.compat;

import net.minecraft.nbt.CompoundTag;

/**
 * NeoForge 1.21.1 adapter exposing a {@link CompoundTag} via {@link AveraCompatTelemetry.TagView}.
 */
public final class CompatTagView {

    private CompatTagView() {}

    public static AveraCompatTelemetry.TagView of(CompoundTag tag) {
        return new View121(tag);
    }

    private record View121(CompoundTag tag) implements AveraCompatTelemetry.TagView {

        @Override
        public boolean contains(String key) {
            return tag.contains(key);
        }

        @Override
        public int getInt(String key, int fallback) {
            return tag.contains(key) ? tag.getInt(key) : fallback;
        }

        @Override
        public String getString(String key, String fallback) {
            return tag.contains(key) ? tag.getString(key) : fallback;
        }
    }
}
