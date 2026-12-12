package com.moonpark.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.moonpark.MoonPark;
import com.moonpark.mesh.MeshBuilder;
import com.moonpark.mesh.ParkMeshes;
import com.moonpark.mesh.SceneState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.function.Consumer;

/**
 * Draws the park into an off-screen low-resolution target with the PS1 shaders, and presents a
 * target on screen through the CRT/VHS post shader. One instance is shared by every view.
 */
public final class ParkRenderer {
    public static final ParkRenderer INSTANCE = new ParkRenderer();

    public static ShaderInstance worldShader, glowShader, postShader;

    public static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, "textures/game/atlas.png");

    public static final float[] FOG = {0.125f, 0.13f, 0.14f};
    public static final float[] AMBIENT = {0.21f, 0.22f, 0.27f};
    public static final float FOG_START = 3.5f, FOG_END = 28f;
    public static final float FOV = 70f;

    private VertexBuffer staticVbo, dynVbo, glowVbo;
    private ByteBufferBuilder dynBytes, glowBytes;
    private final Matrix4f view = new Matrix4f(), proj = new Matrix4f();

    private ParkRenderer() {}

    public static boolean ready() {
        return worldShader != null && glowShader != null && postShader != null;
    }

    private void ensureBuffers() {
        if (staticVbo != null) return;
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(4 << 20)) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
            ParkMeshes.buildStatic(new MeshBuilder(new BufferSink(builder)));
            MeshData mesh = builder.buildOrThrow();
            staticVbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
            staticVbo.bind();
            staticVbo.upload(mesh);
            VertexBuffer.unbind();
        }
        dynVbo = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        glowVbo = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        dynBytes = new ByteBufferBuilder(1 << 20);
        glowBytes = new ByteBufferBuilder(1 << 16);
    }

    /** Renders one view of the park into {@code target}. Camera, lights and actors come from {@code s}. */
    public void render(TextureTarget target, SceneState s, float tintR, float tintG, float tintB) {
        if (!ready()) return;
        ensureBuffers();
        float aspect = target.width / (float) target.height;
        view.identity().lookAt(s.camX, s.camY, s.camZ, s.camX + s.fwdX, s.camY + s.fwdY, s.camZ + s.fwdZ, s.upX, s.upY, s.upZ);
        proj.identity().perspective((float) Math.toRadians(FOV), aspect, 0.05f, 140f);

        target.setClearColor(FOG[0] * tintR, FOG[1] * tintG, FOG[2] * tintB, 1f);
        RenderSystem.depthMask(true);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, ATLAS);

        setUniforms(worldShader, s, target, 0, tintR, tintG, tintB);
        setUniforms(glowShader, s, target, 1, tintR, tintG, tintB);

        staticVbo.bind();
        staticVbo.drawWithShader(view, proj, worldShader);

        drawBuilt(dynVbo, dynBytes, worldShader, b -> ParkMeshes.buildDynamic(b, s));

        RenderSystem.depthMask(false);
        drawBuilt(glowVbo, glowBytes, glowShader, b -> ParkMeshes.buildAdditive(b, s));
        RenderSystem.depthMask(true);

        VertexBuffer.unbind();
        // leave the shader blend tracking in the "opaque" state vanilla expects
        worldShader.apply();
        worldShader.clear();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    private void drawBuilt(VertexBuffer vbo, ByteBufferBuilder bytes, ShaderInstance shader, Consumer<MeshBuilder> build) {
        BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        build.accept(new MeshBuilder(new BufferSink(builder)));
        MeshData mesh = builder.build();
        if (mesh == null) return;
        vbo.bind();
        vbo.upload(mesh);
        vbo.drawWithShader(view, proj, shader);
    }

    // ------------------------------------------------------------------ raw uniforms (arrays are not supported by vanilla JSON uniforms)

    private static final class Locs {
        int program = -1;
        int lightPos, lightCol, lightCount, spotPos, spotDir, ambient, fogColor, fogRange, mode, affine, tint, res;
    }

    private final Locs worldLocs = new Locs(), glowLocs = new Locs();

    private void setUniforms(ShaderInstance sh, SceneState s, TextureTarget target, int mode, float tr, float tg, float tb) {
        Locs l = sh == worldShader ? worldLocs : glowLocs;
        int prog = sh.getId();
        if (l.program != prog) {
            l.program = prog;
            l.lightPos = GL20.glGetUniformLocation(prog, "uLightPos");
            l.lightCol = GL20.glGetUniformLocation(prog, "uLightCol");
            l.lightCount = GL20.glGetUniformLocation(prog, "uLightCount");
            l.spotPos = GL20.glGetUniformLocation(prog, "uSpotPos");
            l.spotDir = GL20.glGetUniformLocation(prog, "uSpotDir");
            l.ambient = GL20.glGetUniformLocation(prog, "uAmbient");
            l.fogColor = GL20.glGetUniformLocation(prog, "uFogColor");
            l.fogRange = GL20.glGetUniformLocation(prog, "uFogRange");
            l.mode = GL20.glGetUniformLocation(prog, "uMode");
            l.affine = GL20.glGetUniformLocation(prog, "uAffine");
            l.tint = GL20.glGetUniformLocation(prog, "uTint");
            l.res = GL20.glGetUniformLocation(prog, "uRes");
        }
        sh.apply(); // binds the program
        GL20.glUniform4fv(l.lightPos, s.lightPos);
        GL20.glUniform4fv(l.lightCol, s.lightCol);
        GL20.glUniform1i(l.lightCount, s.lightCount);
        GL20.glUniform4fv(l.spotPos, s.spotPos);
        GL20.glUniform4fv(l.spotDir, s.spotDir);
        GL20.glUniform3f(l.ambient, AMBIENT[0], AMBIENT[1], AMBIENT[2]);
        GL20.glUniform3f(l.fogColor, FOG[0], FOG[1], FOG[2]);
        GL20.glUniform2f(l.fogRange, FOG_START, FOG_END);
        GL20.glUniform1i(l.mode, mode);
        GL20.glUniform1f(l.affine, 0.65f);
        GL20.glUniform3f(l.tint, tr, tg, tb);
        GL20.glUniform2f(l.res, target.width, target.height);
        sh.clear();
    }

    // ------------------------------------------------------------------ presenting

    /** Draws a rendered target to the GUI with the CRT/VHS post shader. */
    public void present(GuiGraphics g, TextureTarget target, float x, float y, float w, float h,
                        float time, float flashR, float flashG, float flashB, float flashA, float noise) {
        if (!ready()) return;
        g.flush();
        ShaderInstance sh = postShader;
        Uniform u;
        if ((u = sh.getUniform("InRes")) != null) u.set((float) target.width, (float) target.height);
        if ((u = sh.getUniform("Time")) != null) u.set(time);
        if ((u = sh.getUniform("Flash")) != null) u.set(flashR, flashG, flashB, flashA);
        if ((u = sh.getUniform("Noise")) != null) u.set(noise);
        RenderSystem.setShader(() -> sh);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(m, x, y + h, 0).setUv(0, 0);
        bb.addVertex(m, x + w, y + h, 0).setUv(1, 0);
        bb.addVertex(m, x + w, y, 0).setUv(1, 1);
        bb.addVertex(m, x, y, 0).setUv(0, 1);
        BufferUploader.drawWithShader(bb.buildOrThrow());
        RenderSystem.enableDepthTest();
    }

    /** Creates or resizes a low-res target. */
    public static TextureTarget target(TextureTarget t, int w, int h) {
        if (t == null) {
            t = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            t.setFilterMode(GL11.GL_NEAREST);
        } else if (t.width != w || t.height != h) {
            t.resize(w, h, Minecraft.ON_OSX);
            t.setFilterMode(GL11.GL_NEAREST);
        }
        return t;
    }
}
