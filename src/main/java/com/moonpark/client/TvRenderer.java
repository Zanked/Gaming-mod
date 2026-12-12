package com.moonpark.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.moonpark.block.CrtTvBlock;
import com.moonpark.block.CrtTvBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Draws the live picture onto the TV's glass. */
public class TvRenderer implements BlockEntityRenderer<CrtTvBlockEntity> {
    // screen rectangle on the north-facing model (block units / 16)
    private static final float X0 = 4.5f / 16f, X1 = 14.125f / 16f, Y0 = 2.625f / 16f, Y1 = 10.875f / 16f, Z = 1.97f / 16f;

    @Override
    public void render(CrtTvBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ResourceLocation tex = TvViews.textureFor(be.getBlockPos());
        if (tex == null) return;
        Direction facing = be.getBlockState().getValue(CrtTvBlock.FACING);
        float modelY = (facing.toYRot() + 180f) % 360f;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-modelY));
        pose.translate(-0.5, -0.5, -0.5);
        Matrix4f m = pose.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.text(tex));
        int full = LightTexture.FULL_BRIGHT;
        // seen from the front (north) the viewer's left is +X
        vc.addVertex(m, X1, Y0, Z).setColor(255, 255, 255, 255).setUv(0, 0).setLight(full);
        vc.addVertex(m, X0, Y0, Z).setColor(255, 255, 255, 255).setUv(1, 0).setLight(full);
        vc.addVertex(m, X0, Y1, Z).setColor(255, 255, 255, 255).setUv(1, 1).setLight(full);
        vc.addVertex(m, X1, Y1, Z).setColor(255, 255, 255, 255).setUv(0, 1).setLight(full);
        pose.popPose();
    }
}
