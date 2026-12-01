package com.ruletka;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record RoulettePayload(int winner, int seed, String victim) implements CustomPayload {
    public static final Id<RoulettePayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "roulette"));
    public static final PacketCodec<RegistryByteBuf, RoulettePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, RoulettePayload::winner,
            PacketCodecs.VAR_INT, RoulettePayload::seed,
            PacketCodecs.STRING, RoulettePayload::victim,
            RoulettePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
