package com.moonpark.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.moonpark.MoonPark;
import com.moonpark.game.Physics;
import com.moonpark.game.Sim;
import com.moonpark.game.SimPlayer;
import com.moonpark.mesh.CameraRig;
import com.moonpark.mesh.SceneState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Live pictures for TVs standing in the world: a TV someone is playing on shows that kid's
 * camera; every other TV shows an attract-mode flyover of the park.
 */
public final class TvViews {
    private TvViews() {}

    static final int W = 176, H = 152;
    private static final TextureTarget[] views = new TextureTarget[Sim.MAX_PLAYERS];
    private static TextureTarget attract;
    private static final CameraRig[] rigs = new CameraRig[Sim.MAX_PLAYERS];
    private static final CameraRig attractRig = new CameraRig();
    private static final ResourceLocation[] VIEW_TEX = new ResourceLocation[Sim.MAX_PLAYERS];
    private static final ResourceLocation ATTRACT_TEX = ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "dynamic/tv_attract");
    private static boolean registered;
    private static final Map<Long, Long> seen = new HashMap<>();
    private static long frameNo;
    private static long lastRenderNanos;

    static {
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            VIEW_TEX[i] = ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "dynamic/tv_view_" + i);
            rigs[i] = new CameraRig();
        }
    }

    /** A texture whose GL id is the color buffer of one of our render targets. */
    private static final class TargetTexture extends AbstractTexture {
        private final int index; // -1 = attract

        TargetTexture(int index) {
            this.index = index;
        }

        @Override
        public void load(ResourceManager resourceManager) {
        }

        @Override
        public int getId() {
            TextureTarget t = index < 0 ? attract : views[index];
            return t == null ? 0 : t.getColorTextureId();
        }

        @Override
        public void releaseId() {
        }
    }

    private static void ensureRegistered() {
        if (registered) return;
        registered = true;
        var tm = Minecraft.getInstance().getTextureManager();
        tm.register(ATTRACT_TEX, new TargetTexture(-1));
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) tm.register(VIEW_TEX[i], new TargetTexture(i));
    }

    /** Called by the TV renderer: which picture should this TV show? Null = nothing yet. */
    static ResourceLocation textureFor(BlockPos pos) {
        if (!ParkRenderer.ready()) return null;
        ensureRegistered();
        seen.put(pos.asLong(), frameNo);
        int slot = slotAt(pos.asLong());
        if (slot >= 0) return views[slot] == null ? null : VIEW_TEX[slot];
        return attract == null ? null : ATTRACT_TEX;
    }

    private static int slotAt(long pos) {
        if (!ClientGame.hasRecentState()) return -1;
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            SimPlayer p = ClientGame.mirror.players[i];
            if (p.present && p.console == pos && !(i == ClientGame.localSlot && ClientGame.screenOpen)) return i;
        }
        return -1;
    }

    /** Renders the pictures needed this frame (throttled to ~15 fps). Runs before the world is drawn. */
    public static void renderViews() {
        frameNo++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !ParkRenderer.ready() || seen.isEmpty()) return;
        if (mc.screen instanceof GameScreen) return; // the world is hidden behind our screen anyway
        long now = System.nanoTime();
        if (now - lastRenderNanos < 66_000_000L) return;
        lastRenderNanos = now;

        boolean needAttract = false;
        boolean[] need = new boolean[Sim.MAX_PLAYERS];
        for (Iterator<Map.Entry<Long, Long>> it = seen.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Long> e = it.next();
            long age = frameNo - e.getValue();
            if (age > 200) { it.remove(); continue; }
            if (age > 8) continue;
            int slot = slotAt(e.getKey());
            if (slot >= 0) need[slot] = true;
            else needAttract = true;
        }
        SceneState s = ClientGame.scene;
        if (needAttract) {
            attract = ParkRenderer.target(attract, W, H);
            float a = ClientGame.time * 0.06f;
            attractRig.lookAt((float) Math.sin(a) * 10.5f, 3.2f, (float) Math.cos(a) * 10.5f, 0, 2.3f, 0);
            draw(attract, attractRig, s);
        }
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            if (!need[i]) continue;
            views[i] = ParkRenderer.target(views[i], W, H);
            SimPlayer p = ClientGame.mirror.players[i];
            CameraRig rig = rigs[i];
            if (p.downed) {
                float a = ClientGame.time * 0.25f;
                rig.lookAt(s.px[i] + (float) Math.sin(a) * 2.6f, 3f, s.pz[i] + (float) Math.cos(a) * 2.6f, s.px[i], 0.3f, s.pz[i]);
            } else if (p.escaped) {
                rig.lookAt(0, 2.4f, 42f, 0, 1.6f, 30f);
            } else {
                rig.thirdPerson(s.px[i], 0, s.pz[i], p.yaw, Physics.clamp(p.pitch - 0.12f, -1f, 0.8f), 2.8f,
                        ClientGame.mirror.level.boxes, ClientGame.mirror.gateOpen, 0.066f);
            }
            draw(views[i], rig, s);
        }
        // put the main camera back for whoever uses the scene next
        ClientGame.mainRig.applyTo(s);
        s.computeLights();
    }

    private static void draw(TextureTarget t, CameraRig rig, SceneState s) {
        rig.applyTo(s);
        s.computeLights();
        ParkRenderer.INSTANCE.render(t, s, 1f, 1f, 1f);
    }
}
