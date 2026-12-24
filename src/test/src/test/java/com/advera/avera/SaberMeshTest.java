package com.advera.avera;

import static org.junit.jupiter.api.Assertions.*;

import com.advera.avera.common.gear.SaberMesh;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class SaberMeshTest {
    private record Point(float x, float y, float z, int color) {}

    private static class Mesh extends ArrayList<Point> implements SaberMesh.Sink {
        @Override
        public void vertex(float x, float y, float z, int color, float nx, float ny, float nz) {
            assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z));
            assertEquals(1.0, nx * nx + ny * ny + nz * nz, 1e-5);
            add(new Point(x, y, z, color));
        }
    }

    @Test
    void opaqueCoreMeetsTheEmitterAndEndsInARoundedTip() {
        var hilt = new Mesh();
        var blade = new Mesh();
        SaberMesh.hilt(hilt);
        SaberMesh.core(blade);
        assertEquals(0, hilt.size() % 4);
        assertEquals(0, blade.size() % 4);
        assertTrue(blade.stream().allMatch(v -> v.color == 0xffffffff));
        var start = blade.stream().mapToDouble(Point::y).min().orElseThrow();
        assertEquals(hilt.stream().mapToDouble(Point::y).max().orElseThrow(), start);
        var tip = blade.stream().mapToDouble(Point::y).max().orElseThrow();
        assertTrue(tip - start > 14);
        assertTrue(
                blade.stream().filter(v -> v.y == tip).allMatch(v -> Math.hypot(v.x, v.z) < 1e-5));
        assertTrue(blade.stream().filter(v -> v.y == start).map(Point::z).distinct().count() >= 10);
    }

    @Test
    void haloHasWhiteCenterBlueFalloffAndTransparentEdgeEvenWhenViewedEndOn() {
        for (float x : new float[] {-6, 0, 6})
            for (float z : new float[] {0, 12}) {
                var glow = new Mesh();
                SaberMesh.halo(glow, x, 30, z);
                assertEquals(0, glow.size() % 4);
                assertTrue(glow.stream().anyMatch(v -> v.color == 0xffffffff));
                assertTrue(glow.stream().anyMatch(v -> (v.color >>> 24) == 0));
                assertTrue(
                        glow.stream()
                                .anyMatch(
                                        v -> {
                                            int a = v.color >>> 24;
                                            return a > 0
                                                    && a < 255
                                                    && (v.color & 255) > (v.color >> 8 & 255)
                                                    && (v.color >> 8 & 255) > (v.color >> 16 & 255);
                                        }));
            }
    }
}
