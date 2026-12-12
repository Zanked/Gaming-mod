package com.moonpark.client;

import com.moonpark.mesh.CameraRig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Game sounds built from vanilla sound events. Positional sounds are mapped from park space onto the real listener. */
final class Sfx {
    private Sfx() {}

    /** Park meters -> Minecraft blocks for audio distance. */
    private static final float SCALE = 0.55f;

    static void ui(SoundEvent e, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    static void ui(Holder<SoundEvent> e, float pitch, float volume) {
        ui(e.value(), pitch, volume);
    }

    static void at(Holder<SoundEvent> e, CameraRig s, float x, float y, float z, float volume, float pitch) {
        at(e.value(), s, x, y, z, volume, pitch);
    }

    /** Plays a sound at a park position relative to the park camera. */
    static void at(SoundEvent e, CameraRig s, float x, float y, float z, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        float ox = x - s.eyeX, oy = y - s.eyeY, oz = z - s.eyeZ;
        float r = ox * s.rx + oy * s.ry + oz * s.rz;
        float u = ox * s.ux + oy * s.uy + oz * s.uz;
        float f = ox * s.fx + oy * s.fy + oz * s.fz;
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 p = cam.getPosition();
        Vector3f look = cam.getLookVector(), up = cam.getUpVector(), left = cam.getLeftVector();
        double wx = p.x + (look.x() * f + up.x() * u - left.x() * r) * SCALE;
        double wy = p.y + (look.y() * f + up.y() * u - left.y() * r) * SCALE;
        double wz = p.z + (look.z() * f + up.z() * u - left.z() * r) * SCALE;
        mc.getSoundManager().play(new SimpleSoundInstance(e, SoundSource.MASTER, volume, pitch,
                SoundInstance.createUnseededRandom(), wx, wy, wz));
    }

    /** Note-block style pitch for a semitone offset (0 = F#). */
    static float note(int semis) {
        return (float) Math.pow(2.0, (semis - 12) / 12.0);
    }
}
