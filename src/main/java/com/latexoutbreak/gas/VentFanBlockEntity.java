package com.latexoutbreak.gas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pushes gas clouds along the fan's direction; on the client, spins the blades. */
public class VentFanBlockEntity extends BlockEntity {
    private float speed;
    private float angle;
    private float previousAngle;

    public VentFanBlockEntity(BlockPos pos, BlockState state) {
        super(GasRegistry.VENT_FAN_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VentFanBlockEntity fan) {
        if (state.getValue(VentFanBlock.POWERED) || state.getValue(VentFanBlock.OFFLINE)) return;
        Direction d = state.getValue(VentFanBlock.FACING);
        Vec3 dir = Vec3.atLowerCornerOf(d.getNormal());
        // from 2 blocks behind the fan to REACH blocks in front of it
        AABB box = new AABB(pos).expandTowards(dir.scale(VentFanBlock.REACH)).expandTowards(dir.scale(-2)).inflate(
                d.getAxis() == Direction.Axis.X ? 0 : 1.5, d.getAxis() == Direction.Axis.Y ? 0 : 1.5, d.getAxis() == Direction.Axis.Z ? 0 : 1.5);
        for (GasCloud cloud : level.getEntitiesOfClass(GasCloud.class, box)) {
            Vec3 v = cloud.getDeltaMovement();
            if (v.dot(dir) < 0.18) cloud.setDeltaMovement(v.add(dir.scale(0.03)));
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, VentFanBlockEntity fan) {
        fan.speed = Mth.approach(fan.speed, state.getValue(VentFanBlock.POWERED) || state.getValue(VentFanBlock.OFFLINE) ? 0f : 1f, 0.03f);
        fan.previousAngle = fan.angle;
        fan.angle = fan.angle + fan.speed * 45f;
        if (fan.angle >= 360f) {
            fan.angle -= 360f;
            fan.previousAngle -= 360f;
        }
    }

    public float angle(float partial) {
        return Mth.lerp(partial, previousAngle, angle);
    }
}
