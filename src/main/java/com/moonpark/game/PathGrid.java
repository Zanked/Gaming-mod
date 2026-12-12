package com.moonpark.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 0.5 m navigation grid + A* used by the mascot. */
public final class PathGrid {
    public static final float CELL = 0.5f;
    public final int w, h;
    private final boolean[] blocked;
    private final boolean[] gateCell;

    // scratch buffers (single-threaded use per grid instance)
    private final float[] g;
    private final float[] f;
    private final int[] parent;
    private final int[] heap;
    private final int[] heapPos;
    private final byte[] state;
    private int heapSize;

    public PathGrid(ParkLevel level, float radius) {
        w = (int) Math.ceil((ParkLevel.MAX_X - ParkLevel.MIN_X) / CELL);
        h = (int) Math.ceil((ParkLevel.MAX_Z - ParkLevel.MIN_Z) / CELL);
        blocked = new boolean[w * h];
        gateCell = new boolean[w * h];
        for (int cz = 0; cz < h; cz++) {
            for (int cx = 0; cx < w; cx++) {
                float x = ParkLevel.MIN_X + (cx + 0.5f) * CELL, z = ParkLevel.MIN_Z + (cz + 0.5f) * CELL;
                int i = cz * w + cx;
                if (cx == 0 || cz == 0 || cx == w - 1 || cz == h - 1) { blocked[i] = true; continue; }
                for (Box b : level.boxes) {
                    if (b.y0 >= 1.6f) continue;
                    float px = Physics.clamp(x, b.x0, b.x1), pz = Physics.clamp(z, b.z0, b.z1);
                    float dx = x - px, dz = z - pz;
                    if (dx * dx + dz * dz < radius * radius) {
                        if (b.gate) gateCell[i] = true; else blocked[i] = true;
                    }
                }
            }
        }
        int n = w * h;
        g = new float[n]; f = new float[n]; parent = new int[n];
        heap = new int[n]; heapPos = new int[n]; state = new byte[n];
    }

    public int cellX(float x) { return (int) Math.floor((x - ParkLevel.MIN_X) / CELL); }
    public int cellZ(float z) { return (int) Math.floor((z - ParkLevel.MIN_Z) / CELL); }
    public float centerX(int cx) { return ParkLevel.MIN_X + (cx + 0.5f) * CELL; }
    public float centerZ(int cz) { return ParkLevel.MIN_Z + (cz + 0.5f) * CELL; }

    public boolean free(int cx, int cz, boolean gateOpen) {
        if (cx < 0 || cz < 0 || cx >= w || cz >= h) return false;
        int i = cz * w + cx;
        return !blocked[i] && (gateOpen || !gateCell[i]);
    }

    public boolean freeAt(float x, float z, boolean gateOpen) {
        return free(cellX(x), cellZ(z), gateOpen);
    }

    /** Walkable straight line (sampled). */
    public boolean walkable(float ax, float az, float bx, float bz, boolean gateOpen) {
        float dx = bx - ax, dz = bz - az;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        int steps = Math.max(1, (int) (len / (CELL * 0.5f)));
        for (int s = 0; s <= steps; s++) {
            float t = s / (float) steps;
            if (!freeAt(ax + dx * t, az + dz * t, gateOpen)) return false;
        }
        return true;
    }

    /** Nearest free cell to (x,z) as {cx, cz}, or null. */
    private int[] nearestFree(float x, float z, boolean gateOpen) {
        int cx = cellX(x), cz = cellZ(z);
        if (free(cx, cz, gateOpen)) return new int[]{cx, cz};
        for (int r = 1; r < 8; r++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    if (free(cx + dx, cz + dz, gateOpen)) return new int[]{cx + dx, cz + dz};
                }
            }
        }
        return null;
    }

    /**
     * A* from (sx,sz) to (tx,tz). Returns a list of waypoints {x,z} (excluding the start),
     * smoothed with straight walkable shortcuts, or null if unreachable.
     */
    public List<float[]> find(float sx, float sz, float tx, float tz, boolean gateOpen, int maxExpand) {
        int[] s = nearestFree(sx, sz, gateOpen), t = nearestFree(tx, tz, gateOpen);
        if (s == null || t == null) return null;
        int start = s[1] * w + s[0], goal = t[1] * w + t[0];
        Arrays.fill(state, (byte) 0);
        heapSize = 0;
        g[start] = 0;
        f[start] = heuristic(start, goal);
        parent[start] = -1;
        push(start);
        state[start] = 1;
        int expanded = 0;
        int[] ox = {1, -1, 0, 0, 1, 1, -1, -1};
        int[] oz = {0, 0, 1, -1, 1, -1, 1, -1};
        boolean found = false;
        while (heapSize > 0) {
            int cur = pop();
            state[cur] = 2;
            if (cur == goal) { found = true; break; }
            if (++expanded > maxExpand) break;
            int cx = cur % w, cz = cur / w;
            for (int k = 0; k < 8; k++) {
                int nx = cx + ox[k], nz = cz + oz[k];
                if (!free(nx, nz, gateOpen)) continue;
                if (k >= 4 && (!free(cx + ox[k], cz, gateOpen) || !free(cx, cz + oz[k], gateOpen))) continue;
                int ni = nz * w + nx;
                if (state[ni] == 2) continue;
                float ng = g[cur] + (k >= 4 ? 1.4142f : 1f);
                if (state[ni] == 0) {
                    g[ni] = ng; f[ni] = ng + heuristic(ni, goal); parent[ni] = cur; state[ni] = 1; push(ni);
                } else if (ng < g[ni]) {
                    g[ni] = ng; f[ni] = ng + heuristic(ni, goal); parent[ni] = cur; siftUp(heapPos[ni]);
                }
            }
        }
        if (!found) return null;
        List<float[]> raw = new ArrayList<>();
        for (int c = goal; c != -1 && c != start; c = parent[c]) raw.add(0, new float[]{centerX(c % w), centerZ(c / w)});
        raw.add(new float[]{tx, tz});
        // string pulling
        List<float[]> out = new ArrayList<>();
        float cx = sx, cz = sz;
        int i = 0;
        while (i < raw.size()) {
            int j = Math.min(raw.size() - 1, i + 24);
            while (j > i && !walkable(cx, cz, raw.get(j)[0], raw.get(j)[1], gateOpen)) j--;
            float[] p = raw.get(j);
            out.add(p);
            cx = p[0]; cz = p[1];
            i = j + 1;
        }
        return out;
    }

    private float heuristic(int a, int b) {
        int dx = Math.abs(a % w - b % w), dz = Math.abs(a / w - b / w);
        return (dx + dz) + (1.4142f - 2f) * Math.min(dx, dz);
    }

    private void push(int n) {
        heap[heapSize] = n; heapPos[n] = heapSize; heapSize++;
        siftUp(heapSize - 1);
    }

    private int pop() {
        int top = heap[0];
        heapSize--;
        if (heapSize > 0) {
            heap[0] = heap[heapSize]; heapPos[heap[0]] = 0;
            siftDown(0);
        }
        return top;
    }

    private void siftUp(int i) {
        while (i > 0) {
            int p = (i - 1) >> 1;
            if (f[heap[p]] <= f[heap[i]]) break;
            swap(i, p); i = p;
        }
    }

    private void siftDown(int i) {
        while (true) {
            int l = i * 2 + 1, r = l + 1, m = i;
            if (l < heapSize && f[heap[l]] < f[heap[m]]) m = l;
            if (r < heapSize && f[heap[r]] < f[heap[m]]) m = r;
            if (m == i) return;
            swap(i, m); i = m;
        }
    }

    private void swap(int a, int b) {
        int t = heap[a]; heap[a] = heap[b]; heap[b] = t;
        heapPos[heap[a]] = a; heapPos[heap[b]] = b;
    }
}
