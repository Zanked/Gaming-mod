package com.moonpark.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Hand-authored layout of "Лунный парк". Pure data: colliders, props for the renderer,
 * lamps, pickup spots and spawns. Shared by the server simulation and the client renderer.
 * Coordinates are meters; +Z points south toward the main gate.
 */
public final class ParkLevel {
    private static ParkLevel instance;

    public static synchronized ParkLevel get() {
        if (instance == null) instance = new ParkLevel();
        return instance;
    }

    public enum PropType {
        TREE, OUTER_TREE, LAMP, BENCH, TRASH, BUSH, CAFE, SHED, GENERATOR, TICKET, ARCH, STALL,
        FOUNTAIN, SWINGS, SLIDE, SEESAW, HEDGE, WALL, FERRIS_BASE, FENCE, SIGNPOST
    }

    public static final class Prop {
        public final PropType type;
        public final float x, z, rot, a, b, c;
        public final int variant;

        Prop(PropType type, float x, float z, float rot, float a, float b, float c, int variant) {
            this.type = type; this.x = x; this.z = z; this.rot = rot;
            this.a = a; this.b = b; this.c = c; this.variant = variant;
        }
    }

    public static final class Lamp {
        public final float x, y, z, r, g, b, radius;
        /** 0 = always on (emergency light); k = switches on after k "power steps". */
        public final int group;
        /** Index of the LAMP prop drawing this light, or -1. */
        public final int propIndex;

        Lamp(float x, float y, float z, float r, float g, float b, float radius, int group, int propIndex) {
            this.x = x; this.y = y; this.z = z; this.r = r; this.g = g; this.b = b;
            this.radius = radius; this.group = group; this.propIndex = propIndex;
        }
    }

    public static final int G_GRASS = 0, G_PAVING = 1, G_ASPHALT = 2, G_SAND = 3, G_DIRT = 4;

    public static final class Ground {
        public final float x0, z0, x1, z1;
        public final int kind;

        Ground(float x0, float z0, float x1, float z1, int kind) {
            this.x0 = x0; this.z0 = z0; this.x1 = x1; this.z1 = z1; this.kind = kind;
        }
    }

    // World extents used by the path grid (includes the road outside the gate).
    public static final float MIN_X = -40, MAX_X = 40, MIN_Z = -40, MAX_Z = 52;

    public static final float CAROUSEL_X = 20, CAROUSEL_Z = 8, CAROUSEL_R = 5f;
    public static final float FERRIS_X = 8, FERRIS_Z = -27, FERRIS_HUB_Y = 12.2f, FERRIS_R = 10f;
    public static final float GEN_X = -24, GEN_Z = -26.6f, GEN_RADIUS = 2.7f;
    public static final float GATE_Z = 33.5f, EXIT_Z = 37f;
    public static final int POWER_STEPS = 5;

    public final List<Box> boxes = new ArrayList<>();
    public final List<Prop> props = new ArrayList<>();
    public final List<Lamp> lamps = new ArrayList<>();
    public final List<Ground> ground = new ArrayList<>();
    public final float[][] fuseSpots;
    public final float[][] batterySpots;
    public final float[][] playerSpawns;
    public final float[][] bearSpawns;
    public final float[] lobbyBear = {8.5f, -21.8f, (float) Math.PI};

    private ParkLevel() {
        buildGround();
        buildPerimeter();
        buildCenter();
        buildCafe();
        buildGeneratorShed();
        buildFerris();
        buildCarousel();
        buildStalls();
        buildPlayground();
        buildMaze();
        buildEntrance();
        buildTrees();
        buildLamps();
        buildSmallProps();

        fuseSpots = new float[][]{
                {-20.5f, 13.6f}, {-25.0f, -12.0f}, {-19.0f, -3.6f}, {25.8f, 12.8f}, {14.0f, -13.4f},
                {2.4f, -24.2f}, {15.6f, -24.0f}, {26.0f, 25.5f}, {12.0f, 21.6f}, {8.4f, 30.6f},
                {-29.4f, -0.8f}, {29.4f, -30.0f}, {-14.5f, 26.6f}, {-5.0f, -31.6f}
        };
        batterySpots = new float[][]{
                {-6.6f, 13.4f}, {5.6f, 5.8f}, {-28.4f, -21.0f}, {27.6f, -8.0f},
                {17.0f, 30.8f}, {-25.0f, 22.0f}, {10.5f, -18.5f}, {-10.5f, -27.5f}
        };
        playerSpawns = new float[][]{
                {-7.0f, 9.6f}, {-7.0f, 7.4f}, {-5.4f, 10.4f}, {-5.4f, 6.6f}
        };
        bearSpawns = new float[][]{
                {29.0f, -31.0f}, {-29.0f, -31.5f}, {29.0f, 31.0f}, {-29.5f, 26.5f},
                {0.0f, -31.5f}, {30.0f, 0.0f}, {-30.0f, -14.0f}, {18.0f, 18.0f}
        };
    }

    // ------------------------------------------------------------------ builders

    private void solid(float x0, float z0, float x1, float z1, float h, boolean sight) {
        boxes.add(new Box(x0, 0, z0, x1, h, z1, sight, false));
    }

    private void prop(PropType t, float x, float z, float rot, float a, float b, float c, int variant) {
        props.add(new Prop(t, x, z, rot, a, b, c, variant));
    }

    private void hedge(float x0, float z0, float x1, float z1, float h) {
        solid(x0, z0, x1, z1, h, true);
        prop(PropType.HEDGE, x0, z0, 0, x1, z1, h, 0);
    }

    private void buildGround() {
        ground.add(new Ground(-70, -70, 70, 70, G_GRASS));
        ground.add(new Ground(-2.5f, -31, 2.5f, 34, G_PAVING));
        ground.add(new Ground(-30, -2.5f, 30, 2.5f, G_PAVING));
        ground.add(new Ground(-7, -7, 7, 7, G_PAVING));
        ground.add(new Ground(-27, -24.5f, 27, -21.5f, G_PAVING));
        ground.add(new Ground(13, 1, 27, 15, G_PAVING));
        ground.add(new Ground(-10, 26, 10, 33.5f, G_PAVING));
        ground.add(new Ground(-10, 5, -2.5f, 12, G_PAVING));
        ground.add(new Ground(1, -31, 15, -24.5f, G_PAVING));
        ground.add(new Ground(-6, 33.5f, 6, 70, G_ASPHALT));
        ground.add(new Ground(-28, -16, -16, -4, G_SAND));
        ground.add(new Ground(-28, -32, -20, -24.5f, G_DIRT));
    }

    private void buildPerimeter() {
        hedge(-33, -35, 33, -34, 2.8f);           // north
        hedge(-33, -34, -32, 33, 2.8f);           // west
        hedge(32, -34, 33, 33, 2.8f);             // east
        hedge(-33, 33, -4.2f, 34, 2.8f);          // south-west
        hedge(4.2f, 33, 33, 34, 2.8f);            // south-east
        // road walls outside the gate (dark, featureless: the world ends in fog)
        solid(-7.2f, 34, -6, 52, 3f, true);
        solid(6, 34, 7.2f, 52, 3f, true);
        solid(-7.2f, 51, 7.2f, 52, 3f, true);
        prop(PropType.WALL, -7.2f, 34, 0, -6, 52, 3f, 0);
        prop(PropType.WALL, 6, 34, 0, 7.2f, 52, 3f, 0);
        prop(PropType.WALL, -7.2f, 51, 0, 7.2f, 52, 3f, 0);
        // outer silhouettes (no collision)
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < 46; i++) {
            double ang = i / 46.0 * Math.PI * 2 + r.nextFloat() * 0.08;
            float rad = 38 + r.nextFloat() * 9;
            float x = (float) Math.cos(ang) * rad, z = (float) Math.sin(ang) * rad;
            if (z > 30 && Math.abs(x) < 10) continue;
            prop(PropType.OUTER_TREE, x, z, r.nextFloat() * 6.28f, 1.3f + r.nextFloat() * 0.9f, 0, 0, r.nextInt(3));
        }
    }

    private void buildCenter() {
        // dry fountain with a stone statue of the mascot on top
        solid(-2.3f, -2.3f, 2.3f, 2.3f, 0.65f, false);
        solid(-0.75f, -0.75f, 0.75f, 0.75f, 4.6f, true);
        prop(PropType.FOUNTAIN, 0, 0, 0, 0, 0, 0, 0);
    }

    private void buildCafe() {
        // x[-20,-10] z[5,12], door on the east wall facing the plaza
        solid(-20, 5, -10, 12, 4.6f, true);
        prop(PropType.CAFE, -15, 8.5f, 0, 10, 7, 4.3f, 0);
        prop(PropType.BUSH, -9.4f, 5.7f, 0, 1.1f, 0, 0, 0);
        solid(-9.95f, 5.15f, -8.85f, 6.25f, 1.1f, true);
        prop(PropType.BUSH, -9.4f, 11.4f, 0, 1.1f, 0, 0, 1);
        solid(-9.95f, 10.85f, -8.85f, 11.95f, 1.1f, true);
    }

    private void buildGeneratorShed() {
        // open-front brick shed x[-27,-21] z[-30.5,-25]
        solid(-27, -30.5f, -21, -29.9f, 3.4f, true);   // back
        solid(-27, -30.5f, -26.4f, -25, 3.4f, true);   // west
        solid(-21.6f, -30.5f, -21, -25, 3.4f, true);   // east
        prop(PropType.SHED, -24, -27.75f, 0, 6, 5.5f, 3.4f, 0);
        solid(-25.6f, -29.9f, -22.4f, -28.2f, 1.7f, true);
        prop(PropType.GENERATOR, -24, -29.05f, 0, 3.2f, 1.7f, 1.7f, 0);
    }

    private void buildFerris() {
        // low fence ring around the wheel's base; cabins swing above head height
        solid(2, -29.6f, 14, -28.9f, 1.2f, false);
        solid(2, -29.6f, 2.7f, -25, 1.2f, false);
        solid(13.3f, -29.6f, 14, -25, 1.2f, false);
        solid(2, -25.6f, 6.2f, -25, 1.2f, false);
        solid(9.8f, -25.6f, 14, -25, 1.2f, false);
        // support legs
        for (float sx : new float[]{2.9f, 13.1f}) {
            for (float sz : new float[]{-28.6f, -25.4f}) {
                solid(sx - 0.35f, sz - 0.35f, sx + 0.35f, sz + 0.35f, 6f, false);
            }
        }
        prop(PropType.FERRIS_BASE, FERRIS_X, FERRIS_Z, 0, 0, 0, 0, 0);
    }

    private void buildCarousel() {
        float r = CAROUSEL_R * 0.72f;
        solid(CAROUSEL_X - r, CAROUSEL_Z - r, CAROUSEL_X + r, CAROUSEL_Z + r, 5.5f, true);
    }

    private void stall(float x, float z, float rot, int variant) {
        // kiosk 3 x 2.4, rot 0 = counter faces +z (south)
        boolean alongX = Math.abs(Math.sin(rot)) < 0.5;
        float hw = alongX ? 1.5f : 1.2f, hd = alongX ? 1.2f : 1.5f;
        solid(x - hw, z - hd, x + hw, z + hd, 2.3f, true);
        prop(PropType.STALL, x, z, rot, 3, 2.4f, 2.3f, variant);
    }

    private void buildStalls() {
        stall(14, -11, 0, 0);
        stall(21, -11, 0, 1);
        stall(-13, 24, 0, 2);
        stall(13, 10.5f, (float) (Math.PI / 2), 0);
    }

    private void buildPlayground() {
        // swings along x at z=-12
        prop(PropType.SWINGS, -25, -12, 0, 0, 0, 0, 0);
        for (float lx : new float[]{-27.6f, -22.4f}) {
            solid(lx - 0.2f, -12.9f, lx + 0.2f, -11.1f, 2.6f, false);
        }
        // slide: tower at x[-20.5,-18.5] z[-10,-8], ramp to z=-5
        prop(PropType.SLIDE, -19.5f, -8, 0, 0, 0, 0, 0);
        solid(-20.5f, -10, -18.5f, -8, 2.6f, true);
        solid(-20.1f, -8, -18.9f, -5.2f, 1.2f, false);
        prop(PropType.SEESAW, -25, -6.5f, 0, 0, 0, 0, 0);
        solid(-27, -6.8f, -23, -6.2f, 0.6f, false);
    }

    private void buildMaze() {
        hedge(10, 15, 24, 16, 2.2f);
        hedge(14, 19, 28.5f, 20, 2.2f);
        hedge(10, 23, 24, 24, 2.2f);
        hedge(14, 27, 28.5f, 28, 2.2f);
    }

    private void buildEntrance() {
        // arch pillars + sign; the gate itself is a dynamic collider
        solid(-4.2f, 32.8f, -3f, 34.2f, 5.4f, true);
        solid(3f, 32.8f, 4.2f, 34.2f, 5.4f, true);
        boxes.add(new Box(-3, 0, 33.2f, 3, 3.2f, 33.8f, false, true));
        prop(PropType.ARCH, 0, GATE_Z, 0, 0, 0, 0, 0);
        // ticket booth
        solid(4.3f, 27.3f, 6.7f, 29.7f, 2.9f, true);
        prop(PropType.TICKET, 5.5f, 28.5f, 0, 2.4f, 2.4f, 2.9f, 0);
        prop(PropType.SIGNPOST, -4.0f, 27.0f, 0.4f, 0, 0, 0, 0);
        solid(-4.15f, 26.85f, -3.85f, 27.15f, 2.4f, false);
    }

    private void tree(float x, float z, int variant, float scale) {
        solid(x - 0.3f * scale, z - 0.3f * scale, x + 0.3f * scale, z + 0.3f * scale, 5f, true);
        prop(PropType.TREE, x, z, (x * 7 + z * 13) % 6.28f, scale, 0, 0, variant);
    }

    private void buildTrees() {
        float[][] t = {
                {-26, -20}, {-18, -19.5f}, {-12, -26}, {-6, -29.5f}, {19, -30}, {26, -22}, {28.5f, -14},
                {24.5f, -4.5f}, {-28.5f, 8}, {-26, 16}, {-22, 28}, {-28.5f, 30.5f}, {-8.5f, 16.5f},
                {-15, 16}, {-4.5f, -14}, {-12, -12}, {6, -14.5f}, {11, -5}, {28.5f, 4}, {29.5f, 17},
                {18, 31.2f}, {26.5f, 31.2f}, {-30, -6}, {-8.5f, -19.5f}, {-21, 20.5f}, {-17, 30.5f},
                {6.5f, 18}, {-5, 21}, {16.5f, -17.5f}, {-15, -31}
        };
        for (int i = 0; i < t.length; i++) tree(t[i][0], t[i][1], i % 3, 0.9f + (i * 37 % 10) * 0.04f);
    }

    private void lampPost(float x, float z, float armRot, int group) {
        int idx = props.size();
        prop(PropType.LAMP, x, z, armRot, 3.9f, 0, 0, group);
        solid(x - 0.16f, z - 0.16f, x + 0.16f, z + 0.16f, 3.9f, false);
        float ax = x + (float) Math.sin(armRot) * 0.55f, az = z + (float) Math.cos(armRot) * 0.55f;
        lamps.add(new Lamp(ax, 3.55f, az, 1.0f, 0.78f, 0.46f, 10.5f, group, idx));
    }

    private void buildLamps() {
        float right = (float) (Math.PI / 2), left = (float) (-Math.PI / 2);
        lampPost(3.3f, 29, left, 5);
        lampPost(-3.3f, 22, right, 4);
        lampPost(3.3f, 15, left, 3);
        lampPost(-3.3f, 8.5f, right, 0);   // the one by the cafe, flickering emergency light
        lampPost(6.4f, -6.4f, left, 2);
        lampPost(-6.4f, -6.4f, right, 1);
        lampPost(3.3f, -13, left, 2);
        lampPost(-3.3f, -20, right, 1);
        lampPost(-12, 3.3f, 0, 3);
        lampPost(-24, -3.3f, (float) Math.PI, 2);
        lampPost(12, -3.3f, (float) Math.PI, 4);
        lampPost(25, 3.3f, 0, 3);
        lampPost(-16, -21.2f, 0, 1);
        lampPost(18, -21.2f, 0, 2);
        lampPost(-8, 26.5f, 0, 5);
        lampPost(8.5f, 26.5f, 0, 5);
        // non-post lights
        lamps.add(new Lamp(-9.55f, 3.3f, 8.5f, 1.0f, 0.86f, 0.62f, 7.5f, 0, -1));            // cafe door
        lamps.add(new Lamp(-24, 2.9f, -27.6f, 0.55f, 0.95f, 0.6f, 7f, 0, -1));               // generator shed
        lamps.add(new Lamp(CAROUSEL_X, 4.2f, CAROUSEL_Z, 1.0f, 0.55f, 0.85f, 9f, 4, -1));   // carousel
        lamps.add(new Lamp(FERRIS_X, FERRIS_HUB_Y, FERRIS_Z + 1.5f, 0.9f, 0.35f, 0.35f, 14f, 3, -1));
        lamps.add(new Lamp(5.5f, 2.6f, 27.0f, 0.8f, 0.9f, 1.0f, 5.5f, 5, -1));               // ticket booth
    }

    private void buildSmallProps() {
        float[][] benches = {{-14, 3.7f, 0}, {-22, 3.7f, 0}, {14, -3.7f, (float) Math.PI}, {22, -3.7f, (float) Math.PI},
                {-3.8f, 17.5f, (float) (-Math.PI / 2)}, {3.8f, -17, (float) (Math.PI / 2)}, {-5.2f, 13.4f, 0},
                {-9.5f, -20.0f, 0}, {20.5f, -19.8f, 0}};
        for (float[] b : benches) {
            prop(PropType.BENCH, b[0], b[1], b[2], 0, 0, 0, 0);
            boolean alongX = Math.abs(Math.sin(b[2])) < 0.5;
            float hw = alongX ? 0.95f : 0.35f, hd = alongX ? 0.35f : 0.95f;
            solid(b[0] - hw, b[1] - hd, b[0] + hw, b[1] + hd, 0.9f, false);
        }
        float[][] trash = {{-8.4f, 12.9f}, {3.9f, 12.6f}, {-3.9f, -10}, {12, 3.6f}, {-12.6f, -3.7f}, {7, 24.4f}, {-2.4f, -23.2f}};
        for (float[] t : trash) {
            prop(PropType.TRASH, t[0], t[1], 0, 0, 0, 0, 0);
            solid(t[0] - 0.3f, t[1] - 0.3f, t[0] + 0.3f, t[1] + 0.3f, 0.95f, false);
        }
        float[][] bushes = {{-2.9f, -9}, {2.9f, 10.2f}, {-15, -2.9f}, {9, 2.9f}, {-2.9f, -27}, {24, 15.5f}, {-17.5f, 13.5f}};
        for (int i = 0; i < bushes.length; i++) {
            float[] b = bushes[i];
            prop(PropType.BUSH, b[0], b[1], 0, 1.0f, 0, 0, i % 2);
            solid(b[0] - 0.5f, b[1] - 0.5f, b[0] + 0.5f, b[1] + 0.5f, 1.0f, false);
        }
        // a short fence along the playground
        prop(PropType.FENCE, -28, -3.8f, 0, -16, -3.8f, 0, 0);
        solid(-28, -3.9f, -21, -3.7f, 0.9f, false);
        solid(-18, -3.9f, -16, -3.7f, 0.9f, false);
    }

    // ------------------------------------------------------------------ queries

    public int groundAt(float x, float z) {
        int kind = G_GRASS;
        for (Ground g : ground) {
            if (x >= g.x0 && x < g.x1 && z >= g.z0 && z < g.z1) kind = g.kind;
        }
        return kind;
    }

    public List<Box> boxes() {
        return Collections.unmodifiableList(boxes);
    }
}
