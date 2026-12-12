package com.moonpark.mesh;

import java.util.ArrayDeque;

/** Helpers for emitting textured boxes and quads into a {@link VertexSink}, with a transform stack. */
public final class MeshBuilder {
    public final VertexSink sink;
    public final Mat4 m = new Mat4();
    private final ArrayDeque<Mat4> stack = new ArrayDeque<>();
    private int quads;

    /** Current vertex tint (ARGB) and emissive level. */
    public int color = 0xFFFFFFFF;
    public int emissive = 0;
    /** Darkening applied to the lower edge of side faces: fake ambient occlusion / gouraud look. */
    public float bottomShade = 1f;

    public MeshBuilder(VertexSink sink) {
        this.sink = sink;
    }

    public int quadCount() { return quads; }

    public MeshBuilder push() { stack.push(new Mat4(m)); return this; }
    public MeshBuilder pop() { m.set(stack.pop()); return this; }

    public MeshBuilder reset() {
        stack.clear(); m.identity(); color = 0xFFFFFFFF; emissive = 0; bottomShade = 1f;
        return this;
    }

    public static int rgb(float r, float g, float b) {
        return 0xFF000000 | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    public static int argb(float a, float r, float g, float b) {
        return (clamp255(a) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    private static int clamp255(float f) {
        return Math.max(0, Math.min(255, Math.round(f * 255)));
    }

    private static int shade(int c, float k) {
        if (k >= 0.999f) return c;
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return (a << 24) | ((int) (r * k) << 16) | ((int) (g * k) << 8) | (int) (b * k);
    }

    /**
     * Quad in local space. Corners: p0 bottom-left, p1 bottom-right, p2 top-right, p3 top-left (seen from the front).
     * (tu0,tv0)-(tu1,tv1) is the tile-local UV rect, tv0 being the top of the image.
     */
    public void quad(float x0, float y0, float z0, float x1, float y1, float z1,
                     float x2, float y2, float z2, float x3, float y3, float z3,
                     int tile, float tu0, float tv0, float tu1, float tv1, boolean shadeBottom) {
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0;
        float bx = x3 - x0, by = y3 - y0, bz = z3 - z0;
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float wx = m.nx(nx, ny, nz), wy = m.ny(nx, ny, nz), wz = m.nz(nx, ny, nz);
        float l = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
        if (l > 1e-8f) { wx /= l; wy /= l; wz /= l; }
        int cb = shadeBottom ? shade(color, bottomShade) : color;
        float ua = Atlas.u(tile, tu0), ub = Atlas.u(tile, tu1), va = Atlas.v(tile, tv0), vb = Atlas.v(tile, tv1);
        emit(x0, y0, z0, cb, ua, vb, wx, wy, wz);
        emit(x1, y1, z1, cb, ub, vb, wx, wy, wz);
        emit(x2, y2, z2, color, ub, va, wx, wy, wz);
        emit(x3, y3, z3, color, ua, va, wx, wy, wz);
        quads++;
    }

    private void emit(float x, float y, float z, int c, float u, float v, float nx, float ny, float nz) {
        sink.vertex(m.tx(x, y, z), m.ty(x, y, z), m.tz(x, y, z), c, u, v, emissive, nx, ny, nz);
    }

    // face ids
    public static final int TOP = 0, BOTTOM = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;

    /** Box with one tile per face, each face stretched over its whole tile. tiles: top,bottom,north,south,west,east (-1 = skip face). */
    public void box(float x0, float y0, float z0, float x1, float y1, float z1, int... tiles) {
        int[] t = expand(tiles);
        if (t[TOP] >= 0) quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, t[TOP], 0, 0, 1, 1, false);
        if (t[BOTTOM] >= 0) quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, t[BOTTOM], 0, 0, 1, 1, false);
        if (t[NORTH] >= 0) quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, t[NORTH], 0, 0, 1, 1, true);
        if (t[SOUTH] >= 0) quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, t[SOUTH], 0, 0, 1, 1, true);
        if (t[WEST] >= 0) quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, t[WEST], 0, 0, 1, 1, true);
        if (t[EAST] >= 0) quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, t[EAST], 0, 0, 1, 1, true);
    }

    /** Centered box helper: center (cx,cy bottom,cz), half sizes. */
    public void cbox(float cx, float y0, float cz, float hx, float h, float hz, int... tiles) {
        box(cx - hx, y0, cz - hz, cx + hx, y0 + h, cz + hz, tiles);
    }

    private static int[] expand(int[] tiles) {
        if (tiles.length == 6) return tiles;
        if (tiles.length == 1) return new int[]{tiles[0], tiles[0], tiles[0], tiles[0], tiles[0], tiles[0]};
        if (tiles.length == 2) return new int[]{tiles[0], tiles[0], tiles[1], tiles[1], tiles[1], tiles[1]};
        if (tiles.length == 3) return new int[]{tiles[0], tiles[2], tiles[1], tiles[1], tiles[1], tiles[1]};
        throw new IllegalArgumentException("tiles: 1, 2 (top/bottom, sides), 3 (top, sides, bottom) or 6");
    }

    /**
     * Box whose faces repeat a tile every {@code scale} meters (subdivided, so the PS1 affine wobble stays tame).
     * skip: bitmask of faces to omit (1 << TOP etc.).
     */
    public void boxWorld(float x0, float y0, float z0, float x1, float y1, float z1, int tileTop, int tileSide, float scale, int skip) {
        if ((skip & (1 << TOP)) == 0) gridQuad(TOP, x0, y1, z0, x1, y1, z1, tileTop, scale);
        if ((skip & (1 << BOTTOM)) == 0) gridQuad(BOTTOM, x0, y0, z0, x1, y0, z1, tileTop, scale);
        if ((skip & (1 << NORTH)) == 0) gridQuad(NORTH, x0, y0, z0, x1, y1, z0, tileSide, scale);
        if ((skip & (1 << SOUTH)) == 0) gridQuad(SOUTH, x0, y0, z1, x1, y1, z1, tileSide, scale);
        if ((skip & (1 << WEST)) == 0) gridQuad(WEST, x0, y0, z0, x0, y1, z1, tileSide, scale);
        if ((skip & (1 << EAST)) == 0) gridQuad(EAST, x1, y0, z0, x1, y1, z1, tileSide, scale);
    }

    /** One face of an AABB, split into cells of {@code scale} meters, each mapping (part of) one tile. */
    public void gridQuad(int face, float x0, float y0, float z0, float x1, float y1, float z1, int tile, float scale) {
        // a = horizontal axis along the face, b = vertical (or z for top/bottom)
        float aLen, bLen;
        switch (face) {
            case TOP, BOTTOM -> { aLen = x1 - x0; bLen = z1 - z0; }
            case NORTH, SOUTH -> { aLen = x1 - x0; bLen = y1 - y0; }
            default -> { aLen = z1 - z0; bLen = y1 - y0; }
        }
        int na = Math.max(1, (int) Math.ceil(aLen / scale - 1e-3f));
        int nb = Math.max(1, (int) Math.ceil(bLen / scale - 1e-3f));
        float baseShade = bottomShade;
        for (int j = 0; j < nb; j++) {
            float b0 = j * scale, b1 = Math.min(bLen, (j + 1) * scale);
            for (int i = 0; i < na; i++) {
                float a0 = i * scale, a1 = Math.min(aLen, (i + 1) * scale);
                float tu1 = (a1 - a0) / scale, tvTop = 1 - (b1 - b0) / scale;
                switch (face) {
                    case TOP -> quad(x0 + a0, y1, z1 - b0, x0 + a1, y1, z1 - b0, x0 + a1, y1, z1 - b1, x0 + a0, y1, z1 - b1, tile, 0, tvTop, tu1, 1, false);
                    case BOTTOM -> quad(x0 + a0, y0, z0 + b0, x0 + a1, y0, z0 + b0, x0 + a1, y0, z0 + b1, x0 + a0, y0, z0 + b1, tile, 0, tvTop, tu1, 1, false);
                    case SOUTH -> {
                        bottomShade = j == 0 ? baseShade : 1f;
                        quad(x0 + a0, y0 + b0, z1, x0 + a1, y0 + b0, z1, x0 + a1, y0 + b1, z1, x0 + a0, y0 + b1, z1, tile, 0, tvTop, tu1, 1, true);
                    }
                    case NORTH -> {
                        bottomShade = j == 0 ? baseShade : 1f;
                        quad(x1 - a0, y0 + b0, z0, x1 - a1, y0 + b0, z0, x1 - a1, y0 + b1, z0, x1 - a0, y0 + b1, z0, tile, 0, tvTop, tu1, 1, true);
                    }
                    case WEST -> {
                        bottomShade = j == 0 ? baseShade : 1f;
                        quad(x0, y0 + b0, z0 + a0, x0, y0 + b0, z0 + a1, x0, y0 + b1, z0 + a1, x0, y0 + b1, z0 + a0, tile, 0, tvTop, tu1, 1, true);
                    }
                    default -> {
                        bottomShade = j == 0 ? baseShade : 1f;
                        quad(x1, y0 + b0, z1 - a0, x1, y0 + b0, z1 - a1, x1, y0 + b1, z1 - a1, x1, y0 + b1, z1 - a0, tile, 0, tvTop, tu1, 1, true);
                    }
                }
            }
        }
        bottomShade = baseShade;
    }

    /** Camera-facing quad (billboard) centered at world position; rx/ry.. are the camera right/up vectors. */
    public void billboard(float cx, float cy, float cz, float size, float rx, float ry, float rz, float ux, float uy, float uz, int tile) {
        float h = size * 0.5f;
        quad(cx - rx * h - ux * h, cy - ry * h - uy * h, cz - rz * h - uz * h,
                cx + rx * h - ux * h, cy + ry * h - uy * h, cz + rz * h - uz * h,
                cx + rx * h + ux * h, cy + ry * h + uy * h, cz + rz * h + uz * h,
                cx - rx * h + ux * h, cy - ry * h + uy * h, cz - rz * h + uz * h,
                tile, 0, 0, 1, 1, false);
    }
}
