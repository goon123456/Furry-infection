package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.function.Consumer;

/** Server to client: what a security console shows (opens its screen, or refreshes it). */
public record ConsoleStatusPayload(BlockPos pos, int mode, int clearance, boolean powered, List<Entry> entries) implements CustomPacketPayload {
    /** One linked block: its name key, where it is, and a status line (translation key + argument) in a colour. */
    public record Entry(String name, BlockPos pos, String status, String arg, int color) {
        public static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Entry::name, BlockPos.STREAM_CODEC, Entry::pos, ByteBufCodecs.STRING_UTF8, Entry::status,
                ByteBufCodecs.STRING_UTF8, Entry::arg, ByteBufCodecs.INT, Entry::color, Entry::new);
    }

    public static final Type<ConsoleStatusPayload> ID = new Type<>(LatexOutbreak.id("console_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConsoleStatusPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConsoleStatusPayload::pos, ByteBufCodecs.VAR_INT, ConsoleStatusPayload::mode,
            ByteBufCodecs.VAR_INT, ConsoleStatusPayload::clearance, ByteBufCodecs.BOOL, ConsoleStatusPayload::powered,
            Entry.CODEC.apply(ByteBufCodecs.list()), ConsoleStatusPayload::entries, ConsoleStatusPayload::new);

    /** Set by the client. */
    public static Consumer<ConsoleStatusPayload> handler = p -> { };

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
