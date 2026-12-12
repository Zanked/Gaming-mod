package com.moonpark.mesh;

import com.moonpark.game.Box;
import com.moonpark.game.Physics;

import java.util.List;

/** Over-the-shoulder third person camera with wall avoidance (engine independent). */
public final class CameraRig {
    public float eyeX, eyeY, eyeZ;
    public float fx, fy, fz;      // forward
    public float rx, ry, rz;      // right
    public float ux, uy, uz;      // up
    private float smoothDist = 2.8f;

    public void thirdPerson(float px, float py, float pz, float yaw, float pitch, float back, List<Box> boxes, boolean gateOpen, float dt) {
        setAngles(yaw, pitch);
        float pivX = px + rx * 0.5f, pivY = py + 1.55f, pivZ = pz + rz * 0.5f;
        float hit = Physics.rayDistance(pivX, pivY, pivZ, -fx, -fy, -fz, back + 0.3f, boxes, gateOpen) - 0.3f;
        float want = Math.max(0.35f, Math.min(back, hit));
        // snap in quickly, ease back out
        smoothDist = want < smoothDist ? want : smoothDist + (want - smoothDist) * Math.min(1f, dt * 4f);
        eyeX = pivX - fx * smoothDist;
        eyeY = pivY - fy * smoothDist;
        eyeZ = pivZ - fz * smoothDist;
    }

    /** Free camera looking from (x,y,z) toward (tx,ty,tz). */
    public void lookAt(float x, float y, float z, float tx, float ty, float tz) {
        float dx = tx - x, dy = ty - y, dz = tz - z;
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float yaw = (float) Math.atan2(dx, dz), pitch = (float) Math.asin(dy / Math.max(l, 1e-4f));
        setAngles(yaw, pitch);
        eyeX = x; eyeY = y; eyeZ = z;
    }

    public void setAngles(float yaw, float pitch) {
        float cp = (float) Math.cos(pitch);
        fx = (float) Math.sin(yaw) * cp;
        fy = (float) Math.sin(pitch);
        fz = (float) Math.cos(yaw) * cp;
        rx = -(float) Math.cos(yaw); ry = 0; rz = (float) Math.sin(yaw);
        // up = right x forward
        ux = ry * fz - rz * fy;
        uy = rz * fx - rx * fz;
        uz = rx * fy - ry * fx;
    }

    public void applyTo(SceneState s) {
        s.camX = eyeX; s.camY = eyeY; s.camZ = eyeZ;
        s.rightX = rx; s.rightY = ry; s.rightZ = rz;
        s.upX = ux; s.upY = uy; s.upZ = uz;
        s.fwdX = fx; s.fwdY = fy; s.fwdZ = fz;
    }
}
