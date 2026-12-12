package com.latexoutbreak.power;

import com.latexoutbreak.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Works out whether its zone is live (switch on, no redstone cutting it, a generator running) and tells the devices. */
public class BreakerBlockEntity extends BlockEntity implements LinkHub {
    public static final int MAX_DEVICES = 64;
    public static final int MAX_SOURCES = 8;
    private final Set<BlockPos> sources = new LinkedHashSet<>();
    private int ticks;

    public BreakerBlockEntity(BlockPos pos, BlockState state) {
        super(PowerRegistry.BREAKER_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BreakerBlockEntity breaker) {
        breaker.ticks++;
        if (breaker.ticks % 10 == 0) breaker.update(level, pos, state);
        if (breaker.ticks % 100 == 0) breaker.resync((ServerLevel) level);
    }

    void update(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        PowerGrid grid = PowerGrid.get(server);
        boolean on = state.getValue(BreakerBlock.ON) && !level.hasNeighborSignal(pos);
        List<GeneratorBlockEntity> mains = new ArrayList<>();
        List<GeneratorBlockEntity> backups = new ArrayList<>();
        for (BlockPos src : List.copyOf(sources)) {
            if (!level.isLoaded(src)) continue;
            if (level.getBlockEntity(src) instanceof GeneratorBlockEntity gen) {
                if (gen.isBackup()) backups.add(gen);
                else if (gen.running()) mains.add(gen);
            } else {
                sources.remove(src);
                setChanged();
            }
        }
        boolean live = false;
        if (on) {
            int load = grid.devicesOf(pos).size();
            if (!mains.isEmpty()) {
                live = true;
                for (GeneratorBlockEntity g : mains) g.addLoad(Math.max(1, load / mains.size()));
                backups.forEach(GeneratorBlockEntity::trickle);
            } else {
                for (GeneratorBlockEntity b : backups) {
                    if (b.drawBackup()) {
                        live = true;
                        break;
                    }
                }
            }
        }
        if (live != state.getValue(BreakerBlock.POWERED)) {
            level.setBlock(pos, state.setValue(BreakerBlock.POWERED, live), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, live ? ModSounds.POWER_UP.get() : ModSounds.POWER_DOWN.get(), SoundSource.BLOCKS, 1.2f, 1f);
        }
        if (live != grid.breakerLive(pos)) {
            grid.setLive(pos, live);
            for (BlockPos device : List.copyOf(grid.devicesOf(pos))) Power.notify(level, device, live);
        }
    }

    /** Re-sends the zone's state (devices in chunks that were unloaded miss changes) and drops devices that are gone. */
    private void resync(ServerLevel level) {
        PowerGrid grid = PowerGrid.get(level);
        boolean live = grid.breakerLive(worldPosition);
        for (BlockPos device : List.copyOf(grid.devicesOf(worldPosition))) {
            if (!level.isLoaded(device)) continue;
            if (!(level.getBlockState(device).getBlock() instanceof PowerConsumer)) grid.unlink(device);
            else Power.notify(level, device, live);
        }
    }

    public boolean live() { return getBlockState().getValue(BreakerBlock.POWERED); }

    /** Adds or removes a generator feeding this breaker. */
    LinkHub.Result toggleSource(BlockPos gen) {
        if (sources.remove(gen)) {
            setChanged();
            return LinkHub.Result.UNLINKED;
        }
        if (sources.size() >= MAX_SOURCES) return LinkHub.Result.FULL;
        sources.add(gen.immutable());
        setChanged();
        return LinkHub.Result.LINKED;
    }

    Component describe(Level level, BlockState state) {
        int devices = level instanceof ServerLevel s ? PowerGrid.get(s).devicesOf(worldPosition).size() : 0;
        boolean live = state.getValue(BreakerBlock.POWERED);
        return Component.translatable("message.latexoutbreak.breaker", BreakerBlock.onOff(state.getValue(BreakerBlock.ON)),
                        Component.translatable(live ? "status.latexoutbreak.live" : "status.latexoutbreak.dead"), devices, sources.size())
                .withStyle(live ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    // ---- linking: devices hang off a breaker ----------------------------------------------------

    @Override
    public boolean accepts(Level level, BlockPos target, BlockState state) {
        return state.getBlock() instanceof PowerConsumer;
    }

    @Override
    public Result toggle(Level level, BlockPos target) {
        PowerGrid grid = PowerGrid.get((ServerLevel) level);
        if (worldPosition.equals(grid.breakerOf(target))) {
            grid.unlink(target);
            Power.notify(level, target, true);
            return Result.UNLINKED;
        }
        if (grid.devicesOf(worldPosition).size() >= MAX_DEVICES) return Result.FULL;
        grid.link(target, worldPosition);
        Power.notify(level, target, grid.breakerLive(worldPosition));
        return Result.LINKED;
    }

    @Override
    public int linkCount() {
        return level instanceof ServerLevel s ? PowerGrid.get(s).devicesOf(worldPosition).size() : 0;
    }

    @Override
    public Component linksWhat() { return Component.translatable("linker.latexoutbreak.breaker_links"); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLongArray("Sources", Links.pack(sources));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        sources.clear();
        for (long l : tag.getLongArray("Sources")) sources.add(BlockPos.of(l));
    }
}
