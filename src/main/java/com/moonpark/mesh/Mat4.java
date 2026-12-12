package com.moonpark.mesh;

/** Minimal affine 3x4 matrix (row-major) so mesh code stays free of game-engine dependencies. */
public final class Mat4 {
    public float m00 = 1, m01, m02, m03;
    public float m10, m11 = 1, m12, m13;
    public float m20, m21, m22 = 1, m23;

    public Mat4() {}

    public Mat4(Mat4 o) { set(o); }

    public Mat4 set(Mat4 o) {
        m00 = o.m00; m01 = o.m01; m02 = o.m02; m03 = o.m03;
        m10 = o.m10; m11 = o.m11; m12 = o.m12; m13 = o.m13;
        m20 = o.m20; m21 = o.m21; m22 = o.m22; m23 = o.m23;
        return this;
    }

    public Mat4 identity() {
        m00 = 1; m01 = 0; m02 = 0; m03 = 0;
        m10 = 0; m11 = 1; m12 = 0; m13 = 0;
        m20 = 0; m21 = 0; m22 = 1; m23 = 0;
        return this;
    }

    /** this = this * other */
    private Mat4 mul(float a00, float a01, float a02, float a03,
                     float a10, float a11, float a12, float a13,
                     float a20, float a21, float a22, float a23) {
        float n00 = m00 * a00 + m01 * a10 + m02 * a20;
        float n01 = m00 * a01 + m01 * a11 + m02 * a21;
        float n02 = m00 * a02 + m01 * a12 + m02 * a22;
        float n03 = m00 * a03 + m01 * a13 + m02 * a23 + m03;
        float n10 = m10 * a00 + m11 * a10 + m12 * a20;
        float n11 = m10 * a01 + m11 * a11 + m12 * a21;
        float n12 = m10 * a02 + m11 * a12 + m12 * a22;
        float n13 = m10 * a03 + m11 * a13 + m12 * a23 + m13;
        float n20 = m20 * a00 + m21 * a10 + m22 * a20;
        float n21 = m20 * a01 + m21 * a11 + m22 * a21;
        float n22 = m20 * a02 + m21 * a12 + m22 * a22;
        float n23 = m20 * a03 + m21 * a13 + m22 * a23 + m23;
        m00 = n00; m01 = n01; m02 = n02; m03 = n03;
        m10 = n10; m11 = n11; m12 = n12; m13 = n13;
        m20 = n20; m21 = n21; m22 = n22; m23 = n23;
        return this;
    }

    public Mat4 translate(float x, float y, float z) {
        return mul(1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z);
    }

    public Mat4 rotY(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return mul(c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0);
    }

    public Mat4 rotX(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return mul(1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0);
    }

    public Mat4 rotZ(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return mul(c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0);
    }

    public Mat4 scale(float s) {
        return mul(s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0);
    }

    public float tx(float x, float y, float z) { return m00 * x + m01 * y + m02 * z + m03; }
    public float ty(float x, float y, float z) { return m10 * x + m11 * y + m12 * z + m13; }
    public float tz(float x, float y, float z) { return m20 * x + m21 * y + m22 * z + m23; }
    public float nx(float x, float y, float z) { return m00 * x + m01 * y + m02 * z; }
    public float ny(float x, float y, float z) { return m10 * x + m11 * y + m12 * z; }
    public float nz(float x, float y, float z) { return m20 * x + m21 * y + m22 * z; }
}
