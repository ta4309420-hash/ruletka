package com.ruletka;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record UpgradeResultPayload(int roll100, boolean win, int tenths, int target, String reward) implements CustomPayload {
    public static final Id<UpgradeResultPayload> ID = new Id<>(Identifier.of(Ruletka.MOD_ID, "upgrade_result"));
    public static final PacketCodec<RegistryByteBuf, UpgradeResultPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, UpgradeResultPayload::roll100,
            PacketCodecs.BOOL, UpgradeResultPayload::win,
            PacketCodecs.VAR_INT, UpgradeResultPayload::tenths,
            PacketCodecs.VAR_INT, UpgradeResultPayload::target,
            PacketCodecs.STRING, UpgradeResultPayload::reward,
            UpgradeResultPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
