package com.moonpark.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.moonpark.MoonPark;
import com.moonpark.block.CrtTvBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Automated in-game check used by CI (-Dmoonpark.selftest=true): places a TV, sits down,
 * starts a night and saves screenshots to the game directory. Does nothing in normal play.
 */
final class SelfTest {
    private SelfTest() {}

    static final boolean ENABLED = Boolean.getBoolean("moonpark.selftest");
    private static final Logger LOG = LoggerFactory.getLogger("moonpark-selftest");
    private static int ticks = -1;
    private static BlockPos tv;

    static void tick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        ticks++;
        switch (ticks) {
            case 60 -> {
                ServerLevel level = mc.getSingleplayerServer().getLevel(mc.level.dimension());
                Direction d = mc.player.getDirection();
                tv = mc.player.blockPosition().relative(d, 2);
                BlockState state = MoonPark.CRT_TV.get().defaultBlockState().setValue(CrtTvBlock.FACING, d.getOpposite());
                BlockPos pos = tv;
                mc.getSingleplayerServer().execute(() -> {
                    if (level != null) level.setBlock(pos, state, 3);
                });
                LOG.info("SELFTEST placed TV at {}", tv);
            }
            case 80 -> {
                LOG.info("SELFTEST shaders ready = {}", ParkRenderer.ready());
                mc.setScreen(new GameScreen(tv));
            }
            case 200 -> {
                LOG.info("SELFTEST slot = {}, phase = {}", ClientGame.localSlot, ClientGame.mirror.phase);
                shot(mc, "1_lobby");
                ClientGame.requestStart();
            }
            case 260 -> shot(mc, "2_night");
            case 400 -> {
                ClientGame.lyaw = (float) Math.atan2(ClientGame.scene.bearX - ClientGame.lx, ClientGame.scene.bearZ - ClientGame.lz);
                ClientGame.lpitch = 0f;
                ClientGame.toggleFlash();
            }
            case 440 -> {
                LOG.info("SELFTEST bear lit = {}, bear at {} {}", ClientGame.mirror.bear.lit, ClientGame.mirror.bear.x, ClientGame.mirror.bear.z);
                shot(mc, "3_flashlight");
            }
            case 460 -> {
                mc.setScreen(null);
                mc.player.setXRot(25f);
            }
            case 540 -> shot(mc, "4_world_tv");
            case 560 -> {
                LOG.info("SELFTEST finished");
                mc.stop();
            }
            default -> {}
        }
    }

    private static void shot(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("moonpark_selftest_" + name + ".png");
        try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            img.writeToFile(out);
            LOG.info("SELFTEST screenshot {}", out);
        } catch (Exception e) {
            LOG.error("SELFTEST screenshot failed", e);
        }
    }
}
