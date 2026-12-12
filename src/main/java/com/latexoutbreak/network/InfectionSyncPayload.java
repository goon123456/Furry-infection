package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells clients about a player's infection so they can draw the HUD and the beast look. */
public record InfectionSyncPayload(int entityId, int strain, boolean transformed, int progress, int hybrid) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<InfectionSyncPayload> ID = new CustomPacketPayload.Type<>(LatexOutbreak.id("infection_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InfectionSyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InfectionSyncPayload::entityId,
            ByteBufCodecs.VAR_INT, InfectionSyncPayload::strain,
            ByteBufCodecs.BOOL, InfectionSyncPayload::transformed,
            ByteBufCodecs.VAR_INT, InfectionSyncPayload::progress,
            ByteBufCodecs.VAR_INT, InfectionSyncPayload::hybrid,
            InfectionSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return ID; }
}
