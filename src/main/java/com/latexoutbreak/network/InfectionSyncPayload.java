package com.latexoutbreak.network;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Tells clients about a player's infection so they can draw the HUD and the beast look. */
public record InfectionSyncPayload(int entityId, int strain, boolean transformed, int progress) implements CustomPayload {
    public static final CustomPayload.Id<InfectionSyncPayload> ID = new CustomPayload.Id<>(LatexOutbreak.id("infection_sync"));
    public static final PacketCodec<RegistryByteBuf, InfectionSyncPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, InfectionSyncPayload::entityId,
            PacketCodecs.VAR_INT, InfectionSyncPayload::strain,
            PacketCodecs.BOOL, InfectionSyncPayload::transformed,
            PacketCodecs.VAR_INT, InfectionSyncPayload::progress,
            InfectionSyncPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
