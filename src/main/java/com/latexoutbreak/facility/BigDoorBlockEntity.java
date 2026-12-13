package com.latexoutbreak.facility;

import com.latexoutbreak.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Runs a big door's opening sequence. Both sides count ticks along the same timeline: the server plays the sounds and
 * decides when the doorway is clear, the client animates the moving parts from it. Closing plays the timeline in
 * reverse.
 */
public class BigDoorBlockEntity extends BlockEntity {
    /** Bulkhead timeline: the wheel spins, then the bolts pull in, then the hatch swings. */
    public static final int WHEEL_END = 16;
    public static final int BOLTS_START = 12;
    public static final int BOLTS_END = 20;
    /** Blast doors flash and wail for this long before they start to move. */
    public static final int BLAST_WARNING = 16;
    /** Iris: a click, then the blades spiral back. */
    public static final int IRIS_START = 4;
    /** Jaw: the seals let go and the teeth unmesh, then the four panels slide apart. */
    public static final int JAW_RELEASE = 8;
    /** Vault timeline: handle, bolts, push out on the arm, swing. */
    public static final int VAULT_SPIN_END = 24;
    public static final int VAULT_BOLTS_START = 18;
    public static final int VAULT_BOLTS_END = 36;
    public static final int VAULT_PUSH_START = 38;
    public static final int VAULT_PUSH_END = 62;
    /** Containment cell: the floor clamps drop, then the pistons lift the panel. */
    public static final int CELL_CLAMPS = 8;
    /** Airlock: the edge bolts draw in and the panel unseals, then it slides aside. */
    public static final int AIRLOCK_UNSEAL = 10;
    /** How long an airlock's chamber sprays between one door shutting and the other opening. */
    public static final int AIRLOCK_CYCLE = 50;
    /** Elevator: the slow panels follow the fast ones this many ticks later. */
    public static final int ELEVATOR_SLOW = 6;

    /** Block event: an airlock's decon cycle started (param = ticks) or stopped (0). */
    private static final int EVENT_CYCLE = 1;

    private int ticks;
    private int previous;
    private boolean started;

    // elevator floor display: -1 = B, 0 = G, 1..9
    private int floor = 1;

    // airlock cycle (server: partner and countdown; client: just the countdown, for the lamps and the mist)
    private @Nullable BlockPos cyclePartner;
    private int cycleTicks;
    private boolean waitingForPartner;
    boolean cycleReady;

    public BigDoorBlockEntity(BlockPos pos, BlockState state) {
        super(FacilityRegistry.BIG_DOOR_BE.get(), pos, state);
    }

    public BigDoorType type() {
        return ((BigDoorBlock) getBlockState().getBlock()).type();
    }

    private static boolean tickTimeline(BigDoorBlockEntity door, BlockState state) {
        BigDoorType type = ((BigDoorBlock) state.getBlock()).type();
        int target = state.getValue(BigDoorBlock.OPEN) ? type.duration : 0;
        door.previous = door.ticks;
        if (!door.started) {
            // Doors that load in already open don't replay the whole sequence.
            door.started = true;
            door.ticks = door.previous = target;
            return false;
        }
        if (door.ticks == target) return false;
        door.ticks += door.ticks < target ? 1 : -1;
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BigDoorBlockEntity door) {
        BigDoorBlock block = (BigDoorBlock) state.getBlock();
        BigDoorType type = block.type();
        boolean moving = tickTimeline(door, state);
        boolean opening = door.ticks > door.previous;
        if (moving) door.sounds(level, type, door.ticks, opening);
        boolean open = state.getValue(BigDoorBlock.OPEN);
        boolean clear = open && door.ticks >= type.duration * 3 / 4;
        if (clear != state.getValue(BigDoorBlock.PASSABLE)) block.setPassable(level, pos, clear);
        // Airlocks and elevators start their self-closing timer once they're all the way open.
        if (moving && opening && door.ticks == type.duration && (type.selfClosing() || type == BigDoorType.AIRLOCK && block.secure())) {
            level.scheduleTick(pos, block, type.autoClose);
        }
        // Anything caught in the doorway while it shuts gets shoved out (and hurt while it's still moving).
        if (!open && door.ticks < type.duration * 3 / 4 && (moving || level.getGameTime() % 5 == 0)) {
            DoorCrush.apply(level, block.closedBox(pos, state), state.getValue(BigDoorBlock.FACING), moving);
        }
        if (door.cyclePartner != null) door.tickCycle(level, block, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BigDoorBlockEntity door) {
        boolean moving = tickTimeline(door, state);
        if (door.cycleTicks > 0) {
            door.cycleTicks--;
            door.mist(level, state);
        }
        if (!moving) return;
        boolean opening = door.ticks > door.previous;
        Direction facing = state.getValue(BigDoorBlock.FACING);
        Direction right = BigDoorBlock.right(facing);
        Direction front = facing.getOpposite();
        int t = door.ticks;
        switch (door.type()) {
            // Steam bursts out of the seal as the bolts let go (and again as it locks).
            case BULKHEAD -> {
                if (t >= BOLTS_END - 2 && t <= BOLTS_END + 6) door.ring(level, pos, right, front, 1, 1, 0.9, 6, 0.95, ParticleTypes.CLOUD);
            }
            case IRIS -> {
                if (t >= 1 && t <= IRIS_START + 2) door.ring(level, pos, right, front, 1.5, 1.5, 17 / 16.0, 4, 0.72, ParticleTypes.ELECTRIC_SPARK);
            }
            case JAW -> {
                if (t >= 2 && t <= JAW_RELEASE) {
                    // puffs along the toothed seams, which run through the middle of the door
                    for (int i = 0; i < 4; i++) {
                        boolean vertical = level.random.nextBoolean();
                        double a = level.random.nextDouble() * 2;
                        door.puff(level, pos, right, front, vertical ? 1 : a, vertical ? a : 1, 0.6, ParticleTypes.CLOUD, 0.04);
                    }
                }
            }
            case VAULT -> {
                if (t >= VAULT_BOLTS_END - 2 && t <= VAULT_BOLTS_END + 6) door.ring(level, pos, right, front, 1.5, 1.5, 20 / 16.0, 8, 0.85, ParticleTypes.CLOUD);
                if (opening && t > VAULT_PUSH_END && t < VAULT_PUSH_END + 30 && t % 3 == 0) {
                    door.puff(level, pos, right, front, 0.2, 1.4, 0.95, ParticleTypes.SMOKE, 0.01);
                }
            }
            case CELL -> {
                if (t <= CELL_CLAMPS + 2) {
                    for (double x : new double[]{2 / 16.0, 30 / 16.0}) door.puff(level, pos, right, front, x, 0.15, 0.85, ParticleTypes.CLOUD, 0.03);
                }
            }
            case AIRLOCK -> {
                if (t >= 2 && t <= AIRLOCK_UNSEAL) {
                    for (int i = 0; i < 3; i++) {
                        double a = level.random.nextDouble();
                        door.puff(level, pos, right, front, a < 0.5 ? 2 - 2.5 / 16 : a * 2, a < 0.5 ? a * 4 : 2 - 2.5 / 16, 0.8, ParticleTypes.CLOUD, 0.04);
                    }
                }
            }
            default -> { }
        }
    }

    /** Particles in a ring around a round door (radius in blocks, centre cx, cy in blocks from the origin corner). */
    private void ring(Level level, BlockPos pos, Direction right, Direction front, double cx, double cy, double radius, int n, double depth,
                      ParticleOptions particle) {
        for (int i = 0; i < n; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double px = cx + Math.cos(a) * radius;
            double py = cy + Math.sin(a) * radius;
            double x = pos.getX() + 0.5 + right.getStepX() * (px - 0.5) + front.getStepX() * (depth - 0.5);
            double y = pos.getY() + py;
            double z = pos.getZ() + 0.5 + right.getStepZ() * (px - 0.5) + front.getStepZ() * (depth - 0.5);
            double speed = 0.05 + level.random.nextDouble() * 0.06;
            level.addParticle(particle, x, y, z,
                    front.getStepX() * speed + Math.cos(a) * right.getStepX() * 0.03, Math.sin(a) * 0.03 + 0.01,
                    front.getStepZ() * speed + Math.cos(a) * right.getStepZ() * 0.03);
        }
    }

    /** One particle at door-space (x, y) in blocks, depth in blocks from the back of the origin block, drifting out the front. */
    private void puff(Level level, BlockPos pos, Direction right, Direction front, double px, double py, double depth, ParticleOptions particle,
                      double speed) {
        double x = pos.getX() + 0.5 + right.getStepX() * (px - 0.5) + front.getStepX() * (depth - 0.5);
        double y = pos.getY() + py;
        double z = pos.getZ() + 0.5 + right.getStepZ() * (px - 0.5) + front.getStepZ() * (depth - 0.5);
        level.addParticle(particle, x, y, z, front.getStepX() * speed, 0.01, front.getStepZ() * speed);
    }

    // ---- sounds ---------------------------------------------------------------------------------

    private void sounds(Level level, BigDoorType type, int t, boolean opening) {
        int d = type.duration;
        switch (type) {
            case DOUBLE -> {
                if (opening ? t == 1 : t == d - 1) play(level, ModSounds.DOOR_SLIDE.get(), 1f, opening ? 1f : 0.9f);
            }
            case BULKHEAD -> {
                if (t == (opening ? 1 : WHEEL_END - 1)) play(level, ModSounds.DOOR_WHEEL.get(), 1f, 1f);
                if (t == (opening ? BOLTS_START : BOLTS_END)) play(level, ModSounds.DOOR_BOLTS.get(), 1f, opening ? 1f : 0.9f);
                if (opening && t == BOLTS_END - 2) play(level, ModSounds.DOOR_HISS.get(), 1f, 1f);
                if (!opening && t == 4) play(level, ModSounds.DOOR_HISS.get(), 0.7f, 1.3f);
                if (opening ? t == BOLTS_END + 1 : t == d - 1) play(level, SoundEvents.IRON_DOOR_OPEN, 1f, 0.5f);
                if (!opening && t == BOLTS_END + 1) play(level, ModSounds.DOOR_THUD.get(), 1f, 1.2f);
            }
            case BLAST -> {
                if ((d - t) % 28 == 1 || t % 28 == 1) play(level, ModSounds.DOOR_ALARM.get(), 1.4f, 1f);
                if (t > BLAST_WARNING && (t - BLAST_WARNING) % 40 == 1) play(level, ModSounds.DOOR_GRIND.get(), 1.5f, 0.9f);
                if (!opening && t == BLAST_WARNING) play(level, ModSounds.DOOR_THUD.get(), 2f, 0.7f);
            }
            case SHUTTER -> {
                if ((opening ? t - 1 : d - 1 - t) % 20 == 0) play(level, ModSounds.DOOR_RATTLE.get(), 1f, opening ? 1f : 0.9f);
                if (!opening && t == 0) play(level, ModSounds.DOOR_THUD.get(), 0.7f, 1.5f);
            }
            case IRIS -> {
                if (opening && t == 1) play(level, ModSounds.DOOR_LATCH.get(), 0.8f, 1.3f);
                if (opening ? t == IRIS_START : t == d - 1) play(level, ModSounds.DOOR_IRIS.get(), 1f, opening ? 1f : 0.85f);
                if (!opening && t == 0) play(level, ModSounds.DOOR_LATCH.get(), 1f, 0.9f);
            }
            case JAW -> {
                if (opening && t == 1) {
                    play(level, ModSounds.DOOR_HISS.get(), 0.6f, 1.4f);
                    play(level, ModSounds.DOOR_LATCH.get(), 1f, 1f);
                }
                if (opening ? t == JAW_RELEASE : t == d - 1) play(level, ModSounds.DOOR_JAW.get(), 1f, opening ? 1f : 0.9f);
                if (!opening && t == 2) play(level, ModSounds.DOOR_THUD.get(), 0.7f, 1.4f);
                if (!opening && t == 0) play(level, ModSounds.DOOR_LATCH.get(), 1f, 0.8f);
            }
            case VAULT -> {
                if (opening && t == 1) play(level, ModSounds.DOOR_ALARM.get(), 0.8f, 0.6f);
                if (t == (opening ? 1 : VAULT_SPIN_END - 1)) play(level, ModSounds.DOOR_WHEEL.get(), 1.2f, 0.7f);
                if (t == (opening ? VAULT_BOLTS_START : VAULT_BOLTS_END)) play(level, ModSounds.DOOR_BOLTS.get(), 1.4f, 0.7f);
                if (opening && t == VAULT_BOLTS_END) play(level, ModSounds.DOOR_HISS.get(), 1.2f, 0.8f);
                if (opening ? t == VAULT_PUSH_START : t == VAULT_PUSH_END - 1) play(level, ModSounds.DOOR_HYDRAULIC.get(), 1.2f, opening ? 0.8f : 0.7f);
                if (opening ? t == VAULT_PUSH_END + 1 : t == d - 1) play(level, ModSounds.DOOR_CREAK.get(), 1.4f, 0.8f);
                if (!opening && t == VAULT_PUSH_END) play(level, ModSounds.DOOR_THUD.get(), 1.6f, 0.6f);
                if (!opening && t == VAULT_PUSH_START) play(level, ModSounds.DOOR_THUD.get(), 2f, 0.5f);
            }
            case CELL -> {
                if (opening && t == 1 || !opening && t == CELL_CLAMPS) {
                    play(level, ModSounds.DOOR_HISS.get(), 0.8f, 1.2f);
                    play(level, ModSounds.DOOR_LATCH.get(), 1f, 1.1f);
                }
                if (opening ? t == CELL_CLAMPS : t == d - 1) play(level, ModSounds.DOOR_HYDRAULIC.get(), 1f, opening ? 1f : 0.9f);
                if (!opening && t == CELL_CLAMPS + 1) play(level, ModSounds.DOOR_THUD.get(), 0.9f, 1.1f);
            }
            case AIRLOCK -> {
                if (opening && t == 1) {
                    play(level, ModSounds.DOOR_HISS.get(), 1f, 1.1f);
                    play(level, ModSounds.DOOR_BOLTS.get(), 0.8f, 1.2f);
                }
                if (opening ? t == AIRLOCK_UNSEAL : t == d - 1) play(level, ModSounds.DOOR_SLIDE.get(), 1f, opening ? 0.7f : 0.65f);
                if (!opening && t == AIRLOCK_UNSEAL) play(level, ModSounds.DOOR_THUD.get(), 1f, 1f);
                if (!opening && t == 0) {
                    play(level, ModSounds.DOOR_BOLTS.get(), 0.8f, 1f);
                    play(level, ModSounds.DOOR_HISS.get(), 0.6f, 1.3f);
                }
            }
            case ELEVATOR -> {
                if (opening && t == 1) play(level, ModSounds.DOOR_CHIME.get(), 1f, 1f);
                if (opening ? t == 2 : t == d - 1) play(level, ModSounds.DOOR_SERVO.get(), 0.8f, opening ? 1f : 0.9f);
                if (!opening && t == 0) play(level, ModSounds.DOOR_LATCH.get(), 0.5f, 1.5f);
            }
        }
    }

    private void play(Level level, SoundEvent sound, float volume, float pitch) {
        Vec3 c = centre();
        level.playSound(null, c.x, c.y, c.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    private Vec3 centre() {
        BlockState state = getBlockState();
        BigDoorType type = ((BigDoorBlock) state.getBlock()).type();
        Direction right = BigDoorBlock.right(state.getValue(BigDoorBlock.FACING));
        float half = (state.getValue(BigDoorBlock.WIDTH) - 1) / 2f;
        return new Vec3(worldPosition.getX() + 0.5 + right.getStepX() * half, worldPosition.getY() + type.height / 2.0,
                worldPosition.getZ() + 0.5 + right.getStepZ() * half);
    }

    // ---- airlock cycle --------------------------------------------------------------------------

    /** Shuts the partner door, then sprays the chamber, then opens this one. */
    void startCycle(Level level, BlockPos partner) {
        cyclePartner = partner.immutable();
        waitingForPartner = true;
        cycleTicks = 0;
        BlockState ps = level.getBlockState(partner);
        if (ps.getBlock() instanceof BigDoorBlock other) other.setOpen(level, partner, false);
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_CYCLE, 1);
    }

    void cancelCycle(Level level) {
        if (cyclePartner == null) return;
        cyclePartner = null;
        cycleTicks = 0;
        waitingForPartner = false;
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_CYCLE, 0);
    }

    public boolean cycling() {
        return cyclePartner != null || cycleTicks > 0;
    }

    private void tickCycle(Level level, BigDoorBlock block, BlockState state) {
        BlockPos partner = cyclePartner;
        if (partner == null) return;
        BlockState ps = level.getBlockState(partner);
        if (!(ps.getBlock() instanceof BigDoorBlock other) || !(level.getBlockEntity(partner) instanceof BigDoorBlockEntity pd)) {
            // the other door is gone: just open
            finishCycle(level, block);
            return;
        }
        if (waitingForPartner) {
            if (ps.getValue(BigDoorBlock.OPEN)) other.setOpen(level, partner, false);
            if (!ps.getValue(BigDoorBlock.OPEN) && pd.ticks == 0) {
                waitingForPartner = false;
                cycleTicks = AIRLOCK_CYCLE;
                level.blockEvent(worldPosition, block, EVENT_CYCLE, AIRLOCK_CYCLE);
                Vec3 c = chamber(level, state, partner).getCenter();
                level.playSound(null, c.x, c.y, c.z, ModSounds.DOOR_SPRAY.get(), SoundSource.BLOCKS, 1.2f, 1f);
            }
            return;
        }
        if (--cycleTicks % 10 == 0 && level instanceof ServerLevel world) {
            for (LivingEntity e : world.getEntitiesOfClass(LivingEntity.class, chamber(level, state, partner), DeconSprayerBlockEntity::shouldSpray)) {
                DeconSprayerBlockEntity.spray(world, e);
            }
        }
        if (cycleTicks <= 0) finishCycle(level, block);
    }

    private void finishCycle(Level level, BigDoorBlock block) {
        cyclePartner = null;
        cycleTicks = 0;
        waitingForPartner = false;
        cycleReady = true;
        block.setOpen(level, worldPosition, true);
        cycleReady = false;
    }

    /** The space between this airlock door and its partner. */
    AABB chamber(Level level, BlockState state, BlockPos partner) {
        BlockState ps = level.getBlockState(partner);
        BigDoorBlock block = (BigDoorBlock) state.getBlock();
        AABB a = block.closedBox(worldPosition, state);
        AABB b = ps.getBlock() instanceof BigDoorBlock other ? other.closedBox(partner, ps) : a;
        return a.minmax(b);
    }

    /** Client: decon mist filling the chamber while the cycle runs. */
    private void mist(Level level, BlockState state) {
        BlockPos partner = BigDoorBlock.findPartner(level, worldPosition, state);
        if (partner == null) return;
        AABB box = chamber(level, state, partner).deflate(0.1, 0.05, 0.1);
        for (int i = 0; i < 6; i++) {
            double x = Mth.lerp(level.random.nextDouble(), box.minX, box.maxX);
            double y = Mth.lerp(level.random.nextDouble(), box.minY, box.maxY);
            double z = Mth.lerp(level.random.nextDouble(), box.minZ, box.maxZ);
            level.addParticle(ParticleTypes.CLOUD, x, y, z, 0, -0.01, 0);
        }
        double x = Mth.lerp(level.random.nextDouble(), box.minX, box.maxX);
        double z = Mth.lerp(level.random.nextDouble(), box.minZ, box.maxZ);
        level.addParticle(ParticleTypes.FALLING_WATER, x, box.maxY - 0.1, z, 0, 0, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_CYCLE) {
            if (level != null && level.isClientSide) cycleTicks = param;
            return true;
        }
        return super.triggerEvent(id, param);
    }

    // ---- elevator floor display -----------------------------------------------------------------

    public int floor() { return floor; }

    public static String floorLabel(int floor) {
        return floor < 0 ? "B" : floor == 0 ? "G" : String.valueOf(floor);
    }

    void cycleFloor() {
        floor = floor >= 9 ? -1 : floor + 1;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Floor", floor);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Floor")) floor = tag.getInt("Floor");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Floor", floor);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---- timeline -------------------------------------------------------------------------------

    /** Ticks into the opening sequence, between frames. */
    public float time(float partial) {
        return Mth.lerp(partial, previous, ticks);
    }

    /** Ticks into the opening sequence right now. */
    public int ticks() { return ticks; }

    /** True while the door is opening or closing. */
    public boolean moving() {
        return ticks != previous || ticks != (getBlockState().getValue(BigDoorBlock.OPEN) ? type().duration : 0);
    }

    /** Eases 0..1 over the part of the timeline from {@code start} to {@code end}. */
    public static float phase(float time, float start, float end) {
        float t = Mth.clamp((time - start) / (end - start), 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
