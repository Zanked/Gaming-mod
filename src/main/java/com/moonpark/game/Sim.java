package com.moonpark.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The whole co-op game. Runs on the logical server at 20 ticks per second; clients keep
 * a mirror instance filled from network snapshots (see {@link StateCodec}).
 */
public final class Sim {
    public static final int MAX_PLAYERS = 4;
    public static final float DT = 0.05f;

    public static final int PH_LOBBY = 0, PH_PLAYING = 1, PH_WON = 2, PH_LOST = 3;
    public static final int LOSE_CAUGHT = 0, LOSE_DAWN = 1;

    /** In-game minutes per real second: 6 hours (00:00 -> 06:00) last 9 minutes. */
    public static final float CLOCK_SPEED = 360f / 540f;

    // event types
    public static final int E_JOIN = 1, E_LEAVE = 2, E_START = 3, E_FUSE = 4, E_BATTERY = 5, E_DEPOSIT = 6,
            E_GATE = 7, E_CAUGHT = 8, E_DOWNED = 9, E_REVIVED = 10, E_ESCAPED = 11, E_WON = 12, E_LOST = 13,
            E_TELEPORT = 14, E_SPOTTED = 15, E_HOUR = 16, E_FULL = 17, E_BEAR_WAKE = 18;

    public static final class Event {
        public final int type, slot, other;
        public final float x, z, w;

        public Event(int type, int slot, int other, float x, float z, float w) {
            this.type = type; this.slot = slot; this.other = other; this.x = x; this.z = z; this.w = w;
        }
    }

    public static final class Bear {
        public float x, z, yaw;
        public boolean lit, moving;
        public float stun;
        public int poseSeed;
        public float unlitTime;
        List<float[]> path;
        int pathIndex;
        float repath;
        int target = -1;
    }

    public final ParkLevel level = ParkLevel.get();
    private PathGrid grid;               // server only (lazy)
    private final Random rng = new Random();

    public int phase = PH_LOBBY;
    public int night = 1;
    public float clock;                  // minutes after midnight
    public float phaseTimer;
    public int loseReason;
    public int fusesNeeded = 4, fusesDeposited;
    public boolean gateOpen;
    public int fuseMask, batteryMask;
    public final SimPlayer[] players = new SimPlayer[MAX_PLAYERS];
    public final Bear bear = new Bear();
    public final List<Event> events = new ArrayList<>();
    private int lastHour;

    public Sim() {
        for (int i = 0; i < MAX_PLAYERS; i++) players[i] = new SimPlayer();
        placeBearForLobby();
    }

    // ------------------------------------------------------------------ session management

    public int playerCount() {
        int n = 0;
        for (SimPlayer p : players) if (p.present) n++;
        return n;
    }

    public int slotOf(long most, long least) {
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (p.present && p.ownerMost == most && p.ownerLeast == least) return i;
        }
        return -1;
    }

    /** Adds a player and returns the slot, or -1 when the park is full. */
    public int join(long most, long least, String name, long console) {
        int existing = slotOf(most, least);
        if (existing >= 0) {
            players[existing].console = console;
            return existing;
        }
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (p.present) continue;
            p.present = true;
            p.ownerMost = most; p.ownerLeast = least;
            p.name = name; p.console = console;
            p.resetForNight();
            float[] s = level.playerSpawns[i];
            p.x = s[0]; p.y = 0; p.z = s[1]; p.yaw = (float) (Math.PI / 2); p.pitch = 0;
            events.add(new Event(E_JOIN, i, 0, 0, 0, 0));
            events.add(new Event(E_TELEPORT, i, 0, p.x, p.z, p.yaw));
            return i;
        }
        return -1;
    }

    public void leave(int slot) {
        if (slot < 0 || slot >= MAX_PLAYERS || !players[slot].present) return;
        players[slot].present = false;
        events.add(new Event(E_LEAVE, slot, 0, 0, 0, 0));
        if (playerCount() == 0) toLobby(false);
    }

    public void input(int slot, float x, float y, float z, float yaw, float pitch, int flags) {
        if (slot < 0 || slot >= MAX_PLAYERS) return;
        SimPlayer p = players[slot];
        if (!p.present) return;
        if (!p.downed && !p.escaped) {
            // trust the client but refuse teleports (anti-cheat-lite / stale packets after a reset)
            float dx = x - p.x, dz = z - p.z;
            if (dx * dx + dz * dz < 6 * 6) {
                p.x = x; p.y = y; p.z = z;
            }
        }
        p.yaw = yaw; p.pitch = pitch;
        p.flashRequested = (flags & SimPlayer.F_FLASH) != 0;
        p.running = (flags & SimPlayer.F_RUN) != 0;
        p.interact = (flags & SimPlayer.F_INTERACT) != 0;
        p.moving = (flags & SimPlayer.F_MOVING) != 0;
    }

    public void requestStart() {
        if (phase == PH_LOBBY && playerCount() > 0) startNight();
    }

    // ------------------------------------------------------------------ flow

    private void startNight() {
        phase = PH_PLAYING;
        clock = 0; lastHour = 0; phaseTimer = 0;
        fusesNeeded = Math.min(4 + (night - 1), 7);
        fusesDeposited = 0;
        gateOpen = false;
        // choose fuse spots: needed + 2 spares
        fuseMask = 0;
        int want = Math.min(fusesNeeded + 2, level.fuseSpots.length);
        while (Integer.bitCount(fuseMask) < want) fuseMask |= 1 << rng.nextInt(level.fuseSpots.length);
        batteryMask = (1 << level.batterySpots.length) - 1;
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (!p.present) continue;
            p.resetForNight();
            float[] s = level.playerSpawns[i];
            p.x = s[0]; p.z = s[1]; p.yaw = (float) (Math.PI / 2);
            events.add(new Event(E_TELEPORT, i, 0, p.x, p.z, p.yaw));
        }
        float[] sp = farthestBearSpot();
        bear.x = sp[0]; bear.z = sp[1];
        bear.stun = 7f;
        bear.lit = false; bear.moving = false;
        bear.path = null; bear.unlitTime = 0;
        bear.poseSeed = rng.nextInt(1 << 16);
        events.add(new Event(E_START, -1, night, 0, 0, 0));
    }

    private void toLobby(boolean advanceNight) {
        if (advanceNight) night = Math.min(night + 1, 9);
        phase = PH_LOBBY;
        phaseTimer = 0;
        gateOpen = false;
        fusesDeposited = 0;
        fuseMask = 0;
        batteryMask = 0;
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (!p.present) continue;
            p.resetForNight();
            float[] s = level.playerSpawns[i];
            p.x = s[0]; p.z = s[1]; p.yaw = (float) (Math.PI / 2);
            events.add(new Event(E_TELEPORT, i, 0, p.x, p.z, p.yaw));
        }
        placeBearForLobby();
    }

    private void placeBearForLobby() {
        bear.x = level.lobbyBear[0]; bear.z = level.lobbyBear[1]; bear.yaw = level.lobbyBear[2];
        bear.lit = false; bear.moving = false; bear.stun = 0; bear.path = null;
    }

    public PathGrid grid() {
        if (grid == null) grid = new PathGrid(level, 0.55f);
        return grid;
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        switch (phase) {
            case PH_LOBBY -> tickLobby();
            case PH_PLAYING -> tickPlaying();
            default -> {
                phaseTimer += DT;
                bear.moving = false;
                if (phaseTimer > 8f) toLobby(phase == PH_WON);
            }
        }
    }

    private void tickLobby() {
        for (SimPlayer p : players) {
            if (!p.present) continue;
            p.flashOn = p.flashRequested;
            p.battery = 1f;
        }
    }

    private void tickPlaying() {
        if (playerCount() == 0) { toLobby(false); return; }
        clock += DT * CLOCK_SPEED;
        int hour = (int) (clock / 60f);
        if (hour != lastHour) {
            lastHour = hour;
            if (hour < 6) events.add(new Event(E_HOUR, -1, hour, 0, 0, 0));
        }
        for (int i = 0; i < MAX_PLAYERS; i++) tickPlayer(i);
        tickBear();
        checkEnd();
    }

    private void tickPlayer(int i) {
        SimPlayer p = players[i];
        if (!p.present) return;
        boolean pressed = p.interact && !p.prevInteract;
        p.prevInteract = p.interact;
        if (p.invuln > 0) p.invuln -= DT;
        if (p.downed || p.escaped) { p.flashOn = false; return; }

        // flashlight
        p.flashOn = p.flashRequested && p.battery > 0;
        if (p.flashOn) p.battery = Math.max(0, p.battery - DT / 100f);

        // stamina (mirrors the client so the HUD stays honest)
        if (p.running && p.moving) p.stamina = Math.max(0, p.stamina - DT / 4.0f);
        else p.stamina = Math.min(1, p.stamina + DT / 6.0f);

        // escape
        if (gateOpen && p.z > ParkLevel.EXIT_Z) {
            p.escaped = true;
            events.add(new Event(E_ESCAPED, i, 0, p.x, p.z, 0));
            return;
        }

        if (pressed) {
            float gdx = p.x - ParkLevel.GEN_X, gdz = p.z - ParkLevel.GEN_Z;
            if (p.carried > 0 && gdx * gdx + gdz * gdz < ParkLevel.GEN_RADIUS * ParkLevel.GEN_RADIUS) {
                int before = powerSteps();
                fusesDeposited = Math.min(fusesNeeded, fusesDeposited + p.carried);
                events.add(new Event(E_DEPOSIT, i, p.carried, ParkLevel.GEN_X, ParkLevel.GEN_Z, powerSteps() - before));
                p.carried = 0;
                if (fusesDeposited >= fusesNeeded && !gateOpen) {
                    gateOpen = true;
                    bear.stun = Math.min(bear.stun, 1.5f);
                    events.add(new Event(E_GATE, i, 0, 0, ParkLevel.GATE_Z, 0));
                }
            } else {
                int fs = nearestSpot(level.fuseSpots, fuseMask, p.x, p.z, 1.8f);
                if (fs >= 0) {
                    fuseMask &= ~(1 << fs);
                    p.carried++;
                    events.add(new Event(E_FUSE, i, fs, level.fuseSpots[fs][0], level.fuseSpots[fs][1], 0));
                } else {
                    int bs = nearestSpot(level.batterySpots, batteryMask, p.x, p.z, 1.8f);
                    if (bs >= 0) {
                        batteryMask &= ~(1 << bs);
                        p.battery = Math.min(1f, p.battery + 0.6f);
                        events.add(new Event(E_BATTERY, i, bs, level.batterySpots[bs][0], level.batterySpots[bs][1], 0));
                    }
                }
            }
        }
        // revive a downed friend by holding interact
        if (p.interact) {
            for (int j = 0; j < MAX_PLAYERS; j++) {
                SimPlayer o = players[j];
                if (j == i || !o.present || !o.downed) continue;
                float dx = o.x - p.x, dz = o.z - p.z;
                if (dx * dx + dz * dz < 1.9f * 1.9f) {
                    o.revive += DT / 2.5f;
                    if (o.revive >= 1f) {
                        o.downed = false; o.revive = 0; o.hearts = 1; o.invuln = 3f;
                        events.add(new Event(E_REVIVED, j, i, o.x, o.z, 0));
                    }
                    break;
                }
            }
        }
    }

    /** Lamps switch on in POWER_STEPS groups as fuses come in. */
    public int powerSteps() {
        if (gateOpen) return ParkLevel.POWER_STEPS;
        return (int) Math.floor(fusesDeposited * (ParkLevel.POWER_STEPS - 1) / (float) Math.max(1, fusesNeeded));
    }

    private int nearestSpot(float[][] spots, int mask, float x, float z, float radius) {
        int best = -1;
        float bestD = radius * radius;
        for (int s = 0; s < spots.length; s++) {
            if ((mask & (1 << s)) == 0) continue;
            float dx = spots[s][0] - x, dz = spots[s][1] - z, d = dx * dx + dz * dz;
            if (d < bestD) { bestD = d; best = s; }
        }
        return best;
    }

    public float bearSpeed() {
        float s = 2.45f + 0.22f * (night - 1) + 0.18f * fusesDeposited;
        if (gateOpen) s = 4.35f + 0.1f * (night - 1);
        return Math.min(s, 4.9f);
    }

    private void tickBear() {
        Bear b = bear;
        // --- is anyone shining a flashlight at him?
        boolean lit = false;
        int litBy = -1;
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (!p.active() || !p.flashOn) continue;
            if (isLitBy(p)) {
                lit = true;
                if (litBy < 0) litBy = i;
                // staring at him eats the battery: one kid can't hold him forever
                p.battery = Math.max(0, p.battery - DT / 45f);
            }
        }
        if (lit && !b.lit) {
            b.poseSeed = rng.nextInt(1 << 16);
            if (b.unlitTime > 2.5f) events.add(new Event(E_SPOTTED, litBy, 0, b.x, b.z, 0));
        }
        b.lit = lit;
        b.unlitTime = lit ? 0 : b.unlitTime + DT;

        if (b.stun > 0) {
            float before = b.stun;
            b.stun -= DT;
            b.moving = false;
            if (before > 0 && b.stun <= 0) events.add(new Event(E_BEAR_WAKE, -1, 0, b.x, b.z, 0));
            return;
        }
        if (lit) { b.moving = false; return; }

        // --- hunt the nearest kid
        int target = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (!p.active()) continue;
            float dx = p.x - b.x, dz = p.z - b.z, d = dx * dx + dz * dz;
            if (d < bestD) { bestD = d; target = i; }
        }
        if (target < 0) { b.moving = false; return; }
        SimPlayer tp = players[target];
        float dist = (float) Math.sqrt(bestD);

        b.repath -= DT;
        if (b.path == null || b.repath <= 0 || b.target != target) {
            b.path = grid().find(b.x, b.z, tp.x, tp.z, gateOpen, 9000);
            b.pathIndex = 0;
            b.repath = dist < 8 ? 0.2f : 0.45f;
            b.target = target;
        }
        float speed = bearSpeed();
        if (dist > 24) speed *= 1.6f;   // he catches up unseen in the fog
        float step = speed * DT;
        float mx = 0, mz = 0;
        if (dist < 2.2f && Physics.lineOfSight(b.x, b.z, tp.x, tp.z, level.boxes)) {
            mx = tp.x - b.x; mz = tp.z - b.z;
        } else if (b.path != null && b.pathIndex < b.path.size()) {
            float[] wp = b.path.get(b.pathIndex);
            mx = wp[0] - b.x; mz = wp[1] - b.z;
            if (mx * mx + mz * mz < 0.3f * 0.3f) {
                b.pathIndex++;
                if (b.pathIndex < b.path.size()) {
                    wp = b.path.get(b.pathIndex);
                    mx = wp[0] - b.x; mz = wp[1] - b.z;
                }
            }
        }
        float ml = (float) Math.sqrt(mx * mx + mz * mz);
        if (ml > 1e-4f) {
            float s = Math.min(step, ml) / ml;
            float[] pos = {b.x + mx * s, b.z + mz * s};
            Physics.collide(pos, 0.5f, level.boxes, gateOpen);
            b.x = pos[0]; b.z = pos[1];
            float targetYaw = (float) Math.atan2(mx, mz);
            b.yaw = approachAngle(b.yaw, targetYaw, 10f * DT);
            b.moving = true;
        } else {
            b.moving = false;
        }

        // --- catch
        for (int i = 0; i < MAX_PLAYERS; i++) {
            SimPlayer p = players[i];
            if (!p.active() || p.invuln > 0) continue;
            float dx = p.x - b.x, dz = p.z - b.z;
            if (dx * dx + dz * dz < 1.1f * 1.1f) { catchPlayer(i); break; }
        }
    }

    public boolean isLitBy(SimPlayer p) {
        float ex = p.x, ey = p.y + 1.25f, ez = p.z;
        float dx = bear.x - ex, dy = 1.5f - ey, dz = bear.z - ez;
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d > 17f || d < 1e-3f) return false;
        float cos = (dx * p.lookX() + dy * p.lookY() + dz * p.lookZ()) / d;
        double ang = Math.acos(Math.max(-1, Math.min(1, cos)));
        double allowed = Math.toRadians(17) + Math.atan(0.9 / d);
        if (ang > allowed) return false;
        return Physics.lineOfSight(ex, ez, bear.x, bear.z, level.boxes);
    }

    private void catchPlayer(int i) {
        SimPlayer p = players[i];
        p.hearts--;
        p.invuln = 3f;
        events.add(new Event(E_CAUGHT, i, p.hearts, bear.x, bear.z, 0));
        if (p.hearts <= 0) {
            p.downed = true;
            p.revive = 0;
            p.flashOn = false;
            // fuses fall out of the backpack and roll back into the dark
            for (int c = 0; c < p.carried; c++) {
                int free = ~fuseMask & ((1 << level.fuseSpots.length) - 1);
                if (free == 0) break;
                int pick;
                do { pick = rng.nextInt(level.fuseSpots.length); } while ((free & (1 << pick)) == 0);
                fuseMask |= 1 << pick;
            }
            p.carried = 0;
            events.add(new Event(E_DOWNED, i, 0, p.x, p.z, 0));
        }
        float[] sp = farthestBearSpot();
        bear.x = sp[0]; bear.z = sp[1];
        bear.stun = 3.5f;
        bear.path = null;
        bear.moving = false;
        bear.poseSeed = rng.nextInt(1 << 16);
    }

    private float[] farthestBearSpot() {
        float[] best = level.bearSpawns[0];
        float bestD = -1;
        for (float[] s : level.bearSpawns) {
            float minD = Float.MAX_VALUE;
            for (SimPlayer p : players) {
                if (!p.present || p.escaped) continue;
                float dx = p.x - s[0], dz = p.z - s[1];
                minD = Math.min(minD, dx * dx + dz * dz);
            }
            // a bit of randomness so he doesn't always appear in the same corner
            minD *= 0.75f + rng.nextFloat() * 0.5f;
            if (minD > bestD) { bestD = minD; best = s; }
        }
        return best;
    }

    private void checkEnd() {
        int active = 0, escaped = 0;
        for (SimPlayer p : players) {
            if (!p.present) continue;
            if (p.escaped) escaped++;
            else if (!p.downed) active++;
        }
        if (active == 0) {
            if (escaped > 0) {
                phase = PH_WON; phaseTimer = 0;
                events.add(new Event(E_WON, -1, escaped, 0, 0, 0));
            } else {
                phase = PH_LOST; phaseTimer = 0; loseReason = LOSE_CAUGHT;
                events.add(new Event(E_LOST, -1, LOSE_CAUGHT, 0, 0, 0));
            }
        } else if (clock >= 360f) {
            phase = PH_LOST; phaseTimer = 0; loseReason = LOSE_DAWN;
            events.add(new Event(E_LOST, -1, LOSE_DAWN, 0, 0, 0));
        }
    }

    static float approachAngle(float a, float target, float maxStep) {
        float d = (float) Math.atan2(Math.sin(target - a), Math.cos(target - a));
        if (Math.abs(d) <= maxStep) return target;
        return a + Math.signum(d) * maxStep;
    }
}
