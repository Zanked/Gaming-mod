package com.moonpark.mesh;

import com.moonpark.game.ParkLevel;
import com.moonpark.game.ParkLevel.Prop;
import com.moonpark.game.Sim;
import com.moonpark.game.SimPlayer;

import java.util.Random;

import static com.moonpark.mesh.Atlas.*;
import static com.moonpark.mesh.MeshBuilder.*;

/** Builds the park geometry: a static mesh once, plus per-frame dynamic and additive (glow) meshes. */
public final class ParkMeshes {
    private ParkMeshes() {}

    private static final float PI = (float) Math.PI;

    // ===================================================================== static

    public static void buildStatic(MeshBuilder b) {
        ParkLevel L = ParkLevel.get();
        b.reset();
        ground(b, L);
        for (Prop p : L.props) {
            b.reset();
            switch (p.type) {
                case TREE -> tree(b, p.x, p.z, p.rot, p.a, p.variant, 1f);
                case OUTER_TREE -> tree(b, p.x, p.z, p.rot, p.a, p.variant, 0.42f);
                case LAMP -> lampPost(b, p);
                case BENCH -> bench(b, p);
                case TRASH -> trash(b, p);
                case BUSH -> bush(b, p);
                case CAFE -> cafe(b);
                case SHED -> shed(b);
                case GENERATOR -> generator(b);
                case TICKET -> ticket(b, p);
                case ARCH -> arch(b);
                case STALL -> stall(b, p);
                case FOUNTAIN -> fountain(b);
                case SWINGS -> swings(b, p);
                case SLIDE -> slide(b, p);
                case SEESAW -> seesaw(b, p);
                case HEDGE -> hedge(b, p, HEDGE);
                case WALL -> hedge(b, p, DARK_WALL);
                case FERRIS_BASE -> ferrisBase(b);
                case FENCE -> fence(b, p);
                case SIGNPOST -> signpost(b, p);
            }
        }
        b.reset();
    }

    private static void ground(MeshBuilder b, ParkLevel L) {
        int[] tiles = {GRASS, PAVING, ASPHALT, SAND, DIRT};
        Random r = new Random(3);
        for (float z = -60; z < 66; z += 2) {
            for (float x = -60; x < 60; x += 2) {
                boolean inner = x >= -38 && x < 38 && z >= -38 && z < 54;
                if (!inner && (((int) x) % 6 != 0 || ((int) z) % 6 != 0)) continue;
                float size = inner ? 2 : 6;
                int kind = L.groundAt(x + 1, z + 1);
                float k = 0.86f + r.nextFloat() * 0.2f;
                b.color = rgb(k, k, k);
                b.quad(x, 0, z + size, x + size, 0, z + size, x + size, 0, z, x, 0, z, tiles[kind], 0, 0, 1, 1, false);
            }
        }
        // road markings past the gate
        b.color = rgb(0.55f, 0.5f, 0.28f);
        for (float z = 36; z < 50; z += 2.5f) {
            b.quad(-0.12f, 0.01f, z + 1.2f, 0.12f, 0.01f, z + 1.2f, 0.12f, 0.01f, z, -0.12f, 0.01f, z, WHITE, 0, 0, 1, 1, false);
        }
        // curbs along the main path
        b.color = rgb(0.8f, 0.8f, 0.78f);
        b.boxWorld(-2.62f, 0, -31, -2.5f, 0.1f, 26, CONCRETE, CONCRETE, 2f, 1 << BOTTOM);
        b.boxWorld(2.5f, 0, -31, 2.62f, 0.1f, 26, CONCRETE, CONCRETE, 2f, 1 << BOTTOM);
        b.color = 0xFFFFFFFF;
    }

    static void tree(MeshBuilder b, float x, float z, float rot, float scale, int variant, float tint) {
        b.push();
        b.m.translate(x, 0, z).rotY(rot).scale(scale);
        b.bottomShade = 0.55f;
        b.color = rgb(tint, tint, tint);
        b.box(-0.22f, 0, -0.22f, 0.22f, 2.6f, 0.22f, BARK);
        b.box(-0.3f, 0, -0.3f, 0.3f, 0.25f, 0.3f, BARK);
        float[][] parts = switch (variant) {
            case 0 -> new float[][]{{0, 1.9f, 0, 1.25f, 0.85f, 1.2f}, {0.25f, 2.75f, -0.2f, 0.95f, 0.7f, 0.95f}, {-0.15f, 3.5f, 0.1f, 0.6f, 0.5f, 0.6f}};
            case 1 -> new float[][]{{0, 1.8f, 0, 1.45f, 0.75f, 1.3f}, {-0.45f, 2.55f, 0.35f, 1.0f, 0.65f, 1.0f}, {0.4f, 2.6f, -0.45f, 0.8f, 0.55f, 0.75f}, {0, 3.3f, 0, 0.62f, 0.5f, 0.62f}};
            default -> new float[][]{{0, 1.3f, 0, 1.15f, 0.55f, 1.15f}, {0, 2.1f, 0, 0.9f, 0.55f, 0.9f}, {0, 2.9f, 0, 0.65f, 0.5f, 0.65f}, {0, 3.6f, 0, 0.38f, 0.45f, 0.38f}};
        };
        for (int i = 0; i < parts.length; i++) {
            float[] p = parts[i];
            float k = tint * (0.85f + 0.07f * i);
            b.color = rgb(k, k, k);
            b.box(p[0] - p[3], p[1], p[2] - p[5], p[0] + p[3], p[1] + p[4] * 2, p[2] + p[5], LEAVES);
        }
        b.pop();
        b.bottomShade = 1f;
        b.color = 0xFFFFFFFF;
    }

    private static void lampPost(MeshBuilder b, Prop p) {
        b.push();
        b.m.translate(p.x, 0, p.z);
        b.bottomShade = 0.7f;
        b.cbox(0, 0, 0, 0.16f, 0.35f, 0.16f, METAL);
        b.cbox(0, 0, 0, 0.075f, 3.9f, 0.075f, METAL);
        b.cbox(0, 3.85f, 0, 0.11f, 0.1f, 0.11f, METAL);
        b.m.rotY(p.rot);
        b.box(-0.035f, 3.74f, 0, 0.035f, 3.81f, 0.56f, METAL);
        b.box(-0.17f, 3.55f, 0.38f, 0.17f, 3.77f, 0.72f, METAL);
        b.box(-0.12f, 3.77f, 0.43f, 0.12f, 3.84f, 0.67f, METAL);
        b.pop();
        b.bottomShade = 1f;
    }

    /** Lamp glass (dynamic: depends on power + flicker). */
    private static void lampGlass(MeshBuilder b, Prop p, float level) {
        b.push();
        b.m.translate(p.x, 0, p.z).rotY(p.rot);
        b.emissive = (int) (level * 240);
        float k = 0.25f + 0.75f * level;
        b.color = rgb(k, k, k);
        b.box(-0.13f, 3.5f, 0.42f, 0.13f, 3.55f, 0.68f, LAMP_GLASS);
        b.pop();
        b.emissive = 0;
        b.color = 0xFFFFFFFF;
    }

    private static void bench(MeshBuilder b, Prop p) {
        b.push();
        b.m.translate(p.x, 0, p.z).rotY(p.rot);
        for (float lx : new float[]{-0.8f, 0.8f}) {
            b.box(lx - 0.04f, 0, -0.28f, lx + 0.04f, 0.42f, -0.2f, METAL);
            b.box(lx - 0.04f, 0, 0.18f, lx + 0.04f, 0.95f, 0.26f, METAL);
            b.box(lx - 0.04f, 0.4f, -0.3f, lx + 0.04f, 0.45f, 0.26f, METAL);
        }
        for (int i = 0; i < 3; i++) {
            float z0 = -0.3f + i * 0.17f;
            b.box(-0.95f, 0.45f, z0, 0.95f, 0.5f, z0 + 0.14f, WOOD);
        }
        b.push();
        b.m.translate(0, 0.55f, 0.22f).rotX(-0.15f);
        b.box(-0.95f, 0, 0, 0.95f, 0.13f, 0.05f, WOOD);
        b.box(-0.95f, 0.2f, 0, 0.95f, 0.33f, 0.05f, WOOD);
        b.pop();
        b.pop();
    }

    private static void trash(MeshBuilder b, Prop p) {
        b.bottomShade = 0.6f;
        b.cbox(p.x, 0, p.z, 0.26f, 0.9f, 0.26f, DARK_WALL, TRASH, DARK_WALL, TRASH, TRASH, TRASH);
        b.cbox(p.x, 0.88f, p.z, 0.29f, 0.07f, 0.29f, METAL);
        b.bottomShade = 1f;
    }

    private static void bush(MeshBuilder b, Prop p) {
        float s = p.a;
        b.bottomShade = 0.5f;
        b.color = rgb(0.75f, 0.8f, 0.75f);
        b.cbox(p.x, 0, p.z, 0.55f * s, 0.75f * s, 0.55f * s, LEAVES);
        b.color = rgb(0.85f, 0.9f, 0.85f);
        b.cbox(p.x + 0.1f * (p.variant * 2 - 1), 0.6f * s, p.z - 0.1f, 0.38f * s, 0.45f * s, 0.4f * s, LEAVES);
        b.color = 0xFFFFFFFF;
        b.bottomShade = 1f;
    }

    // ---------------------------------------------------------------- buildings

    private static void decal(MeshBuilder b, int face, float x0, float y0, float z0, float x1, float y1, float z1, int tile) {
        int[] t = {-1, -1, -1, -1, -1, -1};
        t[face] = tile;
        b.box(x0, y0, z0, x1, y1, z1, t);
    }

    private static void cafe(MeshBuilder b) {
        float x0 = -20, x1 = -10, z0 = 5, z1 = 12, h = 4.3f;
        b.bottomShade = 0.55f;
        b.color = rgb(0.95f, 0.92f, 0.88f);
        b.boxWorld(x0, 0, z0, x1, h, z1, ROOF, PLASTER, 2.15f, (1 << TOP) | (1 << BOTTOM));
        b.color = 0xFFFFFFFF;
        b.bottomShade = 1f;
        b.box(x0 - 0.06f, 0, z0 - 0.06f, x1 + 0.06f, 0.32f, z1 + 0.06f, CONCRETE);
        b.box(x0 - 0.45f, h, z0 - 0.45f, x1 + 0.45f, h + 0.32f, z1 + 0.45f, ROOF, DARK_WOOD, DARK_WOOD);
        b.box(x0 - 0.45f, h + 0.32f, z0 - 0.45f, x1 + 0.45f, h + 0.55f, z0 - 0.3f, DARK_WOOD);
        // east facade (faces the plaza): window, door, poster, small window
        float e = x1 + 0.005f, e2 = x1 + 0.03f;
        b.emissive = 150;
        decal(b, EAST, e, 1.0f, 5.5f, e2, 2.6f, 7.3f, WINDOW);
        decal(b, EAST, e, 1.2f, 10.9f, e2, 2.4f, 11.6f, WINDOW);
        b.emissive = 55;
        decal(b, EAST, e, 2.5f, 7.6f, e2 + 0.02f, 3.12f, 9.4f, SIGN_CAFE);
        b.emissive = 0;
        decal(b, EAST, e, 0, 7.85f, e2, 2.35f, 9.15f, DOOR);
        decal(b, EAST, e, 1.0f, 9.55f, e2, 2.25f, 10.6f, POSTER);
        b.box(x1, 2.35f, 7.75f, x1 + 0.12f, 2.45f, 9.25f, CONCRETE);
        // door light
        b.emissive = 240;
        b.box(x1, 3.22f, 8.1f, x1 + 0.32f, 3.32f, 8.9f, LAMP_GLASS);
        b.emissive = 0;
        b.box(x1, 3.32f, 8.05f, x1 + 0.36f, 3.42f, 8.95f, METAL);
        // south facade
        float s = z1 + 0.005f, s2 = z1 + 0.03f;
        b.emissive = 150;
        decal(b, SOUTH, -19, 1.0f, s, -16.6f, 2.6f, s2, WINDOW);
        decal(b, SOUTH, -15.4f, 1.0f, s, -13, 2.6f, s2, WINDOW);
        b.emissive = 0;
        b.color = rgb(0.25f, 0.25f, 0.3f);
        decal(b, SOUTH, -12.4f, 1.0f, s, -10.8f, 2.6f, s2, WINDOW);
        // west + north: dark boarded windows
        decal(b, WEST, x0 - 0.03f, 1.0f, 6.5f, x0 - 0.005f, 2.6f, 8.3f, WINDOW);
        decal(b, NORTH, -18, 1.0f, z0 - 0.03f, -15.6f, 2.6f, z0 - 0.005f, WINDOW);
        b.color = 0xFFFFFFFF;
        decal(b, WEST, x0 - 0.06f, 1.3f, 6.3f, x0 - 0.03f, 1.45f, 8.5f, WOOD);
        decal(b, WEST, x0 - 0.06f, 2.0f, 6.3f, x0 - 0.03f, 2.15f, 8.5f, WOOD);
        // trims under windows
        b.box(x1, 0.92f, 5.4f, x1 + 0.1f, 1.0f, 7.4f, CONCRETE);
        b.box(-19.1f, 0.92f, z1, -12.9f, 1.0f, z1 + 0.1f, CONCRETE);
    }

    private static void shed(MeshBuilder b) {
        b.bottomShade = 0.55f;
        b.boxWorld(-27, 0, -30.5f, -21, 3.4f, -29.9f, BRICK, BRICK, 1.5f, 1 << BOTTOM);
        b.boxWorld(-27, 0, -30.5f, -26.4f, 3.4f, -25, BRICK, BRICK, 1.5f, 1 << BOTTOM);
        b.boxWorld(-21.6f, 0, -30.5f, -21, 3.4f, -25, BRICK, BRICK, 1.5f, 1 << BOTTOM);
        b.bottomShade = 1f;
        b.box(-27.3f, 3.4f, -30.8f, -20.7f, 3.72f, -24.6f, ROOF, DARK_WOOD, DARK_WOOD);
        b.box(-26.4f, 0, -29.9f, -21.6f, 0.04f, -25, CONCRETE);
        b.emissive = 240;
        b.cbox(-24, 2.92f, -27.6f, 0.1f, 0.18f, 0.1f, LAMP_GLASS);
        b.emissive = 0;
        b.cbox(-24, 3.1f, -27.6f, 0.02f, 0.3f, 0.02f, SHOES);
        // hazard stripes on the front edge of the floor
        b.color = rgb(0.9f, 0.75f, 0.2f);
        b.box(-26.4f, 0.04f, -25.25f, -21.6f, 0.06f, -25, WHITE);
        b.color = 0xFFFFFFFF;
    }

    private static void generator(MeshBuilder b) {
        b.bottomShade = 0.6f;
        b.box(-25.6f, 0, -29.9f, -22.4f, 1.7f, -28.2f, METAL, METAL, METAL, PANEL, METAL, METAL);
        b.box(-25.7f, 0, -30.0f, -22.3f, 0.2f, -28.1f, DARK_WALL);
        b.cbox(-25.1f, 1.7f, -29.4f, 0.12f, 1.3f, 0.12f, RUST);
        b.cbox(-25.1f, 3.0f, -29.4f, 0.17f, 0.12f, 0.17f, RUST);
        b.box(-22.9f, 0.7f, -28.2f, -22.75f, 1.3f, -28.05f, FERRIS);
        // cables up the wall
        b.box(-23.2f, 1.7f, -29.85f, -23.1f, 3.4f, -29.75f, SHOES);
        b.box(-24.6f, 1.7f, -29.85f, -24.5f, 3.4f, -29.75f, SHOES);
        b.bottomShade = 1f;
    }

    private static void ticket(MeshBuilder b, Prop p) {
        float hx = p.a / 2, hz = p.b / 2, h = p.c;
        b.bottomShade = 0.6f;
        b.color = rgb(0.75f, 0.85f, 0.95f);
        b.boxWorld(p.x - hx, 0, p.z - hz, p.x + hx, h, p.z + hz, ROOF, PLASTER, 1.45f, 1 << BOTTOM);
        b.color = 0xFFFFFFFF;
        b.bottomShade = 1f;
        b.box(p.x - hx - 0.3f, h, p.z - hz - 0.4f, p.x + hx + 0.3f, h + 0.25f, p.z + hz + 0.3f, ROOF, STRIPE_BLUE, DARK_WOOD);
        float n = p.z - hz - 0.005f;
        b.emissive = 60;
        b.color = rgb(0.6f, 0.7f, 0.9f);
        decal(b, NORTH, p.x - 0.8f, 1.0f, n - 0.02f, p.x + 0.8f, 2.0f, n, WINDOW);
        b.color = 0xFFFFFFFF;
        decal(b, NORTH, p.x - 0.7f, 2.15f, n - 0.04f, p.x + 0.7f, 2.75f, n, SIGN_KASSA);
        b.emissive = 0;
        b.box(p.x - 0.9f, 0.95f, n - 0.3f, p.x + 0.9f, 1.02f, n, WOOD);
    }

    private static void arch(MeshBuilder b) {
        b.bottomShade = 0.6f;
        b.boxWorld(-4.2f, 0, 32.8f, -3f, 5.4f, 34.2f, CONCRETE, BRICK, 1.2f, 1 << BOTTOM);
        b.boxWorld(3f, 0, 32.8f, 4.2f, 5.4f, 34.2f, CONCRETE, BRICK, 1.2f, 1 << BOTTOM);
        b.bottomShade = 1f;
        b.box(-4.5f, 4.4f, 33.0f, 4.5f, 5.65f, 34.0f, FERRIS);
        b.box(-4.6f, 5.65f, 32.9f, 4.6f, 5.8f, 34.1f, METAL);
        // the sign spans two atlas tiles (u 0..2)
        b.emissive = 80;
        b.quad(3.0f, 4.48f, 32.97f, -3.0f, 4.48f, 32.97f, -3.0f, 5.58f, 32.97f, 3.0f, 5.58f, 32.97f, SIGN_PARK, 0, 0, 2, 1, false);
        b.quad(-3.0f, 4.48f, 34.03f, 3.0f, 4.48f, 34.03f, 3.0f, 5.58f, 34.03f, -3.0f, 5.58f, 34.03f, SIGN_PARK, 0, 0, 2, 1, false);
        b.emissive = 0;
        // pillar caps
        b.cbox(-3.6f, 5.4f, 33.5f, 0.75f, 0.2f, 0.85f, CONCRETE);
        b.cbox(3.6f, 5.4f, 33.5f, 0.75f, 0.2f, 0.85f, CONCRETE);
    }

    private static final int[] STALL_TINT = {0xFFF0B8C8, 0xFFB8E0E0, 0xFFF0E0A0};

    private static void stall(MeshBuilder b, Prop p) {
        b.push();
        b.m.translate(p.x, 0, p.z).rotY(p.rot);
        int tint = STALL_TINT[p.variant % 3];
        b.bottomShade = 0.6f;
        b.color = tint;
        b.box(-1.5f, 0, -1.2f, 1.5f, 2.3f, 1.2f, WOOD, WOOD, WOOD, -1, WOOD, WOOD);
        b.box(-1.5f, 0, 1.1f, 1.5f, 1.05f, 1.25f, WOOD);
        b.box(-1.6f, 0.98f, 0.95f, 1.6f, 1.08f, 1.4f, DARK_WOOD);
        b.box(-1.5f, 1.05f, 1.1f, -1.35f, 2.3f, 1.25f, WOOD);
        b.box(1.35f, 1.05f, 1.1f, 1.5f, 2.3f, 1.25f, WOOD);
        b.box(-1.5f, 2.0f, 1.1f, 1.5f, 2.3f, 1.25f, WOOD);
        b.color = 0xFFFFFFFF;
        b.bottomShade = 1f;
        b.color = rgb(0.35f, 0.33f, 0.32f);
        b.box(-1.35f, 1.05f, 0.9f, 1.35f, 2.0f, 0.95f, -1, -1, -1, DARK_WOOD, -1, -1);
        b.color = 0xFFFFFFFF;
        // striped awning sloping out over the counter
        int stripe = p.variant == 1 ? STRIPE_BLUE : STRIPE_RED;
        b.quad(-1.65f, 1.95f, 2.0f, 1.65f, 1.95f, 2.0f, 1.65f, 2.38f, 1.2f, -1.65f, 2.38f, 1.2f, stripe, 0, 0, 3, 1, false);
        b.quad(1.65f, 1.95f, 2.0f, -1.65f, 1.95f, 2.0f, -1.65f, 2.38f, 1.2f, 1.65f, 2.38f, 1.2f, stripe, 0, 0, 3, 1, false);
        b.box(-1.55f, 2.3f, -1.25f, 1.55f, 2.42f, 1.25f, ROOF, DARK_WOOD, DARK_WOOD);
        b.color = tint;
        b.box(-1.1f, 2.42f, 0.95f, 1.1f, 2.95f, 1.05f, WOOD, WOOD, WOOD, STRIPE_RED, WOOD, WOOD);
        b.color = 0xFFFFFFFF;
        b.pop();
    }

    private static void fountain(MeshBuilder b) {
        b.bottomShade = 0.6f;
        for (int k = 0; k < 8; k++) {
            b.push();
            b.m.rotY(k * PI / 4);
            b.box(-0.96f, 0, 1.98f, 0.96f, 0.62f, 2.3f, STONE);
            b.pop();
        }
        b.bottomShade = 1f;
        b.color = rgb(0.35f, 0.4f, 0.45f);
        b.box(-2.0f, 0, -2.0f, 2.0f, 0.3f, 2.0f, ASPHALT, -1, -1, -1, -1, -1);
        b.color = 0xFFFFFFFF;
        b.bottomShade = 0.6f;
        b.cbox(0, 0, 0, 0.72f, 1.25f, 0.72f, STONE);
        b.cbox(0, 1.2f, 0, 0.8f, 0.1f, 0.8f, STONE);
        b.bottomShade = 1f;
        Models.bear(b, 0, 1.3f, 0, (float) Math.atan2(-6, 8), 0.82f, 77, false, 0, true, false);
    }

    private static void swings(MeshBuilder b, Prop p) {
        b.bottomShade = 0.7f;
        for (float lx : new float[]{-27.6f, -22.4f}) {
            for (int s = -1; s <= 1; s += 2) {
                b.push();
                b.m.translate(lx, 0, p.z + s * 0.85f).rotX(s * 0.33f);
                b.box(-0.06f, 0, -0.06f, 0.06f, 2.75f, 0.06f, FERRIS);
                b.pop();
            }
        }
        b.box(-27.7f, 2.55f, p.z - 0.07f, -22.3f, 2.68f, p.z + 0.07f, METAL);
        b.bottomShade = 1f;
    }

    /** Swing seats sway (one of them a little too much). */
    private static void swingSeats(MeshBuilder b, float time) {
        float[] xs = {-26.2f, -25.0f, -23.8f};
        for (int i = 0; i < xs.length; i++) {
            float amp = i == 1 ? 0.55f : 0.06f;
            float a = (float) Math.sin(time * (i == 1 ? 1.6f : 0.9f) + i) * amp;
            b.push();
            b.m.translate(xs[i], 2.6f, -12).rotX(a);
            b.box(-0.3f, -2.2f, -0.01f, -0.28f, 0, 0.01f, SHOES);
            b.box(0.28f, -2.2f, -0.01f, 0.3f, 0, 0.01f, SHOES);
            b.box(-0.32f, -2.26f, -0.13f, 0.32f, -2.2f, 0.13f, WOOD);
            b.pop();
        }
    }

    private static void slide(MeshBuilder b, Prop p) {
        float x0 = -20.5f, x1 = -18.5f, z0 = -10, z1 = -8;
        b.bottomShade = 0.7f;
        for (float x : new float[]{x0 + 0.06f, x1 - 0.06f}) {
            for (float z : new float[]{z0 + 0.06f, z1 - 0.06f}) b.cbox(x, 0, z, 0.06f, 2.6f, 0.06f, METAL);
        }
        b.box(x0, 1.55f, z0, x1, 1.65f, z1, WOOD);
        b.box(x0 - 0.05f, 2.55f, z0 - 0.05f, x1 + 0.05f, 2.7f, z1 + 0.05f, FERRIS);
        // ladder on the north side
        for (int i = 0; i < 5; i++) b.box(x0 + 0.5f, 0.3f + i * 0.3f, z0 - 0.05f, x1 - 0.5f, 0.35f + i * 0.3f, z0 + 0.02f, METAL);
        // ramp
        b.push();
        b.m.translate(-19.5f, 1.6f, z1).rotX(-1.1f);
        b.box(-0.45f, 0, 0, 0.45f, 0.06f, 3.1f, FERRIS);
        b.box(-0.5f, 0, 0, -0.42f, 0.25f, 3.1f, FERRIS);
        b.box(0.42f, 0, 0, 0.5f, 0.25f, 3.1f, FERRIS);
        b.pop();
        b.bottomShade = 1f;
    }

    private static void seesaw(MeshBuilder b, Prop p) {
        b.cbox(p.x, 0, p.z, 0.18f, 0.45f, 0.18f, METAL);
        b.push();
        b.m.translate(p.x, 0.45f, p.z).rotZ(0.22f);
        b.box(-1.9f, 0, -0.15f, 1.9f, 0.08f, 0.15f, WOOD);
        b.box(-1.7f, 0.08f, -0.03f, -1.62f, 0.4f, 0.03f, FERRIS);
        b.box(1.62f, 0.08f, -0.03f, 1.7f, 0.4f, 0.03f, FERRIS);
        b.pop();
    }

    private static void hedge(MeshBuilder b, Prop p, int tile) {
        b.bottomShade = 0.5f;
        b.color = tile == HEDGE ? rgb(0.95f, 1f, 0.95f) : 0xFFFFFFFF;
        b.boxWorld(p.x, 0, p.z, p.a, p.c, p.b, tile, tile, 1.4f, 1 << BOTTOM);
        b.color = 0xFFFFFFFF;
        b.bottomShade = 1f;
    }

    private static void ferrisBase(MeshBuilder b) {
        float fx = ParkLevel.FERRIS_X, fz = ParkLevel.FERRIS_Z, hy = ParkLevel.FERRIS_HUB_Y;
        b.bottomShade = 0.6f;
        for (float sz : new float[]{-1.6f, 1.6f}) {
            for (int s = -1; s <= 1; s += 2) {
                float footX = fx + s * 5.1f;
                float dx = fx - footX, dy = hy;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                float ang = (float) Math.atan2(-dx, dy);
                b.push();
                b.m.translate(footX, 0, fz + sz).rotZ(ang);
                b.box(-0.16f, 0, -0.16f, 0.16f, len, 0.16f, METAL);
                b.pop();
            }
            b.box(fx - 3.0f, 4.8f, fz + sz - 0.1f, fx + 3.0f, 5.0f, fz + sz + 0.1f, METAL);
        }
        b.box(fx - 0.15f, hy - 0.15f, fz - 1.75f, fx + 0.15f, hy + 0.15f, fz + 1.75f, METAL);
        b.bottomShade = 1f;
        b.box(5, 0, -25.9f, 11, 0.22f, -24.7f, WOOD);
        // fence ring
        fenceSeg(b, 2, -29.25f, 14, -29.25f);
        fenceSeg(b, 2.35f, -29.6f, 2.35f, -25);
        fenceSeg(b, 13.65f, -29.6f, 13.65f, -25);
        fenceSeg(b, 2, -25.3f, 6.2f, -25.3f);
        fenceSeg(b, 9.8f, -25.3f, 14, -25.3f);
    }

    private static void fence(MeshBuilder b, Prop p) {
        fenceSeg(b, -28, -3.8f, -21, -3.8f);
        fenceSeg(b, -18, -3.8f, -16, -3.8f);
    }

    private static void fenceSeg(MeshBuilder b, float x0, float z0, float x1, float z1) {
        float dx = x1 - x0, dz = z1 - z0, len = (float) Math.sqrt(dx * dx + dz * dz);
        int n = Math.max(1, Math.round(len / 2));
        for (int i = 0; i < n; i++) {
            float t0 = i / (float) n, t1 = (i + 1) / (float) n;
            float ax = x0 + dx * t0, az = z0 + dz * t0, bx = x0 + dx * t1, bz = z0 + dz * t1;
            float tu = len / n / 2f;
            b.quad(ax, 0, az, bx, 0, bz, bx, 0.95f, bz, ax, 0.95f, az, FENCE, 0, 0, tu, 1, false);
            b.quad(bx, 0, bz, ax, 0, az, ax, 0.95f, az, bx, 0.95f, bz, FENCE, 0, 0, tu, 1, false);
            b.cbox(ax, 0, az, 0.05f, 1.0f, 0.05f, METAL);
        }
        b.cbox(x1, 0, z1, 0.05f, 1.0f, 0.05f, METAL);
    }

    private static void signpost(MeshBuilder b, Prop p) {
        b.cbox(p.x, 0, p.z, 0.05f, 2.4f, 0.05f, METAL);
        b.push();
        b.m.translate(p.x, 1.9f, p.z).rotY(p.rot);
        b.emissive = 40;
        b.box(-0.45f, -0.25f, -0.03f, 0.45f, 0.25f, 0.03f, METAL, METAL, SIGN_EXIT, SIGN_EXIT, METAL, METAL);
        b.emissive = 0;
        b.pop();
    }

    // ===================================================================== dynamic

    public static void buildDynamic(MeshBuilder b, SceneState s) {
        ParkLevel L = s.level;
        Sim sim = s.sim;
        b.reset();
        // lamp glass
        for (int i = 0; i < L.lamps.size(); i++) {
            ParkLevel.Lamp l = L.lamps.get(i);
            if (l.propIndex >= 0) lampGlass(b, L.props.get(l.propIndex), s.lampLevel[i]);
        }
        carousel(b, s);
        ferrisWheel(b, s);
        gate(b, s);
        swingSeats(b, s.time);
        generatorLights(b, s);

        // pickups
        if (sim.phase == Sim.PH_PLAYING) {
            for (int i = 0; i < L.fuseSpots.length; i++) {
                if ((sim.fuseMask & (1 << i)) == 0) continue;
                float[] p = L.fuseSpots[i];
                b.push();
                b.m.translate(p[0], 0.42f + (float) Math.sin(s.time * 2.2f + i) * 0.07f, p[1]).rotY(s.time * 1.7f + i);
                b.emissive = 120 + (int) (60 * Math.sin(s.time * 5 + i));
                b.box(-0.08f, -0.16f, -0.08f, 0.08f, 0.16f, 0.08f, METAL, FUSE, FUSE);
                b.emissive = 0;
                b.pop();
            }
            for (int i = 0; i < L.batterySpots.length; i++) {
                if ((sim.batteryMask & (1 << i)) == 0) continue;
                float[] p = L.batterySpots[i];
                b.push();
                b.m.translate(p[0], 0.35f + (float) Math.sin(s.time * 2.0f + i * 2) * 0.05f, p[1]).rotY(-s.time * 1.2f + i);
                b.emissive = 90;
                b.box(-0.11f, -0.15f, -0.07f, 0.11f, 0.15f, 0.07f, METAL, BATTERY, BATTERY);
                b.emissive = 0;
                b.pop();
            }
        }
        // kids
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            SimPlayer p = sim.players[i];
            if (!p.present || p.escaped && s.pz[i] > 44) continue;
            Models.kid(b, i, s.px[i], s.py[i], s.pz[i], s.bodyYaw[i], s.walkPhase[i], s.walkAmount[i],
                    s.aimPitch[i], p.flashOn, p.downed, s.time);
        }
        // the bear
        if (!s.bearHidden) {
            boolean glow = !sim.bear.lit && sim.phase != Sim.PH_LOBBY;
            Models.bear(b, s.bearX, 0, s.bearZ, s.bearYaw, 1f, sim.bear.poseSeed, sim.bear.moving, s.bearWalk, false, glow);
        }
        b.reset();
    }

    private static void carousel(MeshBuilder b, SceneState s) {
        float cx = ParkLevel.CAROUSEL_X, cz = ParkLevel.CAROUSEL_Z, R = ParkLevel.CAROUSEL_R;
        boolean lit = s.powerSteps >= 4;
        int seg = 12;
        b.push();
        b.m.translate(cx, 0, cz).rotY(s.carouselAngle);
        for (int k = 0; k < seg; k++) {
            float a0 = k * 2 * PI / seg, a1 = (k + 1) * 2 * PI / seg;
            float x0 = (float) Math.sin(a0) * R, z0 = (float) Math.cos(a0) * R;
            float x1 = (float) Math.sin(a1) * R, z1 = (float) Math.cos(a1) * R;
            // platform top and skirt
            b.quad(x0, 0.5f, z0, x1, 0.5f, z1, 0, 0.5f, 0, 0, 0.5f, 0, WOOD, 0, 0, 1, 1, false);
            b.quad(x0, 0, z0, x1, 0, z1, x1, 0.5f, z1, x0, 0.5f, z0, GOLD, 0, 0, 1, 0.3f, true);
            // roof cone
            float rr = R + 0.35f;
            float rx0 = x0 / R * rr, rz0 = z0 / R * rr, rx1 = x1 / R * rr, rz1 = z1 / R * rr;
            b.quad(rx0, 4.25f, rz0, rx1, 4.25f, rz1, 0, 5.7f, 0, 0, 5.7f, 0, CAROUSEL_TOP, 0, 0, 1, 1, false);
            b.quad(rx1, 4.25f, rz1, rx0, 4.25f, rz0, 0, 5.7f, 0, 0, 5.7f, 0, CAROUSEL_TOP, 0, 0, 1, 1, false);
            // valance
            b.quad(rx0, 3.75f, rz0, rx1, 3.75f, rz1, rx1, 4.25f, rz1, rx0, 4.25f, rz0, STRIPE_RED, 0, 0.6f, 1, 1, false);
            // bulbs
            float bx = (rx0 + rx1) * 0.5f, bz = (rz0 + rz1) * 0.5f;
            boolean on = lit && ((k + (int) (s.time * 4)) % 3 != 0);
            b.emissive = on ? 240 : 0;
            b.color = on ? 0xFFFFE8B0 : 0xFF706050;
            b.cbox(bx * 1.01f, 3.68f, bz * 1.01f, 0.07f, 0.12f, 0.07f, LAMP_GLASS);
            b.emissive = 0;
            b.color = 0xFFFFFFFF;
        }
        // center column with mirrors
        b.bottomShade = 0.7f;
        b.cbox(0, 0.5f, 0, 0.75f, 3.3f, 0.75f, GOLD, GOLD, CABIN, CABIN, CABIN, CABIN);
        b.bottomShade = 1f;
        // poles and bobbing horses
        for (int k = 0; k < 8; k++) {
            float a = k * 2 * PI / 8 + 0.2f;
            float hx = (float) Math.sin(a) * 3.6f, hz = (float) Math.cos(a) * 3.6f;
            b.cbox(hx, 0.5f, hz, 0.04f, 3.3f, 0.04f, GOLD);
            float bob = (float) Math.sin(s.time * (lit ? 2.6f : 0.4f) + k * 1.3f) * 0.25f;
            b.push();
            b.m.translate(hx, 1.55f + bob, hz).rotY(a + PI / 2);
            b.color = k % 3 == 0 ? 0xFFD8B0B0 : 0xFFFFFFFF;
            b.box(-0.16f, -0.2f, -0.48f, 0.16f, 0.2f, 0.42f, HORSE);
            b.box(-0.12f, 0.1f, 0.32f, 0.12f, 0.62f, 0.56f, HORSE);
            b.box(-0.1f, 0.4f, 0.5f, 0.1f, 0.58f, 0.78f, HORSE);
            for (int l = 0; l < 4; l++) {
                float lx = (l % 2 == 0 ? -0.1f : 0.1f), lz = l < 2 ? -0.35f : 0.3f;
                b.push();
                b.m.translate(lx, -0.15f, lz).rotX(l < 2 ? -0.5f : 0.6f);
                b.box(-0.04f, -0.42f, -0.04f, 0.04f, 0, 0.04f, HORSE);
                b.pop();
            }
            b.color = 0xFFFFFFFF;
            b.pop();
        }
        b.pop();
    }

    private static void ferrisWheel(MeshBuilder b, SceneState s) {
        float fx = ParkLevel.FERRIS_X, fz = ParkLevel.FERRIS_Z, hy = ParkLevel.FERRIS_HUB_Y, R = ParkLevel.FERRIS_R;
        boolean lit = s.powerSteps >= 3;
        int seg = 16;
        b.push();
        b.m.translate(fx, hy, fz);
        b.push();
        b.m.rotZ(s.ferrisAngle);
        b.cbox(0, -0.5f, 0, 0.6f, 1.0f, 1.3f, FERRIS);
        float chord = 2 * R * (float) Math.sin(PI / seg);
        for (float side : new float[]{-0.9f, 0.9f}) {
            for (int k = 0; k < seg; k++) {
                b.push();
                b.m.rotZ(k * 2 * PI / seg);
                b.box(-0.1f, 0, side - 0.1f, 0.1f, R, side + 0.1f, FERRIS);
                b.m.rotZ(PI / seg).translate(0, R * (float) Math.cos(PI / seg), 0);
                b.box(-chord / 2, -0.12f, side - 0.12f, chord / 2, 0.12f, side + 0.12f, FERRIS);
                b.pop();
            }
        }
        // rim bulbs
        for (int k = 0; k < seg * 2; k++) {
            float a = k * PI / seg;
            boolean on = lit && ((k + (int) (s.time * 3)) % 4 != 0);
            b.emissive = on ? 240 : 0;
            b.color = on ? 0xFFFFB0B0 : 0xFF604848;
            float x = (float) Math.sin(a) * (R + 0.15f), y = (float) Math.cos(a) * (R + 0.15f);
            b.cbox(x, y - 0.08f, 1.05f, 0.08f, 0.16f, 0.05f, LAMP_GLASS);
        }
        b.emissive = 0;
        b.color = 0xFFFFFFFF;
        b.pop();
        // cabins hang straight down
        for (int k = 0; k < 8; k++) {
            float a = s.ferrisAngle + k * 2 * PI / 8;
            float x = -(float) Math.sin(a) * R, y = (float) Math.cos(a) * R;
            float sway = (float) Math.sin(s.time * 1.1f + k) * 0.06f;
            b.push();
            b.m.translate(x, y, 0).rotZ(sway);
            b.box(-0.05f, -0.6f, -0.05f, 0.05f, 0, 0.05f, METAL);
            b.color = k % 2 == 0 ? 0xFFFFFFFF : 0xFFE0A0A0;
            b.box(-0.68f, -2.0f, -0.62f, 0.68f, -0.6f, 0.62f, ROOF, CABIN, METAL);
            b.color = 0xFFFFFFFF;
            b.pop();
        }
        b.pop();
    }

    private static void gate(MeshBuilder b, SceneState s) {
        float ang = s.gateAnim * 1.7f;
        float gz = ParkLevel.GATE_Z;
        for (int side = -1; side <= 1; side += 2) {
            b.push();
            b.m.translate(side * 3f, 0, gz).rotY(side < 0 ? -ang : ang);
            float x0 = side < 0 ? 0 : -3f, x1 = side < 0 ? 3f : 0;
            b.box(x0, 0, -0.04f, x1, 3.2f, 0.04f, -1, -1, GATE, GATE, -1, -1);
            b.box(x0, 3.0f, -0.06f, x1, 3.15f, 0.06f, METAL);
            b.box(x0, 0.05f, -0.06f, x1, 0.2f, 0.06f, METAL);
            b.pop();
        }
        if (s.gateAnim < 0.05f) {
            // padlock and chain
            b.box(-0.18f, 1.25f, gz - 0.12f, 0.18f, 1.6f, gz + 0.12f, METAL);
            b.box(-0.6f, 1.45f, gz - 0.07f, 0.6f, 1.5f, gz + 0.07f, SHOES);
        }
    }

    private static void generatorLights(MeshBuilder b, SceneState s) {
        Sim sim = s.sim;
        int n = Math.max(1, sim.fusesNeeded);
        float w = 2.6f / n;
        for (int i = 0; i < n; i++) {
            boolean on = sim.phase != Sim.PH_LOBBY && i < sim.fusesDeposited;
            float x = -25.3f + w * (i + 0.5f);
            b.emissive = on ? 240 : 40;
            b.color = on ? 0xFF60FF80 : 0xFF802020;
            b.box(x - 0.08f, 1.32f, -28.19f, x + 0.08f, 1.48f, -28.12f, LAMP_GLASS);
        }
        b.emissive = 0;
        b.color = 0xFFFFFFFF;
    }

    // ===================================================================== additive glow

    public static void buildAdditive(MeshBuilder b, SceneState s) {
        ParkLevel L = s.level;
        Sim sim = s.sim;
        b.reset();
        b.emissive = 240;
        // moon (emissive 250+ = no fog)
        b.emissive = 255;
        b.color = rgb(0.22f, 0.24f, 0.3f);
        b.billboard(s.camX + 28, s.camY + 52, s.camZ - 70, 30, s.rightX, s.rightY, s.rightZ, s.upX, s.upY, s.upZ, HALO);
        b.color = rgb(0.75f, 0.78f, 0.85f);
        b.billboard(s.camX + 28, s.camY + 52, s.camZ - 70, 7, s.rightX, s.rightY, s.rightZ, s.upX, s.upY, s.upZ, HALO);
        b.emissive = 240;
        for (int i = 0; i < L.lamps.size(); i++) {
            float lv = s.lampLevel[i];
            if (lv < 0.05f) continue;
            ParkLevel.Lamp l = L.lamps.get(i);
            b.color = rgb(l.r * lv * 0.55f, l.g * lv * 0.55f, l.b * lv * 0.55f);
            float size = l.propIndex >= 0 ? 2.6f : 1.6f;
            b.billboard(l.x, l.y - 0.1f, l.z, size, s.rightX, s.rightY, s.rightZ, s.upX, s.upY, s.upZ, HALO);
        }
        if (sim.phase == Sim.PH_PLAYING) {
            for (int i = 0; i < L.fuseSpots.length; i++) {
                if ((sim.fuseMask & (1 << i)) == 0) continue;
                float[] p = L.fuseSpots[i];
                float k = 0.35f + 0.15f * (float) Math.sin(s.time * 5 + i);
                b.color = rgb(k, k * 0.85f, k * 0.3f);
                b.billboard(p[0], 0.45f, p[1], 1.3f, s.rightX, s.rightY, s.rightZ, s.upX, s.upY, s.upZ, HALO);
            }
        }
        // the bear's eyes in the dark
        if (!s.bearHidden && !sim.bear.lit && sim.phase != Sim.PH_LOBBY) {
            float c = (float) Math.cos(s.bearYaw), sn = (float) Math.sin(s.bearYaw);
            float ex = s.bearX + sn * 0.45f, ez = s.bearZ + c * 0.45f;
            b.color = rgb(0.5f, 0.05f, 0.03f);
            b.billboard(ex, Models.eyeHeight(), ez, 0.9f, s.rightX, s.rightY, s.rightZ, s.upX, s.upY, s.upZ, HALO);
        }
        // flashlight beams: a soft cone in the fog
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            int o = i * 4;
            float power = s.spotPos[o + 3];
            if (power <= 0) continue;
            beam(b, s.spotPos[o], s.spotPos[o + 1], s.spotPos[o + 2], s.spotDir[o], s.spotDir[o + 1], s.spotDir[o + 2], power);
        }
        b.reset();
    }

    private static void beam(MeshBuilder b, float x, float y, float z, float dx, float dy, float dz, float power) {
        // basis around the beam direction
        float ux = 0, uy = 1, uz = 0;
        if (Math.abs(dy) > 0.95f) { ux = 1; uy = 0; }
        float rx = dy * uz - dz * uy, ry = dz * ux - dx * uz, rz = dx * uy - dy * ux;
        float rl = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        rx /= rl; ry /= rl; rz /= rl;
        float vx = ry * dz - rz * dy, vy = rz * dx - rx * dz, vz = rx * dy - ry * dx;
        float len = 9f, r0 = 0.05f, r1 = 2.2f;
        int seg = 8;
        float k = 0.16f * power;
        b.color = rgb(k, k * 0.95f, k * 0.8f);
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float ex = x + dx * len, ey = y + dy * len, ez = z + dz * len;
            b.quad(x + (rx * c0 + vx * s0) * r0, y + (ry * c0 + vy * s0) * r0, z + (rz * c0 + vz * s0) * r0,
                    x + (rx * c1 + vx * s1) * r0, y + (ry * c1 + vy * s1) * r0, z + (rz * c1 + vz * s1) * r0,
                    ex + (rx * c1 + vx * s1) * r1, ey + (ry * c1 + vy * s1) * r1, ez + (rz * c1 + vz * s1) * r1,
                    ex + (rx * c0 + vx * s0) * r1, ey + (ry * c0 + vy * s0) * r1, ez + (rz * c0 + vz * s0) * r1,
                    BEAM, 0.35f, 1, 0.65f, 0, false);
        }
    }
}
