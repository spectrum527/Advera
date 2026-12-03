package com.advera.avera.qa;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared assertion recorder, structured Properties/JSON report writer, and world utilities for the
 * live NeoForge Advera QA harness.
 */
public final class QaChecks {

    private static final Logger LOGGER = LoggerFactory.getLogger(QaChecks.class);

    public static final int FLOOR_Y = 64;

    private final Map<String, String> passedChecks = new LinkedHashMap<>();
    private final Map<String, String> metadata = new LinkedHashMap<>();

    public void putMeta(String key, String value) {
        metadata.put(key, value);
    }

    public void check(String key, boolean condition, String detail) {
        if (!condition) {
            throw new AssertionError("QA check failed [" + key + "]: " + detail);
        }
        passedChecks.put(key, detail == null || detail.isEmpty() ? "passed" : detail);
        LOGGER.info("[avera-qa PASS] {}: {}", key, detail);
    }

    public void check(String key, boolean condition) {
        check(key, condition, "passed");
    }

    public int passedCount() {
        return passedChecks.size();
    }

    public void writeReports(String phase, int ticks, Throwable failure) throws IOException {
        long pid = ProcessHandle.current().pid();
        Properties props = new Properties();
        props.setProperty("phase", phase);
        props.setProperty("pid", Long.toString(pid));
        props.setProperty("ticks", Integer.toString(ticks));
        props.setProperty("status", failure == null ? "passed" : "failed");
        props.setProperty("passedCount", Integer.toString(passedChecks.size()));
        for (Map.Entry<String, String> e : metadata.entrySet()) {
            props.setProperty(e.getKey(), e.getValue());
        }
        for (Map.Entry<String, String> e : passedChecks.entrySet()) {
            props.setProperty("check." + e.getKey(), e.getValue());
        }
        if (failure != null) {
            props.setProperty("problem", failure.toString());
            StringWriter sw = new StringWriter();
            failure.printStackTrace(new PrintWriter(sw));
            props.setProperty("trace", sw.toString());
        }
        try (var writer = Files.newBufferedWriter(Path.of("qa-report-" + phase + ".properties"))) {
            props.store(writer, "Advera NeoForge QA report (" + phase + ")");
        }

        JsonObject json = new JsonObject();
        json.addProperty("phase", phase);
        json.addProperty("pid", pid);
        json.addProperty("ticks", ticks);
        json.addProperty("status", failure == null ? "passed" : "failed");
        json.addProperty("passedCount", passedChecks.size());
        JsonObject metaObj = new JsonObject();
        metadata.forEach(metaObj::addProperty);
        json.add("metadata", metaObj);
        JsonArray checksArr = new JsonArray();
        for (Map.Entry<String, String> e : passedChecks.entrySet()) {
            JsonObject row = new JsonObject();
            row.addProperty("name", e.getKey());
            row.addProperty("status", "passed");
            row.addProperty("detail", e.getValue());
            checksArr.add(row);
        }
        json.add("checks", checksArr);
        if (failure != null) {
            json.addProperty("problem", failure.toString());
        }
        Files.writeString(
                Path.of("qa-report-" + phase + ".json"),
                new GsonBuilder().setPrettyPrinting().create().toJson(json) + "\n");
    }

    public static Block block(String qualifiedId) {
        return BuiltInRegistries.BLOCK.stream()
                .filter(b -> BuiltInRegistries.BLOCK.getKey(b).toString().equals(qualifiedId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing registered block: " + qualifiedId));
    }

    public static Item item(String qualifiedId) {
        return BuiltInRegistries.ITEM.stream()
                .filter(i -> BuiltInRegistries.ITEM.getKey(i).toString().equals(qualifiedId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing registered item: " + qualifiedId));
    }

    public static Fluid fluid(String qualifiedId) {
        return BuiltInRegistries.FLUID.stream()
                .filter(f -> BuiltInRegistries.FLUID.getKey(f).toString().equals(qualifiedId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing registered fluid: " + qualifiedId));
    }

    public static boolean hasBlock(String qualifiedId) {
        return BuiltInRegistries.BLOCK.stream()
                .anyMatch(b -> BuiltInRegistries.BLOCK.getKey(b).toString().equals(qualifiedId));
    }

    public static boolean hasItem(String qualifiedId) {
        return BuiltInRegistries.ITEM.stream()
                .anyMatch(i -> BuiltInRegistries.ITEM.getKey(i).toString().equals(qualifiedId));
    }

    public static boolean hasFluid(String qualifiedId) {
        return BuiltInRegistries.FLUID.stream()
                .anyMatch(f -> BuiltInRegistries.FLUID.getKey(f).toString().equals(qualifiedId));
    }

    public static boolean hasBlockEntity(String qualifiedId) {
        return BuiltInRegistries.BLOCK_ENTITY_TYPE.stream()
                .anyMatch(
                        t ->
                                BuiltInRegistries.BLOCK_ENTITY_TYPE
                                        .getKey(t)
                                        .toString()
                                        .equals(qualifiedId));
    }

    public static boolean hasEntity(String qualifiedId) {
        return BuiltInRegistries.ENTITY_TYPE.stream()
                .anyMatch(
                        t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString().equals(qualifiedId));
    }

    public static boolean hasMenu(String qualifiedId) {
        return BuiltInRegistries.MENU.stream()
                .anyMatch(t -> BuiltInRegistries.MENU.getKey(t).toString().equals(qualifiedId));
    }

    public static void setChunkRangeForced(
            ServerLevel level, int minCx, int maxCx, int minCz, int maxCz, boolean forced) {
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                level.setChunkForced(cx, cz, forced);
                if (forced) {
                    level.getChunk(cx, cz);
                }
            }
        }
    }

    /** Places a block at {@code pos} with solid stone floor below and optional facing direction. */
    public static void placeBlock(
            ServerLevel level, BlockPos pos, String qualifiedBlockId, Direction facing) {
        BlockPos floor = pos.below();
        if (level.getBlockState(floor).isAir()) {
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        }
        BlockState state = block(qualifiedBlockId).defaultBlockState();
        if (facing != null) {
            if (state.hasProperty(BlockStateProperties.FACING)) {
                state = state.setValue(BlockStateProperties.FACING, facing);
            } else if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    && facing.getAxis().isHorizontal()) {
                state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
            }
        }
        level.setBlockAndUpdate(pos, state);
    }

    public static void placeBlock(ServerLevel level, BlockPos pos, String qualifiedBlockId) {
        placeBlock(level, pos, qualifiedBlockId, null);
    }
}
