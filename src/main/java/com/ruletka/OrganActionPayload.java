package com.ruletka;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record OrganActionPayload(int organ, boolean sell) implements CustomPayload {
    public static final Id<OrganActionPayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "organ_action"));
    public static final PacketCodec<RegistryByteBuf, OrganActionPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, OrganActionPayload::organ,
            PacketCodecs.BOOL, OrganActionPayload::sell,
            OrganActionPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
