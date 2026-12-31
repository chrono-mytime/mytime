package com.mytime.network;

import com.mytime.MyTimeMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server request to add/remove tag marks on the currently open filter card. */
public record FilterTagPayload(String tag) implements CustomPacketPayload {
    public static final Type<FilterTagPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MyTimeMod.MOD_ID, "filter_tag"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FilterTagPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, FilterTagPayload::tag, FilterTagPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
