package com.example.crimsonstorm.network;

import com.example.crimsonstorm.CrimsonStormMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record AbilityActionPayload(int action) implements CustomPayload {
    public static final Id<AbilityActionPayload> ID =
            new Id<>(Identifier.of(CrimsonStormMod.MOD_ID, "ability_action"));

    public static final PacketCodec<RegistryByteBuf, AbilityActionPayload> CODEC =
            PacketCodec.tuple(
                    PacketCodecs.VAR_INT, AbilityActionPayload::action,
                    AbilityActionPayload::new
            );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
