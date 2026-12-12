package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: entity {@code entityId} starts playing a {@link com.latexoutbreak.anim.BeastAction}. */
public record BeastActionPayload(int entityId, int action) implements CustomPacketPayload {
    public static final Type<BeastActionPayload> ID = new Type<>(LatexOutbreak.id("beast_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BeastActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BeastActionPayload::entityId,
            ByteBufCodecs.VAR_INT, BeastActionPayload::action,
            BeastActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
