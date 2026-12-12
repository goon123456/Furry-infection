package com.latexoutbreak.security;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Marks a camera so monitors can find it, and works out where its head is pointing. */
public class CameraBlockEntity extends BlockEntity {
    /** How far the head turns to each side, in degrees. */
    public static final float SWEEP = 35f;
    /** How far the head looks down, in degrees. */
    public static final float TILT = 25f;

    public CameraBlockEntity(BlockPos pos, BlockState state) {
        super(SecurityRegistry.CAMERA_BE.get(), pos, state);
    }

    /** The head's turn from straight ahead, in degrees (positive = to the camera's left). */
    public static float sweep(BlockPos pos, float time) {
        float phase = (pos.asLong() % 628) / 100f;
        return Mth.sin(time / 50f + phase) * SWEEP;
    }
}
