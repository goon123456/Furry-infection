package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sent by the client when a transformed player presses the call key. */
public record CallPayload() implements CustomPacketPayload {
    public static final CallPayload INSTANCE = new CallPayload();
    public static final Type<CallPayload> ID = new Type<>(LatexOutbreak.id("call"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CallPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
