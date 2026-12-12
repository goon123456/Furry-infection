package com.latexoutbreak.gas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Drains nearby gas clouds; on the client, spins the fan and puffs clean air out of the top. */
public class AirScrubberBlockEntity extends BlockEntity {
    private float speed;
    private float angle;
    private float previousAngle;

    public AirScrubberBlockEntity(BlockPos pos, BlockState state) {
        super(GasRegistry.AIR_SCRUBBER_BE.get(), pos, state);
    }

    private static List<GasCloud> clouds(Level level, BlockPos pos) {
        return level.getEntitiesOfClass(GasCloud.class, new AABB(pos).inflate(AirScrubberBlock.RANGE));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirScrubberBlockEntity scrubber) {
        if (state.getValue(AirScrubberBlock.POWERED) || state.getValue(AirScrubberBlock.OFFLINE) || level.getGameTime() % 5 != 0) return;
        boolean working = false;
        for (GasCloud cloud : clouds(level, pos)) {
            double d = Math.sqrt(cloud.distanceToSqr(pos.getCenter()));
            if (d > AirScrubberBlock.RANGE + cloud.radius()) continue;
            cloud.drain(0.05f + 0.3f * (float) Math.max(0, 1 - d / (AirScrubberBlock.RANGE + 1)));
            working = true;
        }
        if (working && level.getGameTime() % 60 == 0) {
            level.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.6f);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AirScrubberBlockEntity scrubber) {
        boolean on = !state.getValue(AirScrubberBlock.POWERED) && !state.getValue(AirScrubberBlock.OFFLINE);
        scrubber.speed = Mth.approach(scrubber.speed, on ? 1f : 0f, 0.02f);
        scrubber.previousAngle = scrubber.angle;
        scrubber.angle += scrubber.speed * 40f;
        if (scrubber.angle >= 360f) {
            scrubber.angle -= 360f;
            scrubber.previousAngle -= 360f;
        }
        if (on && level.random.nextInt(4) == 0 && !clouds(level, pos).isEmpty()) {
            level.addParticle(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    (level.random.nextDouble() - 0.5) * 0.05, 0.12, (level.random.nextDouble() - 0.5) * 0.05);
        }
    }

    public float angle(float partial) {
        return Mth.lerp(partial, previousAngle, angle);
    }
}
