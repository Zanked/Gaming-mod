package com.moonpark.game;

/** One kid in the park. On the server this is authoritative state; on clients a mirror. */
public final class SimPlayer {
    public static final int F_FLASH = 1, F_RUN = 2, F_INTERACT = 4, F_DOWNED = 8, F_ESCAPED = 16, F_MOVING = 32;

    public boolean present;
    public String name = "";
    public long ownerMost, ownerLeast;   // MC player UUID
    public long console;                 // BlockPos.asLong() of the TV this player sits at
    public float x, y, z, yaw, pitch;
    public boolean flashRequested, flashOn, running, interact, moving;
    boolean prevInteract;
    public float battery = 1f;
    public int hearts = 3;
    public int carried;
    public boolean downed, escaped;
    public float revive;          // 0..1 while a teammate is reviving this player
    public float invuln;
    public float stamina = 1f;

    public boolean active() {
        return present && !downed && !escaped;
    }

    public int flags() {
        int f = 0;
        if (flashOn) f |= F_FLASH;
        if (running) f |= F_RUN;
        if (interact) f |= F_INTERACT;
        if (downed) f |= F_DOWNED;
        if (escaped) f |= F_ESCAPED;
        if (moving) f |= F_MOVING;
        return f;
    }

    public void resetForNight() {
        hearts = 3; battery = 1f; carried = 0; downed = false; escaped = false;
        revive = 0; invuln = 2f; flashOn = false; stamina = 1f;
    }

    public float lookX() { return (float) (Math.sin(yaw) * Math.cos(pitch)); }
    public float lookY() { return (float) Math.sin(pitch); }
    public float lookZ() { return (float) (Math.cos(yaw) * Math.cos(pitch)); }

    public static final String[] CHARACTER_NAMES = {"Зайка", "Лисёнок", "Котик", "Лягушонок"};
}
