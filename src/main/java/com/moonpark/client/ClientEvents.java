package com.moonpark.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.moonpark.MoonPark;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** Client-only event wiring. */
public final class ClientEvents {
    private ClientEvents() {}

    private static final Logger LOG = LoggerFactory.getLogger("moonpark");

    @EventBusSubscriber(modid = MoonPark.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        private ModBus() {}

        @SubscribeEvent
        public static void registerShaders(RegisterShadersEvent event) {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "ps1_world"), DefaultVertexFormat.BLOCK),
                        s -> ParkRenderer.worldShader = s);
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "ps1_glow"), DefaultVertexFormat.BLOCK),
                        s -> ParkRenderer.glowShader = s);
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "ps1_post"), DefaultVertexFormat.POSITION_TEX),
                        s -> ParkRenderer.postShader = s);
            } catch (IOException e) {
                LOG.error("Moonlight Park shaders failed to load", e);
            }
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(MoonPark.CRT_TV_BE.get(), ctx -> new TvRenderer());
        }
    }

    @EventBusSubscriber(modid = MoonPark.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBus {
        private GameBus() {}

        @SubscribeEvent
        public static void onFrame(RenderFrameEvent.Pre event) {
            ClientGame.frame();
            TvViews.renderViews();
        }

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            ClientGame.tick();
            SelfTest.tick();
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientGame.reset();
        }
    }
}
