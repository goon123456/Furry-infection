package com.latexoutbreak.security;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Holds a keypad's code (never sent to clients: they only learn whether one is set). */
public class KeypadBlockEntity extends BlockEntity {
    private String code = "";
    private @Nullable UUID owner;
    private int wrong;
    private long lockedUntil;
    private boolean clientHasCode;

    public KeypadBlockEntity(BlockPos pos, BlockState state) {
        super(SecurityRegistry.KEYPAD_BE.get(), pos, state);
    }

    public boolean hasCode() {
        return level != null && level.isClientSide ? clientHasCode : !code.isEmpty();
    }

    public boolean isOwner(Player player) {
        return owner == null || owner.equals(player.getUUID());
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    void setCode(String code, UUID by) {
        this.code = code;
        if (owner == null) owner = by;
        wrong = 0;
        sync();
    }

    void clearCode() {
        code = "";
        sync();
    }

    boolean lockedOut(Level level) {
        return level.getGameTime() < lockedUntil;
    }

    boolean check(String attempt, Level level) {
        if (code.equals(attempt)) {
            wrong = 0;
            return true;
        }
        if (++wrong >= 3) {
            wrong = 0;
            lockedUntil = level.getGameTime() + 200;
        }
        setChanged();
        return false;
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Code", code);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        code = tag.getString("Code");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        clientHasCode = tag.getBoolean("HasCode");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("HasCode", !code.isEmpty());
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
