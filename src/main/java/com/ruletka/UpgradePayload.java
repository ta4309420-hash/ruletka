package com.ruletka;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record UpgradePayload(int tenths, boolean whole, int slot, String target, int count) implements CustomPayload {
    public static final Id<UpgradePayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "upgrade"));
    public static final PacketCodec<RegistryByteBuf, UpgradePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, UpgradePayload::tenths,
            PacketCodecs.BOOL, UpgradePayload::whole,
            PacketCodecs.VAR_INT, UpgradePayload::slot,
            PacketCodecs.STRING, UpgradePayload::target,
            PacketCodecs.VAR_INT, UpgradePayload::count,
            UpgradePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
