package com.latexoutbreak.power;

import com.latexoutbreak.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Main generators burn fuel while breakers draw from them (faster the more devices are on). Backup generators hold a
 * battery: it charges while the mains run and drains while it carries a zone through a blackout.
 */
public class GeneratorBlockEntity extends BlockEntity implements LinkHub {
    /** About 40 coal. */
    public static final int FUEL_CAP = 64000;
    /** Five minutes of backup power for one breaker. */
    public static final int BATTERY = 6000;

    private int fuel;
    private int battery;
    private boolean on = true;
    private int load;
    private int lastLoad;
    private int sinceDraw = 100;
    private int ticks;
    private final Set<BlockPos> breakers = new LinkedHashSet<>();

    public GeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(PowerRegistry.GENERATOR_BE.get(), pos, state);
    }

    public boolean isBackup() { return getBlockState().getBlock() instanceof GeneratorBlock g && g.isBackup(); }
    public boolean isOn() { return on; }
    public boolean isBroken() { return getBlockState().getValue(GeneratorBlock.BROKEN); }

    /** Main generator: switched on, fuelled and in one piece. */
    public boolean running() { return on && fuel > 0 && !isBroken(); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GeneratorBlockEntity gen) {
        gen.ticks++;
        boolean running;
        if (gen.isBackup()) {
            gen.sinceDraw++;
            running = gen.sinceDraw <= 12 && !gen.isBroken();
        } else {
            running = gen.running();
            if (running && gen.lastLoad > 0) {
                gen.fuel = Math.max(0, gen.fuel - (1 + gen.lastLoad / 16));
                if (gen.ticks % 20 == 0) gen.setChanged();
            }
        }
        if (gen.ticks % 20 == 0) {
            gen.lastLoad = gen.load;
            gen.load = 0;
        }
        if (running != state.getValue(GeneratorBlock.RUNNING)) {
            level.setBlock(pos, state.setValue(GeneratorBlock.RUNNING, running), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, running ? ModSounds.POWER_START.get() : ModSounds.POWER_DOWN.get(), SoundSource.BLOCKS, 1f, gen.isBackup() ? 1.2f : 1f);
        }
        if (running && gen.ticks % 40 == 0) {
            level.playSound(null, pos, ModSounds.POWER_HUM.get(), SoundSource.BLOCKS, 0.6f, gen.isBackup() ? 1.3f : 1f);
        }
        if (state.getValue(GeneratorBlock.BROKEN) && gen.ticks % 30 == 0 && level.random.nextInt(2) == 0) {
            level.playSound(null, pos, ModSounds.POWER_SPARK.get(), SoundSource.BLOCKS, 0.7f, 0.9f + level.random.nextFloat() * 0.3f);
        }
    }

    // ---- fed by breakers ------------------------------------------------------------------------

    void addLoad(int devices) { load += devices; }

    /** Backup: a breaker with no mains asks for 10 ticks of power. */
    boolean drawBackup() {
        if (!on || isBroken() || battery <= 0) return false;
        battery = Math.max(0, battery - 10);
        sinceDraw = 0;
        setChanged();
        return true;
    }

    /** Backup: the mains are up, top the battery up. */
    void trickle() {
        if (battery < BATTERY && sinceDraw > 12) {
            battery = Math.min(BATTERY, battery + 15);
            setChanged();
        }
    }

    // ---- player actions -------------------------------------------------------------------------

    boolean addFuel(int burn) {
        if (fuel + burn > FUEL_CAP) return false;
        fuel += burn;
        setChanged();
        return true;
    }

    void setOn(boolean on) {
        this.on = on;
        setChanged();
    }

    void repair() {
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(GeneratorBlock.BROKEN, false), Block.UPDATE_ALL);
    }

    void breakDown() {
        if (level == null || isBroken()) return;
        level.setBlock(worldPosition, getBlockState().setValue(GeneratorBlock.BROKEN, true), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.5f, 1.6f);
        level.playSound(null, worldPosition, ModSounds.POWER_SPARK.get(), SoundSource.BLOCKS, 1.2f, 0.8f);
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.02);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.3);
        }
    }

    public boolean hasFuel() { return fuel > 0; }
    public int fuelPercent() { return Math.round(fuel * 100f / FUEL_CAP); }
    public int batteryPercent() { return Math.round(battery * 100f / BATTERY); }

    /** One-line reading for the action bar and the console. */
    public Component status() {
        if (isBroken()) return Component.translatable("status.latexoutbreak.broken");
        if (!on) return Component.translatable("status.latexoutbreak.off");
        if (isBackup()) {
            return Component.translatable(getBlockState().getValue(GeneratorBlock.RUNNING) ? "status.latexoutbreak.backup_running"
                    : "status.latexoutbreak.standby", batteryPercent());
        }
        if (fuel <= 0) return Component.translatable("status.latexoutbreak.no_fuel");
        return Component.translatable("status.latexoutbreak.fuel", fuelPercent());
    }

    Component describe() {
        Component name = getBlockState().getBlock().getName();
        ChatFormatting color = isBroken() ? ChatFormatting.RED : (isBackup() || running()) ? ChatFormatting.GREEN : ChatFormatting.GOLD;
        if (isBackup()) return Component.translatable("message.latexoutbreak.generator", name, status()).withStyle(color);
        return Component.translatable("message.latexoutbreak.generator_load", name, status(), lastLoad).withStyle(color);
    }

    // ---- linking: generators feed breakers ------------------------------------------------------

    @Override
    public boolean accepts(Level level, BlockPos target, BlockState state) {
        return state.getBlock() instanceof BreakerBlock;
    }

    @Override
    public Result toggle(Level level, BlockPos target) {
        if (!(level.getBlockEntity(target) instanceof BreakerBlockEntity breaker)) return Result.FULL;
        Result r = breaker.toggleSource(worldPosition);
        if (r == Result.LINKED) breakers.add(target.immutable());
        if (r == Result.UNLINKED) breakers.remove(target);
        setChanged();
        return r;
    }

    @Override
    public int linkCount() {
        if (level != null) breakers.removeIf(p -> level.isLoaded(p) && !(level.getBlockEntity(p) instanceof BreakerBlockEntity));
        return breakers.size();
    }

    @Override
    public Component linksWhat() { return Component.translatable("linker.latexoutbreak.generator_links"); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Fuel", fuel);
        tag.putInt("Battery", battery);
        tag.putBoolean("On", on);
        tag.putLongArray("Breakers", Links.pack(breakers));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = tag.getInt("Fuel");
        battery = tag.getInt("Battery");
        on = !tag.contains("On") || tag.getBoolean("On");
        breakers.clear();
        for (long l : tag.getLongArray("Breakers")) breakers.add(BlockPos.of(l));
    }
}
