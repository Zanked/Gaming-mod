package com.moonpark.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.moonpark.MoonPark;
import com.moonpark.game.ParkLevel;
import com.moonpark.game.Sim;
import com.moonpark.game.SimPlayer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Full-screen "sitting at the TV" view: the park, the CRT effect and the HUD. */
public class GameScreen extends Screen {
    private static final ResourceLocation HUD = ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "textures/gui/hud.png");
    private static final int INTERNAL_HEIGHT = 240;

    private final BlockPos console;
    private TextureTarget target;

    public GameScreen(BlockPos console) {
        super(Component.literal("Лунный парк"));
        this.console = console;
    }

    @Override
    protected void init() {
        if (!ClientGame.screenOpen) ClientGame.openSession(console);
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
    }

    @Override
    public void removed() {
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        ClientGame.closeSession();
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false; // the park keeps running, also in singleplayer
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> onClose();
            case GLFW.GLFW_KEY_F -> ClientGame.toggleFlash();
            case GLFW.GLFW_KEY_E -> ClientGame.pressInteract();
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> ClientGame.requestStart();
            default -> {}
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) ClientGame.toggleFlash();
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) ClientGame.pressInteract();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int fbW = minecraft.getWindow().getWidth(), fbH = Math.max(1, minecraft.getWindow().getHeight());
        int iw = Math.max(16, Math.round(INTERNAL_HEIGHT * fbW / (float) fbH));
        g.fill(0, 0, width, height, 0xFF000000);
        if (!ParkRenderer.ready()) {
            g.drawCenteredString(font, "Шейдеры Лунного парка не загрузились (смотри лог)", width / 2, height / 2, 0xFFFF6060);
            return;
        }
        target = ParkRenderer.target(target, iw, INTERNAL_HEIGHT);
        ClientGame.mainRig.applyTo(ClientGame.scene);
        ClientGame.scene.computeLights();
        boolean js = ClientGame.jumpscare >= 0;
        ParkRenderer.INSTANCE.render(target, ClientGame.scene, 1f, js ? 0.75f : 1f, js ? 0.75f : 1f);
        ParkRenderer.INSTANCE.present(g, target, 0, 0, width, height, ClientGame.time,
                ClientGame.flashR, ClientGame.flashG, ClientGame.flashB, ClientGame.flash, ClientGame.noise);
        drawHud(g);
    }

    // ------------------------------------------------------------------ HUD

    private void text(GuiGraphics g, String s, float x, float y, float scale, int color, boolean center) {
        if (((color >>> 24) & 0xFF) < 8) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        int w = font.width(s);
        g.drawString(font, s, center ? -w / 2 : 0, 0, color, true);
        g.pose().popPose();
    }

    private void textRight(GuiGraphics g, String s, float x, float y, float scale, int color) {
        text(g, s, x - font.width(s) * scale, y, scale, color, false);
    }

    private static int alpha(float a, int rgb) {
        return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private void drawHud(GuiGraphics g) {
        Sim sim = ClientGame.mirror;
        SimPlayer me = ClientGame.me();
        Font f = font;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (me == null) {
            String msg = ClientGame.full ? "Парк заполнен (4/4). Esc — встать"
                    : System.currentTimeMillis() - ClientGame.joinMs > 3000 ? "Сервер не отвечает... (на сервере стоит этот мод?)" : "Включаем телевизор...";
            text(g, msg, width / 2f, height / 2f, 1.5f, 0xFFE0E0E0, true);
            drawBanner(g);
            return;
        }

        boolean lobby = sim.phase == Sim.PH_LOBBY;
        // hearts
        for (int i = 0; i < 3; i++) {
            boolean full = i < me.hearts;
            g.blit(HUD, 10 + i * 19, 10, 17, 15, full ? 1 : 25, 2, 22, 20, 256, 64);
        }
        // night + clock (top right)
        textRight(g, "НОЧЬ " + sim.night, width - 10, 10, 2f, 0xFFE8E8E8);
        if (!lobby) textRight(g, clock(sim.clock), width - 10, 30, 2f, 0xFFE8E8E8);

        // generator progress (top center)
        if (!lobby) {
            String gen = sim.gateOpen ? "ВОРОТА ОТКРЫТЫ — ВЫХОД НА ЮГЕ" : "Генератор  " + sim.fusesDeposited + " / " + sim.fusesNeeded;
            text(g, gen, width / 2f, 10, 1.25f, sim.gateOpen ? 0xFF80FF90 : 0xFFE8D890, true);
            int bw = 120, bx = width / 2 - bw / 2;
            g.fill(bx, 25, bx + bw, 28, 0x80000000);
            int fill = (int) (bw * Math.min(1f, sim.fusesDeposited / (float) Math.max(1, sim.fusesNeeded)));
            g.fill(bx, 25, bx + fill, 28, 0xFFE8C850);
        }

        // teammates
        int ty = 32;
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            SimPlayer p = sim.players[i];
            if (!p.present || i == ClientGame.localSlot) continue;
            String st;
            if (p.escaped) st = "сбежал";
            else if (p.downed) st = "ИГРУШКА" + (p.revive > 0 ? " " + (int) (p.revive * 100) + "%" : "");
            else st = "♥".repeat(Math.max(0, p.hearts)) + (p.carried > 0 ? "  ⚡" + p.carried : "");
            int col = p.downed ? 0xFFFF8080 : p.escaped ? 0xFF90FF90 : 0xFFD0D0D0;
            text(g, ClientGame.who(i) + "  " + st, 10, ty, 1f, col, false);
            ty += 11;
        }

        // inventory slots (bottom left)
        int sy = height - 46;
        g.blit(HUD, 10, sy, 36, 36, 48, 0, 48, 48, 256, 64);
        g.blit(HUD, 50, sy, 36, 36, 48, 0, 48, 48, 256, 64);
        g.blit(HUD, 12, sy + 2, 32, 32, 96, 0, 32, 32, 256, 64);
        int bat = (int) (28 * me.battery);
        g.fill(14, sy + 30, 42, sy + 33, 0x90000000);
        g.fill(14, sy + 30, 14 + bat, sy + 33, me.battery < 0.15f ? 0xFFFF5050 : 0xFF70E090);
        if (ClientGame.flashReq) g.fill(10, sy - 3, 46, sy - 1, 0xFFFFF0A0);
        if (me.carried > 0) {
            g.blit(HUD, 52, sy + 2, 32, 32, 128, 0, 32, 32, 256, 64);
            text(g, "x" + me.carried, 74, sy + 24, 1f, 0xFFFFFFFF, false);
        }
        // stamina
        if (ClientGame.stamina < 0.99f) {
            g.fill(10, sy - 8, 86, sy - 5, 0x90000000);
            g.fill(10, sy - 8, 10 + (int) (76 * ClientGame.stamina), sy - 5, ClientGame.exhausted ? 0xFFFF7050 : 0xFFE0E0E0);
        }
        // REC
        if ((int) (ClientGame.time * 1.5f) % 2 == 0) g.blit(HUD, width - 62, height - 20, 8, 8, 194, 2, 12, 12, 256, 64);
        textRight(g, "REC", width - 12, height - 20, 1f, 0xFFE0E0E0);
        text(g, tape(ClientGame.time), width - 112, height - 20, 1f, 0xFFB0B0B0, false);

        prompt(g, sim, me);
        drawFeed(g);
        if (lobby) drawLobby(g, sim);
        if (ClientGame.spectating >= 0) {
            text(g, "Смотришь за: " + ClientGame.who(ClientGame.spectating), width / 2f, height - 62, 1f, 0xFFB0FFB0, true);
        }
        drawBanner(g);
    }

    private void prompt(GuiGraphics g, Sim sim, SimPlayer me) {
        if (sim.phase != Sim.PH_PLAYING || !me.active()) return;
        float x = ClientGame.lx, z = ClientGame.lz;
        ParkLevel L = sim.level;
        String p = null;
        float progress = -1;
        float gx = x - ParkLevel.GEN_X, gz = z - ParkLevel.GEN_Z;
        boolean atGen = gx * gx + gz * gz < ParkLevel.GEN_RADIUS * ParkLevel.GEN_RADIUS;
        if (atGen && me.carried > 0) p = "[E] Вставить предохранители (" + me.carried + ")";
        else if (atGen) p = "Генератору нужно ещё " + Math.max(0, sim.fusesNeeded - sim.fusesDeposited);
        if (p == null) {
            for (int i = 0; i < L.fuseSpots.length; i++) {
                if ((sim.fuseMask & (1 << i)) != 0 && dist2(x, z, L.fuseSpots[i]) < 1.8f * 1.8f) { p = "[E] Взять предохранитель"; break; }
            }
        }
        if (p == null) {
            for (int i = 0; i < L.batterySpots.length; i++) {
                if ((sim.batteryMask & (1 << i)) != 0 && dist2(x, z, L.batterySpots[i]) < 1.8f * 1.8f) { p = "[E] Взять батарейку"; break; }
            }
        }
        if (p == null) {
            for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
                SimPlayer o = sim.players[i];
                if (i == ClientGame.localSlot || !o.present || !o.downed) continue;
                float dx = o.x - x, dz = o.z - z;
                if (dx * dx + dz * dz < 1.9f * 1.9f) {
                    p = "[держи E] Поднять: " + SimPlayer.CHARACTER_NAMES[i];
                    progress = o.revive;
                    break;
                }
            }
        }
        float bd = (float) Math.hypot(ClientGame.scene.bearX - x, ClientGame.scene.bearZ - z);
        if (p == null && !ClientGame.flashReq && !sim.bear.lit && bd < 12f && (int) (ClientGame.time * 3) % 2 == 0) {
            p = "[F] ФОНАРИК!";
        }
        if (p == null && ClientGame.flashReq && me.battery < 0.15f) p = "Батарейка садится...";
        if (p == null) return;
        text(g, p, width / 2f, height - 46, 1.4f, 0xFFFFFFFF, true);
        if (progress >= 0) {
            int bw = 100, bx = width / 2 - bw / 2;
            g.fill(bx, height - 30, bx + bw, height - 26, 0x90000000);
            g.fill(bx, height - 30, bx + (int) (bw * progress), height - 26, 0xFF90FF90);
        }
    }

    private static float dist2(float x, float z, float[] p) {
        float dx = p[0] - x, dz = p[1] - z;
        return dx * dx + dz * dz;
    }

    private void drawFeed(GuiGraphics g) {
        int y = 52;
        for (Object[] f : ClientGame.feed) {
            float t = (Float) f[1];
            textRight(g, (String) f[0], width - 10, y, 1f, alpha(Math.min(1f, t), 0xE0E0E0));
            y += 11;
        }
    }

    private void drawBanner(GuiGraphics g) {
        if (ClientGame.bannerT <= 0) return;
        float a = Math.min(1f, ClientGame.bannerT / 1.2f) * Math.min(1f, (5f - ClientGame.bannerT) * 3f + 0.2f);
        float cy = height * 0.36f;
        if (!ClientGame.banner.isEmpty()) text(g, ClientGame.banner, width / 2f, cy, 3f, alpha(a, 0xF0E6D2), true);
        text(g, ClientGame.bannerSub, width / 2f, cy + 32, 1.25f, alpha(a, 0xC8C8C8), true);
    }

    private void drawLobby(GuiGraphics g, Sim sim) {
        int cy = (int) (height * 0.2f);
        g.fill(0, cy - 12, width, cy + 150, 0x70000000);
        text(g, "ЛУННЫЙ ПАРК", width / 2f, cy, 4f, 0xFFF0D890, true);
        text(g, "кооп-хоррор  •  до 4 игроков  •  ночь " + sim.night, width / 2f, cy + 38, 1f, 0xFFB0B0B0, true);
        int y = cy + 56;
        for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
            SimPlayer p = sim.players[i];
            String line = p.present ? ClientGame.who(i) + (i == ClientGame.localSlot ? "  ← ты" : "") : "свободно — сядь за другой телевизор";
            text(g, line, width / 2f, y, 1f, p.present ? 0xFFFFFFFF : 0xFF707070, true);
            y += 11;
        }
        if ((int) (ClientGame.time * 2) % 2 == 0) text(g, "[ENTER] — начать ночь", width / 2f, y + 6, 1.5f, 0xFFFFE070, true);
        text(g, "WASD — идти   Shift — бежать   F / ЛКМ — фонарик   E — взять / вставить / поднять   Esc — встать",
                width / 2f, y + 26, 1f, 0xFFC0C0C0, true);
        text(g, "Мишка двигается, только пока на него не светит ни один фонарик.", width / 2f, y + 40, 1f, 0xFFFF9090, true);
    }

    private static String clock(float minutes) {
        int m = (int) minutes;
        int h = m / 60, mm = m % 60;
        int hh = h == 0 ? 12 : h;
        return hh + ":" + (mm < 10 ? "0" : "") + mm + " AM";
    }

    private static String tape(float t) {
        int s = (int) t;
        return String.format("SP %d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
    }
}
