package com.moonpark.game;

import java.util.List;

/** Tiny 2.5D collision helpers: circles vs. boxes on the XZ plane, sight lines. */
public final class Physics {
    private Physics() {}

    /** Pushes a circle (pos[0]=x, pos[1]=z) out of all solid boxes. */
    public static void collide(float[] pos, float radius, List<Box> boxes, boolean gateOpen) {
        for (int iter = 0; iter < 3; iter++) {
            boolean moved = false;
            for (int i = 0, n = boxes.size(); i < n; i++) {
                Box b = boxes.get(i);
                if (!b.solidFor(gateOpen)) continue;
                float x = pos[0], z = pos[1];
                if (x < b.x0 - radius || x > b.x1 + radius || z < b.z0 - radius || z > b.z1 + radius) continue;
                float cx = clamp(x, b.x0, b.x1), cz = clamp(z, b.z0, b.z1);
                float dx = x - cx, dz = z - cz;
                float d2 = dx * dx + dz * dz;
                if (d2 >= radius * radius) continue;
                if (d2 > 1e-8f) {
                    float d = (float) Math.sqrt(d2);
                    float push = radius - d;
                    pos[0] += dx / d * push;
                    pos[1] += dz / d * push;
                } else {
                    // center inside the box: leave by the nearest side
                    float l = x - b.x0, r = b.x1 - x, t = z - b.z0, bo = b.z1 - z;
                    float m = Math.min(Math.min(l, r), Math.min(t, bo));
                    if (m == l) pos[0] = b.x0 - radius;
                    else if (m == r) pos[0] = b.x1 + radius;
                    else if (m == t) pos[1] = b.z0 - radius;
                    else pos[1] = b.z1 + radius;
                }
                moved = true;
            }
            if (!moved) break;
        }
        pos[0] = clamp(pos[0], ParkLevel.MIN_X + 1, ParkLevel.MAX_X - 1);
        pos[1] = clamp(pos[1], ParkLevel.MIN_Z + 1, ParkLevel.MAX_Z - 1);
    }

    /** True if nothing tall stands between the two points (XZ plane). */
    public static boolean lineOfSight(float ax, float az, float bx, float bz, List<Box> boxes) {
        float dx = bx - ax, dz = bz - az;
        for (int i = 0, n = boxes.size(); i < n; i++) {
            Box b = boxes.get(i);
            if (!b.blocksSight) continue;
            if (segmentHitsRect(ax, az, dx, dz, b.x0, b.z0, b.x1, b.z1)) return false;
        }
        return true;
    }

    /** Distance along the ray (0..maxDist) to the first box hit in 3D, or maxDist. Used for the camera. */
    public static float rayDistance(float ox, float oy, float oz, float dx, float dy, float dz, float maxDist, List<Box> boxes, boolean gateOpen) {
        float best = maxDist;
        for (int i = 0, n = boxes.size(); i < n; i++) {
            Box b = boxes.get(i);
            if (b.gate && gateOpen) continue;
            float t = rayBox(ox, oy, oz, dx, dy, dz, b.x0 - 0.15f, b.y0, b.z0 - 0.15f, b.x1 + 0.15f, b.y1 + 0.15f, b.z1 + 0.15f);
            if (t >= 0 && t < best) best = t;
        }
        // ground plane
        if (dy < 0) {
            float t = (0.15f - oy) / dy;
            if (t >= 0 && t < best) best = t;
        }
        return best;
    }

    private static float rayBox(float ox, float oy, float oz, float dx, float dy, float dz,
                                float x0, float y0, float z0, float x1, float y1, float z1) {
        float tmin = 0, tmax = Float.MAX_VALUE;
        float[] o = {ox, oy, oz}, d = {dx, dy, dz}, lo = {x0, y0, z0}, hi = {x1, y1, z1};
        for (int a = 0; a < 3; a++) {
            if (Math.abs(d[a]) < 1e-6f) {
                if (o[a] < lo[a] || o[a] > hi[a]) return -1;
            } else {
                float t1 = (lo[a] - o[a]) / d[a], t2 = (hi[a] - o[a]) / d[a];
                if (t1 > t2) { float s = t1; t1 = t2; t2 = s; }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) return -1;
            }
        }
        return tmin;
    }

    static boolean segmentHitsRect(float ax, float az, float dx, float dz, float x0, float z0, float x1, float z1) {
        float t0 = 0, t1 = 1;
        if (Math.abs(dx) < 1e-6f) {
            if (ax < x0 || ax > x1) return false;
        } else {
            float ta = (x0 - ax) / dx, tb = (x1 - ax) / dx;
            if (ta > tb) { float s = ta; ta = tb; tb = s; }
            t0 = Math.max(t0, ta); t1 = Math.min(t1, tb);
            if (t0 > t1) return false;
        }
        if (Math.abs(dz) < 1e-6f) {
            if (az < z0 || az > z1) return false;
        } else {
            float ta = (z0 - az) / dz, tb = (z1 - az) / dz;
            if (ta > tb) { float s = ta; ta = tb; tb = s; }
            t0 = Math.max(t0, ta); t1 = Math.min(t1, tb);
            if (t0 > t1) return false;
        }
        return true;
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
