package com.moonpark.game;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/** Snapshot (+ events of this tick) of a {@link Sim}, written by the server and applied to a client mirror. */
public final class StateCodec {
    private static final int VERSION = 3;

    private StateCodec() {}

    public static byte[] encode(Sim s, List<Sim.Event> events) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(512);
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeByte(VERSION);
            o.writeByte(s.phase);
            o.writeByte(s.night);
            o.writeFloat(s.clock);
            o.writeFloat(s.phaseTimer);
            o.writeByte(s.loseReason);
            o.writeByte(s.fusesNeeded);
            o.writeByte(s.fusesDeposited);
            o.writeBoolean(s.gateOpen);
            o.writeInt(s.fuseMask);
            o.writeInt(s.batteryMask);
            Sim.Bear b = s.bear;
            o.writeFloat(b.x); o.writeFloat(b.z); o.writeFloat(b.yaw);
            o.writeByte((b.lit ? 1 : 0) | (b.moving ? 2 : 0) | (b.stun > 0 ? 4 : 0));
            o.writeShort(b.poseSeed);
            for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
                SimPlayer p = s.players[i];
                o.writeBoolean(p.present);
                if (!p.present) continue;
                o.writeUTF(p.name.length() > 32 ? p.name.substring(0, 32) : p.name);
                o.writeLong(p.ownerMost); o.writeLong(p.ownerLeast);
                o.writeLong(p.console);
                o.writeFloat(p.x); o.writeFloat(p.y); o.writeFloat(p.z);
                o.writeFloat(p.yaw); o.writeFloat(p.pitch);
                o.writeByte(p.flags());
                o.writeByte(p.hearts);
                o.writeByte(p.carried);
                o.writeByte(Math.round(p.battery * 255));
                o.writeByte(Math.round(p.revive * 255));
                o.writeByte(Math.round(p.stamina * 255));
            }
            o.writeShort(events.size());
            for (Sim.Event e : events) {
                o.writeByte(e.type); o.writeByte(e.slot); o.writeShort(e.other);
                o.writeFloat(e.x); o.writeFloat(e.z); o.writeFloat(e.w);
            }
            o.flush();
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Applies a snapshot to a client mirror and returns the events it carried. */
    public static List<Sim.Event> decode(byte[] data, Sim s) {
        List<Sim.Event> out = new ArrayList<>();
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (in.readByte() != VERSION) return out;
            s.phase = in.readByte();
            s.night = in.readByte();
            s.clock = in.readFloat();
            s.phaseTimer = in.readFloat();
            s.loseReason = in.readByte();
            s.fusesNeeded = in.readByte();
            s.fusesDeposited = in.readByte();
            s.gateOpen = in.readBoolean();
            s.fuseMask = in.readInt();
            s.batteryMask = in.readInt();
            Sim.Bear b = s.bear;
            b.x = in.readFloat(); b.z = in.readFloat(); b.yaw = in.readFloat();
            int bf = in.readByte();
            b.lit = (bf & 1) != 0; b.moving = (bf & 2) != 0; b.stun = (bf & 4) != 0 ? 1 : 0;
            b.poseSeed = in.readShort() & 0xFFFF;
            for (int i = 0; i < Sim.MAX_PLAYERS; i++) {
                SimPlayer p = s.players[i];
                p.present = in.readBoolean();
                if (!p.present) continue;
                p.name = in.readUTF();
                p.ownerMost = in.readLong(); p.ownerLeast = in.readLong();
                p.console = in.readLong();
                p.x = in.readFloat(); p.y = in.readFloat(); p.z = in.readFloat();
                p.yaw = in.readFloat(); p.pitch = in.readFloat();
                int f = in.readByte();
                p.flashOn = (f & SimPlayer.F_FLASH) != 0;
                p.running = (f & SimPlayer.F_RUN) != 0;
                p.interact = (f & SimPlayer.F_INTERACT) != 0;
                p.downed = (f & SimPlayer.F_DOWNED) != 0;
                p.escaped = (f & SimPlayer.F_ESCAPED) != 0;
                p.moving = (f & SimPlayer.F_MOVING) != 0;
                p.hearts = in.readByte();
                p.carried = in.readByte();
                p.battery = (in.readByte() & 0xFF) / 255f;
                p.revive = (in.readByte() & 0xFF) / 255f;
                p.stamina = (in.readByte() & 0xFF) / 255f;
            }
            int n = in.readShort();
            for (int i = 0; i < n; i++) {
                int type = in.readByte(), slot = in.readByte(), other = in.readShort();
                float x = in.readFloat(), z = in.readFloat(), w = in.readFloat();
                out.add(new Sim.Event(type, slot, other, x, z, w));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out;
    }
}
