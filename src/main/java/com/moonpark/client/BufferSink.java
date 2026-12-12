package com.moonpark.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.moonpark.mesh.VertexSink;

/** Bridges the engine-independent mesh code into a Minecraft BufferBuilder (BLOCK vertex format). */
final class BufferSink implements VertexSink {
    BufferBuilder builder;

    BufferSink(BufferBuilder builder) {
        this.builder = builder;
    }

    @Override
    public void vertex(float x, float y, float z, int argb, float u, float v, int emissive, float nx, float ny, float nz) {
        builder.addVertex(x, y, z)
                .setColor(argb)
                .setUv(u, v)
                .setLight(emissive & 0xFF)
                .setNormal(nx, ny, nz);
    }
}
