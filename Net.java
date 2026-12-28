package com.darger;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Net {
    public static final int CYCLE = 0, USE = 1, OPEN = 2, REFRESH = 3;

    public record Action(int type) implements CustomPayload {
        public static final Id<Action> ID = new Id<>(Identifier.of(DargerMod.ID, "action"));
        public static final PacketCodec<RegistryByteBuf, Action> CODEC = PacketCodec.of(
                (v, buf) -> buf.writeVarInt(v.type), buf -> new Action(buf.readVarInt()));

        @Override
        public Id<Action> getId() { return ID; }
    }

    public record State(boolean open, boolean awake, int selected, int[] progress) implements CustomPayload {
        public static final Id<State> ID = new Id<>(Identifier.of(DargerMod.ID, "state"));
        public static final PacketCodec<RegistryByteBuf, State> CODEC = PacketCodec.of(
                (v, buf) -> {
                    buf.writeBoolean(v.open);
                    buf.writeBoolean(v.awake);
                    buf.writeVarInt(v.selected);
                    buf.writeIntArray(v.progress);
                },
                buf -> new State(buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readIntArray()));

        @Override
        public Id<State> getId() { return ID; }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Action.ID, Action.CODEC);
        PayloadTypeRegistry.playS2C().register(State.ID, State.CODEC);
    }
}
