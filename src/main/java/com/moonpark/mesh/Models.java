package com.moonpark.mesh;

import java.util.Random;

import static com.moonpark.mesh.Atlas.*;

/** Low-poly box characters: the four kids and Mr. Toptyzhka. */
public final class Models {
    private Models() {}

    private static final int[] FUR_TILES = {FUR_CREAM, FUR_ORANGE, FUR_GRAY, SKIN_GREEN};
    private static final int[] FACE_TILES = {FACE_BUNNY, FACE_FOX, FACE_CAT, FACE_FROG};
    private static final int[] SHIRT_TINT = {0xFFFFFFFF, 0xFFB8D4F0, 0xFFF0C8D8, 0xFFF0E070};
    private static final int[] PANTS_TINT = {0xFFFFFFFF, 0xFF8CC88C, 0xFFC090E0, 0xFFE0B060};

    /**
     * A kid. Origin at the feet, facing +Z after rotation by {@code yaw}.
     *
     * @param walk   walk cycle phase (radians)
     * @param amount 0 idle .. 1 walking .. 1.4 running
     */
    public static void kid(MeshBuilder b, int ch, float x, float y, float z, float yaw, float walk, float amount,
                           float aimPitch, boolean flashOn, boolean downed, float time) {
        ch = Math.floorMod(ch, 4);
        int fur = FUR_TILES[ch];
        int prevColor = b.color, prevEm = b.emissive;
        float prevShade = b.bottomShade;
        b.bottomShade = 0.8f;
        b.push();
        b.m.translate(x, y, z).rotY(yaw);
        int base = 0xFFFFFFFF;
        if (downed) {
            // a limp plush toy on the ground
            b.m.translate(0, 0.14f, 0.35f).rotX((float) (-Math.PI / 2)).rotZ(0.25f);
            base = 0xFFA09A9A;
            amount = 0;
        }
        float bob = Math.abs((float) Math.sin(walk)) * 0.035f * amount;
        float swing = (float) Math.sin(walk) * 0.6f * Math.min(amount, 1.3f);
        b.m.translate(0, bob, 0);
        b.color = base;

        // legs
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.m.translate(s * 0.085f, 0.4f, 0).rotX(s * swing);
            b.box(-0.065f, -0.34f, -0.065f, 0.065f, 0, 0.065f, fur);
            b.box(-0.07f, -0.4f, -0.08f, 0.07f, -0.33f, 0.095f, SHOES);
            b.pop();
        }
        // skirt / shorts and shirt
        b.color = mul(base, PANTS_TINT[ch]);
        b.box(-0.19f, 0.32f, -0.13f, 0.19f, 0.5f, 0.13f, PANTS);
        b.color = mul(base, SHIRT_TINT[ch]);
        b.box(-0.18f, 0.48f, -0.115f, 0.18f, 0.8f, 0.115f, SHIRT);
        b.color = base;
        b.box(-0.16f, 0.47f, -0.27f, 0.16f, 0.8f, -0.115f, BACKPACK);

        // left arm swings
        b.push();
        b.m.translate(-0.235f, 0.77f, 0).rotX(swing * 0.8f);
        b.color = mul(base, SHIRT_TINT[ch]);
        b.box(-0.055f, -0.15f, -0.055f, 0.055f, 0.02f, 0.055f, SHIRT);
        b.color = base;
        b.box(-0.05f, -0.33f, -0.05f, 0.05f, -0.15f, 0.05f, fur);
        b.pop();

        // right arm holds the flashlight
        b.push();
        float armRot = flashOn ? (float) (-Math.PI / 2) - aimPitch : -0.35f - swing * 0.5f;
        b.m.translate(0.235f, 0.77f, 0).rotX(armRot);
        b.color = mul(base, SHIRT_TINT[ch]);
        b.box(-0.055f, -0.15f, -0.055f, 0.055f, 0.02f, 0.055f, SHIRT);
        b.color = base;
        b.box(-0.05f, -0.33f, -0.05f, 0.05f, -0.15f, 0.05f, fur);
        b.box(-0.035f, -0.48f, -0.035f, 0.035f, -0.3f, 0.035f, METAL);
        if (flashOn) {
            b.emissive = 240;
            b.box(-0.03f, -0.49f, -0.03f, 0.03f, -0.48f, 0.03f, -1, LAMP_GLASS, -1, -1, -1, -1);
            b.emissive = prevEm;
        }
        b.pop();

        // head
        b.push();
        b.m.translate(0, 0.8f, 0).rotZ(downed ? 0 : (float) Math.sin(time * 1.3f + ch) * 0.04f);
        b.box(-0.25f, 0, -0.23f, 0.25f, 0.48f, 0.23f, fur, fur, fur, FACE_TILES[ch], fur, fur);
        switch (ch) {
            case 0 -> { // bunny ears
                for (int s = -1; s <= 1; s += 2) {
                    b.push();
                    b.m.translate(s * 0.11f, 0.46f, -0.02f).rotZ(s * (0.12f + 0.05f * (float) Math.sin(time * 2 + s)));
                    b.box(-0.055f, 0, -0.035f, 0.055f, 0.38f, 0.035f, fur);
                    b.pop();
                }
            }
            case 1 -> { // fox ears
                for (int s = -1; s <= 1; s += 2) {
                    b.box(s * 0.17f - 0.07f, 0.46f, -0.04f, s * 0.17f + 0.07f, 0.6f, 0.04f, fur);
                    b.box(s * 0.17f - 0.035f, 0.6f, -0.03f, s * 0.17f + 0.035f, 0.66f, 0.03f, SHOES);
                }
            }
            case 2 -> { // cat ears
                for (int s = -1; s <= 1; s += 2)
                    b.box(s * 0.17f - 0.06f, 0.46f, -0.04f, s * 0.17f + 0.06f, 0.58f, 0.04f, fur);
            }
            default -> { // frog: yellow rain hat
                b.color = mul(base, 0xFFE8C850);
                b.box(-0.29f, 0.46f, -0.27f, 0.29f, 0.5f, 0.3f, WHITE);
                b.box(-0.21f, 0.5f, -0.19f, 0.21f, 0.62f, 0.19f, WHITE);
                b.color = base;
            }
        }
        b.pop();
        // fox and cat tails
        if (ch == 1 || ch == 2) {
            b.push();
            b.m.translate(0, 0.42f, -0.13f).rotX(0.9f + (float) Math.sin(time * 3 + walk) * 0.15f);
            b.box(-0.05f, -0.03f, -0.36f, 0.05f, 0.07f, 0f, fur);
            if (ch == 1) b.box(-0.055f, -0.035f, -0.46f, 0.055f, 0.075f, -0.34f, FUR_CREAM);
            b.pop();
        }
        b.pop();
        b.color = prevColor;
        b.emissive = prevEm;
        b.bottomShade = prevShade;
    }

    /**
     * Mr. Toptyzhka (or his stone statue).
     *
     * @param walk   stop-motion walk phase
     * @param glow   red glint in the button eyes
     */
    public static void bear(MeshBuilder b, float x, float y, float z, float yaw, float scale, int poseSeed,
                            boolean moving, float walk, boolean stone, boolean glow) {
        int fur = stone ? STONE : FUR, face = stone ? STONE_FACE : BEAR_FACE;
        int belly = stone ? STONE : BEAR_BELLY, back = stone ? STONE : BEAR_BACK;
        Random r = new Random(poseSeed * 31L + 7);
        float headTilt = (r.nextFloat() - 0.5f) * 0.9f;
        float headTurn = (r.nextFloat() - 0.5f) * 0.6f;
        float armL = r.nextFloat() * 1.9f, armR = r.nextFloat() * 1.9f;
        float lean = r.nextFloat() * 0.22f;
        float legSwing = 0;
        if (moving) {
            float s = (float) Math.sin(walk);
            legSwing = s * 0.45f;
            armL = 1.25f + s * 0.15f;
            armR = 1.35f - s * 0.15f;
            lean = 0.18f;
            headTilt *= 0.4f;
        }
        int prevColor = b.color, prevEm = b.emissive;
        float prevShade = b.bottomShade;
        b.bottomShade = 0.7f;
        b.color = 0xFFFFFFFF;
        b.push();
        b.m.translate(x, y, z).rotY(yaw).scale(scale);
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.m.translate(s * 0.24f, 0.72f, 0).rotX(s * legSwing);
            b.box(-0.17f, -0.72f, -0.18f, 0.17f, 0, 0.18f, fur);
            b.box(-0.18f, -0.72f, -0.05f, 0.18f, -0.6f, 0.24f, fur);
            b.pop();
        }
        b.push();
        b.m.translate(0, 0.64f, 0).rotX(lean);
        b.box(-0.43f, 0, -0.3f, 0.43f, 0.88f, 0.3f, fur, fur, back, belly, fur, fur);
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.m.translate(s * 0.56f, 0.8f, 0).rotX(-(s < 0 ? armL : armR)).rotZ(s * 0.1f);
            b.box(-0.13f, -0.86f, -0.13f, 0.13f, 0.06f, 0.13f, fur);
            b.box(-0.15f, -1.0f, -0.15f, 0.15f, -0.82f, 0.15f, fur);
            b.pop();
        }
        b.push();
        b.m.translate(0, 0.86f, 0.03f).rotY(headTurn).rotZ(headTilt);
        b.box(-0.37f, 0, -0.31f, 0.37f, 0.66f, 0.31f, fur, fur, fur, face, fur, fur);
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * 0.3f - 0.12f, 0.56f, -0.08f, s * 0.3f + 0.12f, 0.8f, 0.06f, fur);
        }
        if (glow) {
            b.emissive = 240;
            b.color = 0xFFFF2A1E;
            for (int s = -1; s <= 1; s += 2) {
                float ex = s * 0.15f;
                b.box(ex - 0.035f, 0.385f, 0.312f, ex + 0.035f, 0.455f, 0.318f, -1, -1, -1, WHITE, -1, -1);
            }
            b.color = 0xFFFFFFFF;
            b.emissive = prevEm;
        }
        b.pop();
        b.pop();
        b.pop();
        b.color = prevColor;
        b.emissive = prevEm;
        b.bottomShade = prevShade;
    }

    /** World position of the bear's eyes (approximate, ignores pose) for glow sprites. */
    public static float eyeHeight() { return 1.93f; }

    static int mul(int a, int c) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int cr = (c >> 16) & 255, cg = (c >> 8) & 255, cb = c & 255;
        return 0xFF000000 | ((ar * cr / 255) << 16) | ((ag * cg / 255) << 8) | (ab * cb / 255);
    }
}
