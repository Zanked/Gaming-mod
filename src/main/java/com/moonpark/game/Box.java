package com.moonpark.game;

/** Axis-aligned collider in park space (meters, Y up). */
public final class Box {
    public final float x0, y0, z0, x1, y1, z1;
    /** Tall enough to hide the bear / block a flashlight beam. */
    public final boolean blocksSight;
    /** The main gate: solid only while the gate is closed. */
    public final boolean gate;

    public Box(float x0, float y0, float z0, float x1, float y1, float z1, boolean blocksSight, boolean gate) {
        this.x0 = Math.min(x0, x1); this.x1 = Math.max(x0, x1);
        this.y0 = Math.min(y0, y1); this.y1 = Math.max(y0, y1);
        this.z0 = Math.min(z0, z1); this.z1 = Math.max(z0, z1);
        this.blocksSight = blocksSight;
        this.gate = gate;
    }

    public boolean solidFor(boolean gateOpen) {
        return !(gate && gateOpen) && y0 < 1.6f;
    }
}
