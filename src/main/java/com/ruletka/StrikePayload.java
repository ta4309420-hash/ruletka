package com.ruletka;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record StrikePayload(int tenths, boolean whole, int slot, int strikes) implements CustomPayload {
    public static final Id<StrikePayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "strike"));
    public static final PacketCodec<RegistryByteBuf, StrikePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, StrikePayload::tenths,
            PacketCodecs.BOOL, StrikePayload::whole,
            PacketCodecs.VAR_INT, StrikePayload::slot,
            PacketCodecs.VAR_INT, StrikePayload::strikes,
            StrikePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
