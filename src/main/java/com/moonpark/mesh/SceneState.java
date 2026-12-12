package com.moonpark.mesh;

import com.moonpark.game.ParkLevel;
import com.moonpark.game.Sim;
import com.moonpark.game.SimPlayer;

/**
 * Everything the renderer needs for one frame, independent of the game engine:
 * interpolated positions, animation clocks, camera basis and the chosen lights.
 */
public final class SceneState {
    public static final int MAX_LIGHTS = 16, MAX_SPOTS = 4;

    public final ParkLevel level = ParkLevel.get();
    public Sim sim;
    public float time;

    // interpolated actors (render positions)
    public final float[] px = new float[4], py = new float[4], pz = new float[4];
    public final float[] bodyYaw = new float[4], aimYaw = new float[4], aimPitch = new float[4];
    public final float[] walkPhase = new float[4], walkAmount = new float[4];
    public float bearX, bearZ, bearYaw, bearWalk;
    public boolean bearHidden;

    // world animation
    public float carouselAngle, ferrisAngle, gateAnim;
    public int powerSteps;

    // camera
    public float camX, camY, camZ;
    public float rightX = 1, rightY, rightZ, upX, upY = 1, upZ;
    public float fwdX, fwdY, fwdZ = 1;

    // per-lamp brightness this frame
    public float[] lampLevel = new float[0];

    // shader light arrays
    public final float[] lightPos = new float[MAX_LIGHTS * 4];
    public final float[] lightCol = new float[MAX_LIGHTS * 4];
    public int lightCount;
    public final float[] spotPos = new float[MAX_SPOTS * 4];
    public final float[] spotDir = new float[MAX_SPOTS * 4];

    /** Advances world animation (call once per frame). */
    public void animate(float dt) {
        time += dt;
        powerSteps = sim.phase == Sim.PH_LOBBY ? 1 : sim.powerSteps();
        float carouselSpeed = powerSteps >= 4 ? 0.45f : 0.04f;
        carouselAngle += carouselSpeed * dt;
        ferrisAngle += (powerSteps >= 3 ? 0.06f : 0.012f) * dt;
        float g = sim.gateOpen ? 1 : 0;
        gateAnim += Math.signum(g - gateAnim) * Math.min(Math.abs(g - gateAnim), dt * 0.45f);
    }

    /** Brightness of every lamp, then picks the 16 most relevant for the shader. */
    public void computeLights() {
        int n = level.lamps.size();
        if (lampLevel.length != n) lampLevel = new float[n];
        for (int i = 0; i < n; i++) {
            ParkLevel.Lamp l = level.lamps.get(i);
            float on = l.group <= powerSteps ? 1f : 0f;
            if (l.group == 0) {
                // emergency lights: unsteady
                float f = noise(time * 9f + i * 3.7f);
                on *= f > 0.08f ? 0.8f + 0.2f * f : 0.2f;
            }
            if (on > 0 && !bearHidden) {
                float dx = l.x - bearX, dz = l.z - bearZ;
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < 11f) {
                    float f = noise(time * 17f + i * 11.3f);
                    float k = 1 - d / 11f;
                    if (f < 0.55f * k) on *= 0.05f;
                }
            }
            lampLevel[i] = on;
        }
        // choose lights near the camera
        lightCount = 0;
        boolean[] used = new boolean[n];
        for (int slot = 0; slot < MAX_LIGHTS; slot++) {
            int best = -1;
            float bestD = Float.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                if (used[i] || lampLevel[i] <= 0.02f) continue;
                ParkLevel.Lamp l = level.lamps.get(i);
                float dx = l.x - camX, dz = l.z - camZ, d = dx * dx + dz * dz - l.radius * l.radius;
                if (d < bestD) { bestD = d; best = i; }
            }
            if (best < 0) break;
            used[best] = true;
            ParkLevel.Lamp l = level.lamps.get(best);
            int o = lightCount * 4;
            lightPos[o] = l.x; lightPos[o + 1] = l.y; lightPos[o + 2] = l.z; lightPos[o + 3] = l.radius;
            float lv = lampLevel[best];
            lightCol[o] = l.r * lv; lightCol[o + 1] = l.g * lv; lightCol[o + 2] = l.b * lv; lightCol[o + 3] = 1;
            lightCount++;
        }
        // flashlights
        for (int i = 0; i < MAX_SPOTS; i++) {
            SimPlayer p = sim.players[i];
            int o = i * 4;
            boolean on = p.present && p.flashOn && !p.downed && !p.escaped;
            float[] hand = handPos(i);
            spotPos[o] = hand[0]; spotPos[o + 1] = hand[1]; spotPos[o + 2] = hand[2];
            // flicker when the battery is almost dead
            float power = 1f;
            if (on && p.battery < 0.15f) power = noise(time * 13f + i) > 0.3f ? 1f : 0.2f;
            spotPos[o + 3] = on ? power : 0;
            float cp = (float) Math.cos(aimPitch[i]);
            spotDir[o] = (float) Math.sin(aimYaw[i]) * cp;
            spotDir[o + 1] = (float) Math.sin(aimPitch[i]);
            spotDir[o + 2] = (float) Math.cos(aimYaw[i]) * cp;
            spotDir[o + 3] = 0;
        }
    }

    /** World position of a kid's flashlight. */
    public float[] handPos(int i) {
        float yaw = bodyYaw[i];
        float s = (float) Math.sin(yaw), c = (float) Math.cos(yaw);
        // right side of the body: right vector = (-cos, 0, sin)
        float x = px[i] - c * 0.24f + s * 0.32f;
        float z = pz[i] + s * 0.24f + c * 0.32f;
        return new float[]{x, py[i] + 0.72f, z};
    }

    /** Smooth pseudo-random 0..1 signal. */
    public static float noise(float t) {
        int i = (int) Math.floor(t);
        float f = t - i;
        float a = hash(i), b = hash(i + 1);
        f = f * f * (3 - 2 * f);
        return a + (b - a) * f;
    }

    public static float hash(int n) {
        n = (n << 13) ^ n;
        n = n * (n * n * 15731 + 789221) + 1376312589;
        return ((n & 0x7fffffff) / (float) 0x7fffffff);
    }
}
