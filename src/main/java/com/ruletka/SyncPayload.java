package com.ruletka;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SyncPayload(int secondsLeft, int intervalSec, boolean waiting, String quest, int questSecs) implements CustomPayload {
    public static final Id<SyncPayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "sync"));
    public static final PacketCodec<RegistryByteBuf, SyncPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, SyncPayload::secondsLeft,
            PacketCodecs.VAR_INT, SyncPayload::intervalSec,
            PacketCodecs.BOOL, SyncPayload::waiting,
            PacketCodecs.STRING, SyncPayload::quest,
            PacketCodecs.VAR_INT, SyncPayload::questSecs,
            SyncPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
