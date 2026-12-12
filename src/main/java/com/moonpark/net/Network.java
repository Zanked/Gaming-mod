package com.moonpark.net;

import com.moonpark.MoonPark;
import com.moonpark.client.ClientGame;
import com.moonpark.server.ServerGame;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Five tiny packets: join/leave/start/input up, one snapshot stream down. */
public final class Network {
    private Network() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MoonPark.MODID, path);
    }

    /** Client sat down at a TV. */
    public record Join(BlockPos console) implements CustomPacketPayload {
        public static final Type<Join> TYPE = new Type<>(id("join"));
        public static final StreamCodec<FriendlyByteBuf, Join> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeBlockPos(p.console()),
                buf -> new Join(buf.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client stood up. */
    public record Leave() implements CustomPacketPayload {
        public static final Type<Leave> TYPE = new Type<>(id("leave"));
        public static final StreamCodec<FriendlyByteBuf, Leave> CODEC = StreamCodec.unit(new Leave());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Someone in the lobby pressed Enter. */
    public record Start() implements CustomPacketPayload {
        public static final Type<Start> TYPE = new Type<>(id("start"));
        public static final StreamCodec<FriendlyByteBuf, Start> CODEC = StreamCodec.unit(new Start());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** 20 Hz: where my kid is, where they look, and which buttons are held. */
    public record Input(float x, float y, float z, float yaw, float pitch, int flags) implements CustomPacketPayload {
        public static final Type<Input> TYPE = new Type<>(id("input"));
        public static final StreamCodec<FriendlyByteBuf, Input> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeFloat(p.x()); buf.writeFloat(p.y()); buf.writeFloat(p.z());
                    buf.writeFloat(p.yaw()); buf.writeFloat(p.pitch());
                    buf.writeByte(p.flags());
                },
                buf -> new Input(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * 20 Hz snapshot of the whole game (see StateCodec). {@code slot} is the receiver's own slot,
     * -1 for spectators (players watching a TV), -2 when the park is full.
     */
    public record State(int slot, byte[] data) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(id("state"));
        public static final StreamCodec<FriendlyByteBuf, State> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeByte(p.slot());
                    buf.writeByteArray(p.data());
                },
                buf -> new State(buf.readByte(), buf.readByteArray()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToServer(Join.TYPE, Join.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) ServerGame.join(sp, p.console());
        }));
        r.playToServer(Leave.TYPE, Leave.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) ServerGame.leave(sp);
        }));
        r.playToServer(Start.TYPE, Start.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) ServerGame.start(sp);
        }));
        r.playToServer(Input.TYPE, Input.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) ServerGame.input(sp, p);
        }));
        // The handler body only runs on the client, so ClientGame never loads on a dedicated server.
        r.playToClient(State.TYPE, State.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientGame.onState(p.slot(), p.data())));
    }
}
