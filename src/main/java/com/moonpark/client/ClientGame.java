package com.moonpark.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.moonpark.game.ParkLevel;
import com.moonpark.game.Physics;
import com.moonpark.game.Sim;
import com.moonpark.game.SimPlayer;
import com.moonpark.game.StateCodec;
import com.moonpark.mesh.CameraRig;
import com.moonpark.mesh.SceneState;
import com.moonpark.net.Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Client side of the park: mirror of the server sim, local prediction, interpolation, effects and audio. */
public final class ClientGame {
    private ClientGame() {}

    public static final Sim mirror = new Sim();
    public static final SceneState scene = new SceneState();
    public static final CameraRig mainRig = new CameraRig();
    static {
        scene.sim = mirror;
    }

    public static int localSlot = -1;
    public static boolean screenOpen;
    static boolean full;
    static BlockPos console;
    static long lastStateMs;
    static long joinMs;
    static final String[] names = new String[Sim.MAX_PLAYERS];

    // local, client-predicted kid
    static float lx, lz, lyaw, lpitch = -0.1f, bodyYaw, stamina = 1f, walkPhase, walkAmount;
    static boolean flashReq, interactLatch, interactHeld, running, moving, exhausted;
    private static double lastCursorX, lastCursorY;
    private static boolean cursorInit;

    // remote interpolation
    private static final boolean[] initRemote = new boolean[Sim.MAX_PLAYERS];
    private static float bearWalkAcc;
    private static int bearFrame;
    private static boolean bearInit;

    // feedback
    static float jumpscare = -1f, jsX, jsZ, jsYaw;
    static int jsSeed;
    static float flash, flashR = 0.7f, flashG, flashB;
    static float noiseBurst, noise;
    static String banner = "", bannerSub = "";
    static float bannerT;
    static final ArrayDeque<Object[]> feed = new ArrayDeque<>();
    static int spectating = -1;

    // audio timers
    private static float heartbeatT, musicT, ambientT = 15f;
    private static int musicIdx;
    private static float lastStepPhase;
    private static final Random rng = new Random();
    private static final int[] MELODY = {12, 15, 19, 24, 22, 19, 15, 17, 19, 15, 12, 10, 12, 15, 7, 12, 10, 12, 15, 14, 12, 10, 7, 12};

    private static long lastFrameNanos;
    public static float time;

    // ------------------------------------------------------------------ session

    static void openSession(BlockPos pos) {
        screenOpen = true;
        console = pos;
        localSlot = -1;
        full = false;
        joinMs = System.currentTimeMillis();
        flashReq = false;
        cursorInit = false;
        jumpscare = -1;
        banner = ""; bannerT = 0;
        PacketDistributor.sendToServer(new Network.Join(pos));
    }

    static void closeSession() {
        if (screenOpen) PacketDistributor.sendToServer(new Network.Leave());
        screenOpen = false;
        localSlot = -1;
        console = null;
    }

    public static void reset() {
        screenOpen = false;
        localSlot = -1;
        for (SimPlayer p : mirror.players) p.present = false;
        mirror.phase = Sim.PH_LOBBY;
        lastStateMs = 0;
    }

    static boolean active() {
        return screenOpen && localSlot >= 0 && mirror.players[localSlot].present;
    }

    static SimPlayer me() {
        return localSlot >= 0 ? mirror.players[localSlot] : null;
    }

    public static boolean hasRecentState() {
        return System.currentTimeMillis() - lastStateMs < 3000;
    }

    static String who(int slot) {
        if (slot < 0 || slot >= Sim.MAX_PLAYERS) return "?";
        String n = names[slot] == null ? "?" : names[slot];
        return SimPlayer.CHARACTER_NAMES[slot] + " (" + n + ")";
    }

    // ------------------------------------------------------------------ network in

    public static void onState(int slot, byte[] data) {
        int prevPhase = mirror.phase;
        List<Sim.Event> events = StateCodec.decode(data, mirror);
        lastStateMs = System.currentTimeMillis();
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) if (mirror.players[i].present) names[i] = mirror.players[i].name;
        if (!screenOpen) return;
        if (slot == -2) {
            full = true;
            showBanner("ПАРК ЗАПОЛНЕН", "Уже играют четверо. Посмотри на их телевизоры!");
            return;
        }
        if (slot >= 0 && localSlot != slot) {
            localSlot = slot;
            SimPlayer p = mirror.players[slot];
            lx = p.x; lz = p.z; lyaw = p.yaw; bodyYaw = p.yaw;
        }
        if (slot < 0) localSlot = -1;
        for (Sim.Event e : events) handle(e);
        if (prevPhase != mirror.phase && mirror.phase == Sim.PH_LOBBY) jumpscare = -1;
    }

    private static void handle(Sim.Event e) {
        boolean mine = e.slot == localSlot && localSlot >= 0;
        switch (e.type) {
            case Sim.E_TELEPORT -> {
                if (mine) { lx = e.x; lz = e.z; lyaw = e.w; bodyYaw = e.w; lpitch = -0.1f; }
                if (e.slot >= 0) initRemote[e.slot] = false;
            }
            case Sim.E_JOIN -> {
                if (!mine) feed(who(e.slot) + " заходит в парк");
                Sfx.ui(SoundEvents.UI_BUTTON_CLICK, 0.6f, 0.5f);
            }
            case Sim.E_LEAVE -> feed(who(e.slot) + " уходит");
            case Sim.E_START -> {
                showBanner("НОЧЬ " + e.other, "Найдите " + mirror.fusesNeeded + " предохранит. и отнесите к генератору у колеса обозрения");
                Sfx.ui(SoundEvents.BELL_BLOCK, 0.6f, 1f);
                noiseBurst = 0.8f;
                bearInit = false;
            }
            case Sim.E_FUSE -> {
                if (mine) {
                    Sfx.ui(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3f, 1f);
                    Sfx.ui(SoundEvents.ITEM_PICKUP, 0.9f, 0.6f);
                }
                feed(SimPlayer.CHARACTER_NAMES[Math.max(0, e.slot)] + ": найден предохранитель");
            }
            case Sim.E_BATTERY -> {
                if (mine) Sfx.ui(SoundEvents.ITEM_PICKUP, 0.7f, 0.8f);
            }
            case Sim.E_DEPOSIT -> {
                Sfx.at(SoundEvents.BEACON_POWER_SELECT, mainRig, ParkLevel.GEN_X, 1f, ParkLevel.GEN_Z, 1.2f, 0.8f);
                feed("Генератор: " + mirror.fusesDeposited + " / " + mirror.fusesNeeded);
                if (e.w > 0) {
                    Sfx.ui(SoundEvents.COPPER_BULB_TURN_ON, 0.7f, 0.8f);
                    showBanner("", "Где-то в парке загораются фонари...");
                }
            }
            case Sim.E_GATE -> {
                showBanner("ВОРОТА ОТКРЫТЫ!", "Бегите к выходу. Мишка в ярости");
                Sfx.ui(SoundEvents.IRON_DOOR_OPEN, 0.6f, 1f);
                Sfx.ui(SoundEvents.BEACON_ACTIVATE, 0.8f, 1f);
                Sfx.at(SoundEvents.WARDEN_ROAR, mainRig, mirror.bear.x, 2f, mirror.bear.z, 2f, 0.8f);
                noiseBurst = 1f;
            }
            case Sim.E_CAUGHT -> {
                if (mine) {
                    jumpscare = 0;
                    jsX = e.x; jsZ = e.z;
                    jsYaw = (float) Math.atan2(lx - e.x, lz - e.z);
                    jsSeed = rng.nextInt(1 << 16);
                    flash = 0.75f; flashR = 0.6f; flashG = 0.02f; flashB = 0.02f;
                    noiseBurst = 1.4f;
                    Sfx.ui(SoundEvents.ELDER_GUARDIAN_CURSE, 0.8f, 1f);
                    Sfx.ui(SoundEvents.WARDEN_ROAR, 1.5f, 0.9f);
                } else {
                    feed("Мишка поймал: " + who(e.slot));
                    Sfx.at(SoundEvents.PLAYER_HURT, mainRig, e.x, 1f, e.z, 1f, 1.5f);
                }
            }
            case Sim.E_DOWNED -> {
                feed(who(e.slot) + " стал плюшевой игрушкой! Подними: держи E рядом");
                if (mine) showBanner("ТЫ — ИГРУШКА", "Друзья могут поднять тебя (держат E рядом)");
            }
            case Sim.E_REVIVED -> {
                feed(who(e.slot) + " снова на ногах");
                Sfx.ui(SoundEvents.PLAYER_LEVELUP, 1.4f, 0.6f);
            }
            case Sim.E_ESCAPED -> {
                feed(who(e.slot) + " выбрался из парка!");
                if (mine) showBanner("ТЫ СБЕЖАЛ", "Смотри, как бегут остальные...");
            }
            case Sim.E_WON -> {
                showBanner("ВЫ СБЕЖАЛИ", "Ночь " + mirror.night + " пройдена. Дальше будет страшнее");
                Sfx.ui(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
            case Sim.E_LOST -> {
                if (e.other == Sim.LOSE_DAWN) showBanner("6:00 AM", "Парк закрылся. Навсегда.");
                else showBanner("ВСЕ СТАЛИ ИГРУШКАМИ", "Мишка собрал новую коллекцию");
                Sfx.ui(SoundEvents.BEACON_DEACTIVATE, 0.5f, 1f);
                noiseBurst = 1.2f;
            }
            case Sim.E_SPOTTED -> {
                if (mine) {
                    Sfx.ui(SoundEvents.ENDERMAN_STARE, 0.7f, 0.5f);
                    noiseBurst = Math.max(noiseBurst, 0.45f);
                }
            }
            case Sim.E_HOUR -> {
                Sfx.ui(SoundEvents.BELL_BLOCK, 0.5f, 0.7f);
                feed(e.other + ":00 AM");
            }
            case Sim.E_BEAR_WAKE -> {
                musicT = 0;
                if (mirror.phase == Sim.PH_PLAYING) feed("Где-то заиграла музыкальная шкатулка...");
            }
            default -> {}
        }
    }

    static void showBanner(String title, String sub) {
        banner = title;
        bannerSub = sub;
        bannerT = 5f;
    }

    static void feed(String s) {
        feed.addLast(new Object[]{s, 7f});
        while (feed.size() > 6) feed.removeFirst();
    }

    // ------------------------------------------------------------------ network out (20 Hz)

    public static void tick() {
        if (!active()) return;
        int flags = 0;
        if (flashReq) flags |= SimPlayer.F_FLASH;
        if (running) flags |= SimPlayer.F_RUN;
        if (interactHeld || interactLatch) flags |= SimPlayer.F_INTERACT;
        if (moving) flags |= SimPlayer.F_MOVING;
        interactLatch = false;
        PacketDistributor.sendToServer(new Network.Input(lx, 0, lz, lyaw, lpitch + 0.12f, flags));
    }

    // ------------------------------------------------------------------ input from GameScreen

    static void toggleFlash() {
        SimPlayer me = me();
        if (me == null || me.downed || me.escaped) return;
        flashReq = !flashReq;
        Sfx.ui(SoundEvents.STONE_BUTTON_CLICK_ON, flashReq ? 1.6f : 1.2f, 0.4f);
    }

    static void pressInteract() {
        interactLatch = true;
    }

    static void requestStart() {
        if (active() && mirror.phase == Sim.PH_LOBBY) PacketDistributor.sendToServer(new Network.Start());
    }

    // ------------------------------------------------------------------ per frame

    /** Called at the start of every rendered frame. */
    public static void frame() {
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0.016f : Math.min(0.1f, (now - lastFrameNanos) / 1e9f);
        lastFrameNanos = now;
        time += dt;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        if (screenOpen && localSlot >= 0 && mc.screen instanceof GameScreen) updateLocal(mc, dt);
        else cursorInit = false;
        interpolate(dt);
        scene.time = time;
        scene.animate(dt);
        updateMainCamera(dt);
        mainRig.applyTo(scene);
        scene.computeLights();
        if (screenOpen) audio(dt);
        effects(dt);
    }

    private static boolean keyDown(long window, KeyMapping km, int fallback) {
        InputConstants.Key k = km.getKey();
        if (k.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(window, k.getValue())) return true;
        return fallback >= 0 && InputConstants.isKeyDown(window, fallback);
    }

    private static void updateLocal(Minecraft mc, float dt) {
        long window = mc.getWindow().getWindow();
        SimPlayer me = mirror.players[localSlot];

        // mouse look
        double[] cx = new double[1], cy = new double[1];
        GLFW.glfwGetCursorPos(window, cx, cy);
        if (cursorInit) {
            double s = mc.options.sensitivity().get() * 0.6 + 0.2;
            double k = s * s * s * 8.0 * 0.15 * Math.PI / 180.0;
            float dx = (float) ((cx[0] - lastCursorX) * k), dy = (float) ((cy[0] - lastCursorY) * k);
            if (mc.options.invertYMouse().get()) dy = -dy;
            if (jumpscare < 0) {
                lyaw -= dx;
                lpitch = Physics.clamp(lpitch - dy, -1.05f, 0.85f);
            }
        }
        lastCursorX = cx[0];
        lastCursorY = cy[0];
        cursorInit = true;

        boolean canMove = (mirror.phase == Sim.PH_LOBBY || mirror.phase == Sim.PH_PLAYING)
                && !me.downed && !me.escaped && jumpscare < 0;
        float f = 0, st = 0;
        if (canMove) {
            if (keyDown(window, mc.options.keyUp, GLFW.GLFW_KEY_UP)) f += 1;
            if (keyDown(window, mc.options.keyDown, GLFW.GLFW_KEY_DOWN)) f -= 1;
            if (keyDown(window, mc.options.keyRight, GLFW.GLFW_KEY_RIGHT)) st += 1;
            if (keyDown(window, mc.options.keyLeft, GLFW.GLFW_KEY_LEFT)) st -= 1;
        }
        interactHeld = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_E);
        boolean runKey = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) || keyDown(window, mc.options.keySprint, -1);

        float fx = (float) Math.sin(lyaw), fz = (float) Math.cos(lyaw);
        float rx = -(float) Math.cos(lyaw), rz = (float) Math.sin(lyaw);
        float mx = fx * f + rx * st, mz = fz * f + rz * st;
        float len = (float) Math.sqrt(mx * mx + mz * mz);
        moving = len > 0.01f;
        if (stamina <= 0.01f) exhausted = true;
        if (exhausted && (stamina > 0.35f || !runKey)) exhausted = stamina < 0.35f && runKey;
        running = moving && runKey && !exhausted && stamina > 0;
        float speed = running ? 5.2f : 3.0f;
        if (running) stamina = Math.max(0, stamina - dt / 4f);
        else stamina = Math.min(1, stamina + dt / 6f);

        if (moving) {
            float[] pos = {lx + mx / len * speed * dt, lz + mz / len * speed * dt};
            Physics.collide(pos, 0.32f, mirror.level.boxes, mirror.gateOpen);
            lx = pos[0];
            lz = pos[1];
            walkPhase += dt * speed * 2.4f;
            float targetYaw = flashReq ? lyaw : (float) Math.atan2(mx, mz);
            bodyYaw = approachAngle(bodyYaw, targetYaw, dt * 10f);
        } else if (flashReq) {
            bodyYaw = approachAngle(bodyYaw, lyaw, dt * 8f);
        }
        float wantAmt = moving ? (running ? 1.35f : 1f) : 0f;
        walkAmount += (wantAmt - walkAmount) * Math.min(1f, dt * 10f);

        // footsteps
        if (moving && Math.floor(walkPhase / Math.PI) != Math.floor(lastStepPhase / Math.PI)) {
            int g = mirror.level.groundAt(lx, lz);
            var ev = switch (g) {
                case ParkLevel.G_GRASS -> SoundEvents.GRASS_STEP;
                case ParkLevel.G_SAND -> SoundEvents.SAND_STEP;
                case ParkLevel.G_DIRT -> SoundEvents.GRAVEL_STEP;
                default -> SoundEvents.STONE_STEP;
            };
            Sfx.ui(ev, 0.9f + rng.nextFloat() * 0.2f, running ? 0.22f : 0.12f);
        }
        lastStepPhase = walkPhase;
    }

    private static void interpolate(float dt) {
        SceneState s = scene;
        float k = 1f - (float) Math.exp(-dt * 12f);
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            SimPlayer p = mirror.players[i];
            if (!p.present) { initRemote[i] = false; continue; }
            if (i == localSlot && screenOpen) {
                s.px[i] = lx; s.py[i] = 0; s.pz[i] = lz;
                s.bodyYaw[i] = bodyYaw;
                s.aimYaw[i] = lyaw;
                s.aimPitch[i] = lpitch + 0.12f;
                s.walkPhase[i] = walkPhase;
                s.walkAmount[i] = walkAmount;
                continue;
            }
            float dx = p.x - s.px[i], dz = p.z - s.pz[i];
            if (!initRemote[i] || dx * dx + dz * dz > 36) {
                s.px[i] = p.x; s.pz[i] = p.z; s.bodyYaw[i] = p.yaw;
                initRemote[i] = true;
                dx = dz = 0;
            }
            float ox = s.px[i], oz = s.pz[i];
            s.px[i] += dx * k;
            s.pz[i] += dz * k;
            s.py[i] = 0;
            float mvx = s.px[i] - ox, mvz = s.pz[i] - oz;
            float speed = (float) Math.sqrt(mvx * mvx + mvz * mvz) / Math.max(dt, 1e-4f);
            float amt = Math.min(speed / 3f, 1.35f);
            s.walkAmount[i] += (amt - s.walkAmount[i]) * Math.min(1f, dt * 8f);
            s.walkPhase[i] += dt * speed * 2.4f;
            float target = p.flashOn || speed < 0.3f ? p.yaw : (float) Math.atan2(mvx, mvz);
            s.bodyYaw[i] = approachAngle(s.bodyYaw[i], target, dt * 9f);
            s.aimYaw[i] = p.yaw;
            s.aimPitch[i] = p.pitch;
        }
        // the bear: smooth but jerky stop-motion legs
        Sim.Bear b = mirror.bear;
        float bdx = b.x - s.bearX, bdz = b.z - s.bearZ;
        if (!bearInit || bdx * bdx + bdz * bdz > 16) {
            s.bearX = b.x; s.bearZ = b.z; s.bearYaw = b.yaw;
            bearInit = true;
        } else {
            float bk = 1f - (float) Math.exp(-dt * 10f);
            float ox = s.bearX, oz = s.bearZ;
            s.bearX += bdx * bk;
            s.bearZ += bdz * bk;
            float sp = (float) Math.hypot(s.bearX - ox, s.bearZ - oz) / Math.max(dt, 1e-4f);
            bearWalkAcc += dt * sp * 2.0f;
            s.bearYaw = approachAngle(s.bearYaw, b.yaw, dt * 8f);
        }
        int frame = (int) Math.floor(bearWalkAcc / (Math.PI / 2));
        if (frame != bearFrame) {
            bearFrame = frame;
            if (screenOpen && b.moving && mirror.phase == Sim.PH_PLAYING) {
                Sfx.at(SoundEvents.IRON_GOLEM_STEP, mainRig, s.bearX, 0.2f, s.bearZ, 0.7f, 0.55f + rng.nextFloat() * 0.1f);
            }
        }
        s.bearWalk = frame * (float) (Math.PI / 2) + (float) (Math.PI / 4);
        s.bearHidden = false;
        if (jumpscare >= 0) {
            s.bearX = jsX; s.bearZ = jsZ; s.bearYaw = jsYaw;
        }
    }

    private static void updateMainCamera(float dt) {
        SceneState s = scene;
        SimPlayer me = me();
        if (jumpscare >= 0) {
            float shake = 0.05f * Math.max(0, 1 - jumpscare);
            float fx = (float) Math.sin(jsYaw), fz = (float) Math.cos(jsYaw);
            float ex = jsX + fx * 1.0f + (rng.nextFloat() - 0.5f) * shake, ez = jsZ + fz * 1.0f + (rng.nextFloat() - 0.5f) * shake;
            float ey = 1.78f + (rng.nextFloat() - 0.5f) * shake;
            mainRig.lookAt(ex, ey, ez, jsX, 1.95f, jsZ);
            return;
        }
        if (me == null || !screenOpen) {
            // nobody to follow: slow orbit (used by spectators and attract)
            float a = time * 0.07f;
            mainRig.lookAt((float) Math.sin(a) * 11f, 3.4f, (float) Math.cos(a) * 11f, 0, 2.2f, 0);
            return;
        }
        if (me.downed) {
            float a = time * 0.25f;
            mainRig.lookAt(lx + (float) Math.sin(a) * 2.6f, 3.0f, lz + (float) Math.cos(a) * 2.6f, lx, 0.3f, lz);
            return;
        }
        if (me.escaped) {
            int t = followTarget();
            spectating = t;
            if (t >= 0) {
                SimPlayer p = mirror.players[t];
                mainRig.thirdPerson(s.px[t], 0, s.pz[t], p.yaw, Physics.clamp(p.pitch - 0.12f, -0.6f, 0.5f), 3.2f,
                        mirror.level.boxes, mirror.gateOpen, dt);
            } else {
                mainRig.lookAt(0, 2.4f, 42f, 0, 1.6f, 30f);
            }
            return;
        }
        spectating = -1;
        float back = mirror.phase == Sim.PH_WON || mirror.phase == Sim.PH_LOST ? 2.8f + mirror.phaseTimer * 0.8f : 2.8f;
        mainRig.thirdPerson(lx, 0, lz, lyaw, lpitch, back, mirror.level.boxes, mirror.gateOpen, dt);
    }

    static int followTarget() {
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            if (i != localSlot && mirror.players[i].active()) return i;
        }
        return -1;
    }

    private static void audio(float dt) {
        SimPlayer me = me();
        if (me == null) return;
        Sim.Bear b = mirror.bear;
        float lxz = me.escaped ? scene.camX : lx, lzz = me.escaped ? scene.camZ : lz;
        float d = (float) Math.hypot(scene.bearX - lxz, scene.bearZ - lzz);
        boolean playing = mirror.phase == Sim.PH_PLAYING;

        // the music box: you hear him coming through the fog
        if (playing && b.moving && !b.lit && d < 30f) {
            musicT -= dt;
            if (musicT <= 0) {
                int semis = MELODY[musicIdx++ % MELODY.length];
                float pitch = Sfx.note(semis) * (mirror.gateOpen ? 0.94f : 1f);
                Sfx.at(SoundEvents.NOTE_BLOCK_BELL, mainRig, scene.bearX, 1.6f, scene.bearZ, 1.1f, pitch);
                musicT = mirror.gateOpen ? 0.27f : 0.42f;
            }
        }
        // heartbeat when he is close
        if (playing && me.active() && d < 15f) {
            heartbeatT -= dt;
            if (heartbeatT <= 0) {
                Sfx.ui(SoundEvents.WARDEN_HEARTBEAT, 1f, 0.35f + (1 - d / 15f) * 0.65f);
                heartbeatT = 0.38f + d / 15f * 0.8f;
            }
        }
        ambientT -= dt;
        if (ambientT <= 0) {
            Sfx.ui(SoundEvents.AMBIENT_CAVE, 0.75f + rng.nextFloat() * 0.3f, 0.55f);
            ambientT = 16f + rng.nextFloat() * 26f;
        }
        float near = playing && !b.lit ? Math.max(0, 1f - d / 11f) : 0f;
        noise = Math.max(noiseBurst, near * 0.28f);
    }

    private static void effects(float dt) {
        if (jumpscare >= 0) {
            jumpscare += dt;
            if (jumpscare > 1.35f) jumpscare = -1;
        }
        flash = Math.max(0, flash - dt * 1.2f);
        noiseBurst = Math.max(0, noiseBurst - dt * 0.9f);
        bannerT = Math.max(0, bannerT - dt);
        for (Iterator<Object[]> it = feed.iterator(); it.hasNext(); ) {
            Object[] f = it.next();
            f[1] = (Float) f[1] - dt;
            if ((Float) f[1] <= 0) it.remove();
        }
    }

    static float approachAngle(float a, float target, float maxStep) {
        float d = (float) Math.atan2(Math.sin(target - a), Math.cos(target - a));
        if (Math.abs(d) <= maxStep) return target;
        return a + Math.signum(d) * maxStep;
    }
}
