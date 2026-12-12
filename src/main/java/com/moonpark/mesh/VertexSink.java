package com.moonpark.mesh;

/** Receives quad vertices (4 per quad, counter-clockwise). Implemented by the Minecraft BufferBuilder bridge. */
public interface VertexSink {
    /**
     * @param argb     vertex color (tint and baked shading)
     * @param emissive 0..240: how much the surface glows (ignores lighting, resists fog)
     */
    void vertex(float x, float y, float z, int argb, float u, float v, int emissive, float nx, float ny, float nz);
}
