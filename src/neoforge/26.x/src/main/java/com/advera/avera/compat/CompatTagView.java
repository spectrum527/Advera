package com.advera.avera.compat;

import net.minecraft.nbt.CompoundTag;

/**
 * NeoForge 26.x adapter exposing a {@link CompoundTag} via {@link AveraCompatTelemetry.TagView}.
 */
public final class CompatTagView {

    private CompatTagView() {}

    public static AveraCompatTelemetry.TagView of(CompoundTag tag) {
        return new View26(tag);
    }

    private record View26(CompoundTag tag) implements AveraCompatTelemetry.TagView {

        @Override
        public boolean contains(String key) {
            return tag.contains(key);
        }

        @Override
        public int getInt(String key, int fallback) {
            return tag.getIntOr(key, fallback);
        }

        @Override
        public String getString(String key, String fallback) {
            return tag.getStringOr(key, fallback);
        }
    }
}
