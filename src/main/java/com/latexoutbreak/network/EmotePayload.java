package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: a transformed player picked an emote (a {@link com.latexoutbreak.anim.BeastAction} id). */
public record EmotePayload(int action) implements CustomPacketPayload {
    public static final Type<EmotePayload> ID = new Type<>(LatexOutbreak.id("emote"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EmotePayload> CODEC =
            ByteBufCodecs.VAR_INT.map(EmotePayload::new, EmotePayload::action).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
