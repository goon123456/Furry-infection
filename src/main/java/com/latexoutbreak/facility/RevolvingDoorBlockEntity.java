package com.latexoutbreak.facility;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.power.Power;
import com.latexoutbreak.security.Lockdown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Turns a revolving door's wings and keeps everyone inside the drum between two of them, so the wings sweep people
 * round. The server moves mobs; each client moves its own player (players move themselves in Minecraft).
 */
public class RevolvingDoorBlockEntity extends BlockEntity {
    /** Degrees per tick: a quarter turn every 3 seconds. */
    public static final float SPEED = 1.5f;
    private static final int EVENT_SYNC = 1;

    private float angle;
    private float previous;
    private boolean running = true;

    public RevolvingDoorBlockEntity(BlockPos pos, BlockState state) {
        super(FacilityRegistry.REVOLVING_DOOR_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RevolvingDoorBlockEntity door) {
        boolean run = !state.getValue(RevolvingDoorBlock.POWERED) && Power.isPowered(level, pos) && !Lockdown.isLocked(level, pos);
        if (run != door.running || level.getGameTime() % 100 == 0) {
            door.running = run;
            level.blockEvent(pos, state.getBlock(), EVENT_SYNC, (run ? 1 : 0) | Math.round(door.angle * 10) << 1);
        }
        door.turn();
        if (door.running && Math.floorMod(Math.round(door.angle / SPEED), Math.round(90 / SPEED)) == 0) {
            level.playSound(null, pos.above(), ModSounds.DOOR_REVOLVE.get(), SoundSource.BLOCKS, 0.5f, 1f);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, door.drum(), e -> !(e instanceof Player) && !e.isSpectator())) {
            door.sweep(e);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RevolvingDoorBlockEntity door) {
        door.turn();
        for (Player p : level.players()) {
            if (p.isLocalPlayer() && !p.isSpectator() && p.getBoundingBox().intersects(door.drum())) door.sweep(p);
        }
    }

    private void turn() {
        previous = angle;
        if (running) angle = (angle + SPEED) % 360f;
        if (previous > angle) previous -= 360f;
    }

    private AABB drum() {
        return new AABB(worldPosition).inflate(1.5, 0, 1.5).expandTowards(0, 1, 0);
    }

    /**
     * Keeps an entity out of the wings: if it overlaps one, it's turned round the centre post until it's clear, in
     * whichever direction is shorter. Since the wings keep turning, anyone in front of one gets carried along.
     */
    private void sweep(Entity e) {
        double cx = worldPosition.getX() + 0.5;
        double cz = worldPosition.getZ() + 0.5;
        double dx = e.getX() - cx;
        double dz = e.getZ() - cz;
        double r = Math.sqrt(dx * dx + dz * dz);
        double hw = e.getBbWidth() / 2;
        if (r > RevolvingDoorBlock.WING + hw || r < 0.05) return;
        double at = Math.toDegrees(Math.atan2(dz, dx));
        double reach = Math.toDegrees(Math.asin(Math.min(1, (hw + 0.06) / Math.max(r, hw + 0.06))));
        for (int k = 0; k < 4; k++) {
            double wing = angle + 90 * k;
            double off = Mth.wrapDegrees(at - wing);
            if (Math.abs(off) >= reach) continue;
            double target = Math.toRadians(wing + (off >= 0 ? reach : -reach) + (off >= 0 ? 0.5 : -0.5));
            double tr = Math.max(r, 0.4);
            Vec3 move = new Vec3(cx + Math.cos(target) * tr - e.getX(), 0, cz + Math.sin(target) * tr - e.getZ());
            if (move.lengthSqr() > 1) move = move.normalize();
            e.move(MoverType.SELF, move);
            return;
        }
    }

    /** Wing angle in degrees (0 = pointing +x, turning towards +z), between frames. */
    public float angle(float partial) {
        return Mth.lerp(partial, previous, angle);
    }

    public boolean running() { return running; }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_SYNC) {
            running = (param & 1) != 0;
            float synced = (param >> 1) / 10f;
            // only snap if we've drifted noticeably, so the wings don't jitter
            if (Math.abs(Mth.wrapDegrees(synced - angle)) > 4) angle = previous = synced;
            return true;
        }
        return super.triggerEvent(id, param);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putFloat("Angle", angle);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        angle = previous = tag.getFloat("Angle");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putFloat("Angle", angle);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
