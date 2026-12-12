package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Sent by the client when a transformed player presses the call key. */
public record CallPayload() implements CustomPayload {
    public static final CallPayload INSTANCE = new CallPayload();
    public static final Id<CallPayload> ID = new Id<>(LatexOutbreak.id("call"));
    public static final PacketCodec<RegistryByteBuf, CallPayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
