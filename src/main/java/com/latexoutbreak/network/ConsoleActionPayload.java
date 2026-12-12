package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: a button pressed on a security console (0 = refresh, 1 = normal, 2 = lockdown, 3 = evacuate). */
public record ConsoleActionPayload(BlockPos pos, int action) implements CustomPacketPayload {
    public static final Type<ConsoleActionPayload> ID = new Type<>(LatexOutbreak.id("console_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConsoleActionPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConsoleActionPayload::pos, ByteBufCodecs.VAR_INT, ConsoleActionPayload::action, ConsoleActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
