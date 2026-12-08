package com.example.crimsonstorm.network;

import com.example.crimsonstorm.CrimsonStormMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public record LightningBurstPayload(
        Vec3d start,
        Vec3d end,
        int mode, // 0 = алый рывок/луч, 1 = чёрно-багровый разряд, 2 = кровавый шторм, 3 = блиц-телепорт, 4 = катаклизм с неба
        float intensity
) implements CustomPayload {

    public static final Id<LightningBurstPayload> ID =
            new Id<>(Identifier.of(CrimsonStormMod.MOD_ID, "lightning_burst"));

    private static final PacketCodec<RegistryByteBuf, Vec3d> VEC3D_CODEC = PacketCodec.tuple(
            PacketCodecs.DOUBLE, Vec3d::getX,
            PacketCodecs.DOUBLE, Vec3d::getY,
            PacketCodecs.DOUBLE, Vec3d::getZ,
            Vec3d::new
    );

    public static final PacketCodec<RegistryByteBuf, LightningBurstPayload> CODEC =
            PacketCodec.tuple(
                    VEC3D_CODEC, LightningBurstPayload::start,
                    VEC3D_CODEC, LightningBurstPayload::end,
                    PacketCodecs.VAR_INT, LightningBurstPayload::mode,
                    PacketCodecs.FLOAT, LightningBurstPayload::intensity,
                    LightningBurstPayload::new
            );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
