package com.ruletka;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record StrikeResultPayload(int tenths, List<Integer> rolls, int bank) implements CustomPayload {
    public static final Id<StrikeResultPayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "strike_result"));
    public static final PacketCodec<RegistryByteBuf, StrikeResultPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, StrikeResultPayload::tenths,
            PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), StrikeResultPayload::rolls,
            PacketCodecs.VAR_INT, StrikeResultPayload::bank,
            StrikeResultPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
