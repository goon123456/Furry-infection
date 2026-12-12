package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: a code typed on a keypad's screen. */
public record KeypadPayload(BlockPos pos, String code) implements CustomPacketPayload {
    public static final Type<KeypadPayload> ID = new Type<>(LatexOutbreak.id("keypad"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KeypadPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, KeypadPayload::pos, ByteBufCodecs.stringUtf8(8), KeypadPayload::code, KeypadPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
