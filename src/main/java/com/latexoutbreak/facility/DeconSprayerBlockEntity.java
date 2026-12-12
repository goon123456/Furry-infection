package com.latexoutbreak.facility;

import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


/** Runs a sprayer: waits for someone to step under it, then sprays for 3 seconds and rests for 2. */
public class DeconSprayerBlockEntity extends BlockEntity {
    private static final int SPRAY = 60;
    private static final int REST = 40;
    /** How long a human stays decontaminated after a spray: 60 s. */
    public static final int DECON_TICKS = 20 * 60;

    private int spraying;
    private int resting;

    public DeconSprayerBlockEntity(BlockPos pos, BlockState state) {
        super(FacilityRegistry.DECON_SPRAYER_BE.get(), pos, state);
    }

    private static AABB area(BlockPos pos, Direction facing) {
        BlockPos start = pos.relative(facing);
        BlockPos end = pos.relative(facing, 3);
        return AABB.encapsulatingFullBlocks(start, end).deflate(0.05);
    }

    private static boolean shouldSpray(LivingEntity e) {
        if (e instanceof Player p) return !p.isSpectator();
        return e instanceof LatexBeast;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DeconSprayerBlockEntity be) {
        if (state.getValue(DeconSprayerBlock.POWERED) || !com.latexoutbreak.power.Power.isPowered(level, pos)) {
            be.spraying = 0;
            return;
        }
        ServerLevel world = (ServerLevel) level;
        Direction facing = state.getValue(DeconSprayerBlock.FACING);
        AABB area = area(pos, facing);

        if (be.spraying > 0) {
            be.spraying--;
            if (be.spraying % 2 == 0) particles(world, pos, facing);
            if (be.spraying % 10 == 0) {
                for (LivingEntity e : world.getEntitiesOfClass(LivingEntity.class, area, DeconSprayerBlockEntity::shouldSpray)) spray(world, e);
            }
            if (be.spraying == 0) be.resting = REST;
            return;
        }
        if (be.resting > 0) {
            be.resting--;
            return;
        }
        if (world.getGameTime() % 5 != 0) return;
        if (!world.getEntitiesOfClass(LivingEntity.class, area, DeconSprayerBlockEntity::shouldSpray).isEmpty()) {
            be.spraying = SPRAY;
            world.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.7f);
            world.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8f, 1.4f);
        }
    }

    private static void particles(ServerLevel world, BlockPos pos, Direction facing) {
        Vec3 nozzle = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.4));
        Vec3 dir = Vec3.atLowerCornerOf(facing.getNormal());
        for (int i = 0; i < 3; i++) {
            double d = 0.5 + world.random.nextDouble() * 2.2;
            Vec3 p = nozzle.add(dir.scale(d));
            world.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 1, 0.3, 0.3, 0.3, 0.01);
        }
        world.sendParticles(ParticleTypes.FALLING_WATER, nozzle.x, nozzle.y, nozzle.z, 6, 0.3, 0.1, 0.3, 0);
        world.sendParticles(ParticleTypes.SPLASH, nozzle.x + dir.x * 2, nozzle.y + dir.y * 2, nozzle.z + dir.z * 2, 8, 0.4, 0.4, 0.4, 0.1);
        if (world.getGameTime() % 20 == 0) world.playSound(null, pos, SoundEvents.WEATHER_RAIN, SoundSource.BLOCKS, 0.4f, 1.6f);
    }

    private static void spray(ServerLevel world, LivingEntity e) {
        e.clearFire();
        boolean beast = e instanceof LatexBeast || (e instanceof Player p && Infection.isTransformed(p));
        if (!beast) {
            boolean fresh = !e.hasEffect(FacilityRegistry.DECONTAMINATED);
            e.addEffect(new MobEffectInstance(FacilityRegistry.DECONTAMINATED, DECON_TICKS, 0, false, true, true));
            if (fresh && e instanceof ServerPlayer sp && Infection.get(sp).infected()) {
                sp.displayClientMessage(Component.translatable("message.latexoutbreak.decontaminated").withStyle(ChatFormatting.AQUA), true);
            }
            return;
        }
        // The spray strips goo: it burns creatures and slows transformed players.
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1, false, false, true));
        if (e instanceof LatexBeast) {
            e.hurt(world.damageSources().magic(), 2f);
        } else if (e instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("message.latexoutbreak.decon_stings").withStyle(ChatFormatting.GRAY), true);
        }
        world.sendParticles(Infection.particleFor(e instanceof LatexBeast b ? b.strain() : Infection.get((Player) e).strain()),
                e.getX(), e.getY(0.6), e.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
    }
}
