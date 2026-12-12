package com.moonpark.server;

import com.moonpark.block.CrtTvBlock;
import com.moonpark.game.Sim;
import com.moonpark.game.StateCodec;
import com.moonpark.net.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.UUID;

/** Owns the one shared park of this server and streams it to every player. */
public final class ServerGame {
    private ServerGame() {}

    private static Sim sim;

    private static Sim sim() {
        if (sim == null) sim = new Sim();
        return sim;
    }

    public static void join(ServerPlayer player, BlockPos console) {
        if (!(player.level().getBlockState(console).getBlock() instanceof CrtTvBlock)) return;
        if (player.distanceToSqr(Vec3.atCenterOf(console)) > 10 * 10) return;
        UUID id = player.getUUID();
        int slot = sim().join(id.getMostSignificantBits(), id.getLeastSignificantBits(),
                player.getGameProfile().getName(), console.asLong());
        if (slot < 0) {
            byte[] data = StateCodec.encode(sim, List.of(new Sim.Event(Sim.E_FULL, -1, 0, 0, 0, 0)));
            PacketDistributor.sendToPlayer(player, new Network.State(-2, data));
        }
    }

    public static void leave(ServerPlayer player) {
        if (sim == null) return;
        UUID id = player.getUUID();
        sim.leave(sim.slotOf(id.getMostSignificantBits(), id.getLeastSignificantBits()));
    }

    public static void start(ServerPlayer player) {
        if (sim == null) return;
        UUID id = player.getUUID();
        if (sim.slotOf(id.getMostSignificantBits(), id.getLeastSignificantBits()) >= 0) sim.requestStart();
    }

    public static void input(ServerPlayer player, Network.Input in) {
        if (sim == null) return;
        UUID id = player.getUUID();
        int slot = sim.slotOf(id.getMostSignificantBits(), id.getLeastSignificantBits());
        if (slot < 0) return;
        if (!Float.isFinite(in.x()) || !Float.isFinite(in.z()) || !Float.isFinite(in.yaw()) || !Float.isFinite(in.pitch())) return;
        sim.input(slot, in.x(), in.y(), in.z(), in.yaw(), in.pitch(), in.flags());
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (sim == null) return;
        sim.tick();
        if (sim.playerCount() == 0 && sim.events.isEmpty()) return;
        byte[] data = StateCodec.encode(sim, sim.events);
        sim.events.clear();
        MinecraftServer server = event.getServer();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            int slot = sim.slotOf(id.getMostSignificantBits(), id.getLeastSignificantBits());
            PacketDistributor.sendToPlayer(p, new Network.State(slot, data));
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (sim != null && event.getEntity() instanceof ServerPlayer sp) leave(sp);
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        sim = null;
    }
}
