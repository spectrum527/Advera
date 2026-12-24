package com.advera.avera.common.gear;

import java.util.ArrayList;
import java.util.List;

/** Geometry in sixteenths of a block, with the emitter facing up the local Y axis. */
public final class SaberMesh {
    private static final float EMITTER = -2.25f;
    private static final float TIP = 12.7f;
    private static final float CORE = 0.48f;
    private static final int WHITE = 0xffffffff;
    private static final int CAP_STEPS = 16;
    private static final float[] RADII = {0, CORE, 0.55f, 0.68f, 0.86f, 1.18f, 1.65f, 2.35f};
    private static final int[] COLORS = {
        WHITE, WHITE, 0xffc0efff, 0xfa43afff, 0xd31a78ff, 0x82104aff, 0x370c46ff, 0x00083dff
    };

    private static final Vertex[] HANDLE = handle();
    private static final Vertex[] BLADE = blade();

    private SaberMesh() {}

    /** One vertex of a quad, with an ARGB color and a unit normal. */
    @FunctionalInterface
    public interface Sink {
        void vertex(float x, float y, float z, int color, float nx, float ny, float nz);
    }

    private record Vertex(float x, float y, float z, int color, float nx, float ny, float nz) {
        void submit(Sink out) {
            out.vertex(x, y, z, color, nx, ny, nz);
        }
    }

    /** Draw the metal parts with ambient lighting regardless of battery state. */
    public static void hilt(Sink out) {
        for (var vertex : HANDLE) vertex.submit(out);
    }

    /** The solid light source writes depth so late accessory layers cannot cover the blade. */
    public static void core(Sink out) {
        for (var vertex : BLADE) vertex.submit(out);
    }

    /** Draw the translucent rim facing the eye in local coordinates. */
    public static void halo(Sink out, float eyeX, float eyeY, float eyeZ) {
        float distance = (float) Math.hypot(eyeX, eyeZ);
        float x = distance < 1e-5f ? 1 : eyeX / distance;
        float z = distance < 1e-5f ? 0 : eyeZ / distance;
        // Sideways is perpendicular to both the eye ray and the blade. The two half-discs
        // turn towards the eye independently so the tip stays round under perspective.
        for (int i = 1; i < RADII.length; i++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                float sx = sign * z, sz = -sign * x;
                float a = sign > 0 ? TIP : EMITTER, b = sign > 0 ? EMITTER : TIP;
                glow(out, a, sx, 0, sz, i - 1);
                glow(out, b, sx, 0, sz, i - 1);
                glow(out, b, sx, 0, sz, i);
                glow(out, a, sx, 0, sz, i);
            }
        }
        cap(out, TIP, 1, x, z, distance, eyeY - TIP);
        cap(out, EMITTER, -1, x, z, distance, eyeY - EMITTER);
    }

    private static void cap(
            Sink out, float y, int sign, float x, float z, float distance, float height) {
        float length = Math.max(1e-5f, (float) Math.hypot(distance, height));
        float along = sign * distance / length, across = -sign * height / length;
        float ax = -sign * z, ay = 0, az = sign * x;
        for (int j = 1; j <= CAP_STEPS; j++) {
            double angle = Math.PI * j / CAP_STEPS;
            float c = -sign * (float) Math.cos(angle), s = (float) Math.sin(angle);
            float bx = z * c + x * across * s, by = along * s, bz = -x * c + z * across * s;
            for (int i = 1; i < RADII.length; i++) {
                glow(out, y, ax, ay, az, i - 1);
                glow(out, y, bx, by, bz, i - 1);
                glow(out, y, bx, by, bz, i);
                glow(out, y, ax, ay, az, i);
            }
            ax = bx;
            ay = by;
            az = bz;
        }
    }

    private static void glow(Sink out, float y, float dx, float dy, float dz, int i) {
        float r = RADII[i];
        out.vertex(r * dx, y + r * dy, r * dz, COLORS[i], 0, 1, 0);
    }

    private static Vertex[] handle() {
        var parts = new ArrayList<Vertex>();
        int steel = 0xffaebdc9,
                dark = 0xff303643,
                silver = 0xffeaf5ff,
                copper = 0xffec7541,
                black = 0xff171923;
        // Pommel, knurled grip, copper contacts and a flared metal emitter.
        band(parts, 12, -10, 0, -10, 0.95f, dark);
        band(parts, 12, -10, 0.95f, -9.8f, 1.12f, steel);
        band(parts, 12, -9.8f, 1.12f, -9.38f, 1.12f, silver);
        band(parts, 12, -9.38f, 1.12f, -9.26f, 0.98f, dark);
        band(parts, 12, -9.26f, 0.98f, -8.96f, 0.98f, copper);
        for (int i = 0; i < 5; i++) {
            float y = -8.96f + i * 0.6f;
            band(parts, 12, y, 0.98f, y + 0.12f, 1.055f, dark);
            band(parts, 12, y + 0.12f, 1.055f, y + 0.5f, 1.055f, black);
            band(parts, 12, y + 0.5f, 1.055f, y + 0.6f, 0.98f, dark);
        }
        band(parts, 12, -5.96f, 0.98f, -5.78f, 1.08f, steel);
        band(parts, 12, -5.78f, 1.08f, -5.54f, 1.08f, copper);
        band(parts, 12, -5.54f, 1.08f, -4.18f, 1.08f, dark);
        band(parts, 12, -4.18f, 1.08f, -4, 1.16f, silver);
        band(parts, 12, -4, 1.16f, -3.66f, 1.16f, steel);
        band(parts, 12, -3.66f, 1.16f, -3.5f, 0.86f, dark);
        band(parts, 12, -3.5f, 0.86f, -3.18f, 0.86f, black);
        band(parts, 12, -3.18f, 0.86f, -3, 1.18f, copper);
        band(parts, 12, -3, 1.18f, -2.53f, 1.18f, silver);
        band(parts, 12, -2.53f, 1.18f, EMITTER, 1.0f, steel);
        band(parts, 12, EMITTER, 1.0f, EMITTER, 0, dark);
        return parts.toArray(Vertex[]::new);
    }

    private static Vertex[] blade() {
        var parts = new ArrayList<Vertex>();
        band(parts, 24, EMITTER, CORE, TIP, CORE, WHITE);
        float y = TIP, r = CORE;
        for (int i = 1; i <= 5; i++) {
            double angle = Math.PI * i / 10;
            float nextY = TIP + CORE * (float) Math.sin(angle),
                    nextR = CORE * (float) Math.cos(angle);
            band(parts, 24, y, r, nextY, nextR, WHITE);
            y = nextY;
            r = nextR;
        }
        return parts.toArray(Vertex[]::new);
    }

    // Revolve two adjacent profile points. A constant-height section closes a cap.
    private static void band(
            List<Vertex> parts, int sides, float y, float r, float top, float radius, int color) {
        float length = (float) Math.hypot(top - y, r - radius);
        float ny = (r - radius) / length, h = (top - y) / length;
        for (int j = 0; j < sides; j++) {
            double a = 2 * Math.PI * j / sides, b = 2 * Math.PI * (j + 1) / sides;
            float x0 = (float) Math.cos(a), z0 = (float) Math.sin(a);
            float x1 = (float) Math.cos(b), z1 = (float) Math.sin(b);
            float nx = h * (float) Math.cos((a + b) / 2), nz = h * (float) Math.sin((a + b) / 2);
            parts.add(new Vertex(x0 * r, y, z0 * r, color, nx, ny, nz));
            parts.add(new Vertex(x0 * radius, top, z0 * radius, color, nx, ny, nz));
            parts.add(new Vertex(x1 * radius, top, z1 * radius, color, nx, ny, nz));
            parts.add(new Vertex(x1 * r, y, z1 * r, color, nx, ny, nz));
        }
    }
}
