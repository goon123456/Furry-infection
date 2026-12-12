package com.latexoutbreak.gas;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A drifting cloud of goo gas. It settles near the floor, wanders, pushes away from other clouds and splits off new
 * clouds while it's thick, so gas creeps through open doors and vents to fill a lab. Closed doors and walls stop it.
 * Breathing it slowly infects you unless your mask or hazmat hood has a working filter. It thins out over about two
 * minutes (much faster near an Air Scrubber).
 */
public class GasCloud extends Entity {
    public static final float MAX = 10f;
    private static final EntityDataAccessor<Integer> STRAIN = SynchedEntityData.defineId(GasCloud.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> AMOUNT = SynchedEntityData.defineId(GasCloud.class, EntityDataSerializers.FLOAT);
    /** Most clouds allowed within 16 blocks of each other, so a leak can't fill the world. */
    private static final int CROWD = 14;

    public GasCloud(EntityType<? extends GasCloud> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static GasCloud spawn(Level level, Vec3 at, Strain strain, float amount) {
        GasCloud cloud = new GasCloud(GasRegistry.GAS_CLOUD.get(), level);
        cloud.setPos(at);
        cloud.setStrain(strain);
        cloud.setAmount(amount);
        level.addFreshEntity(cloud);
        return cloud;
    }

    /** Feeds an existing cloud near {@code at}, or starts a new one. */
    public static void leak(Level level, Vec3 at, Strain strain, float amount) {
        List<GasCloud> near = level.getEntitiesOfClass(GasCloud.class, new AABB(at, at).inflate(2.5), c -> c.strain() == strain);
        if (!near.isEmpty()) {
            GasCloud c = near.get(0);
            c.setAmount(Math.min(MAX, c.amount() + amount));
        } else if (level.getEntitiesOfClass(GasCloud.class, new AABB(at, at).inflate(16)).size() < CROWD) {
            spawn(level, at, strain, amount);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STRAIN, Strain.DARK.ordinal());
        builder.define(AMOUNT, 3f);
    }

    public Strain strain() { return Strain.values()[Mth.clamp(entityData.get(STRAIN), 0, Strain.values().length - 1)]; }
    public void setStrain(Strain strain) { entityData.set(STRAIN, strain.ordinal()); }
    public float amount() { return entityData.get(AMOUNT); }
    public void setAmount(float amount) { entityData.set(AMOUNT, Mth.clamp(amount, 0, MAX)); }

    /** How far the gas reaches from the cloud's centre. */
    public float radius() {
        return 0.8f + Mth.sqrt(amount());
    }

    /** 0..1: how thick the gas is at {@code p} (0 outside the cloud). */
    public float concentrationAt(Vec3 p) {
        // a cloud is a squat layer about two blocks deep, so measure height at half weight
        float r = radius();
        double dy = p.y - (getY() + 1.0);
        double dx = p.x - getX(), dz = p.z - getZ();
        double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 0.25);
        if (d > r || p.y < getY() - 0.5) return 0;
        return (float) (amount() / MAX * (1 - d / r * 0.6));
    }

    /** Removes some gas (scrubbers). */
    public void drain(float by) {
        setAmount(amount() - by);
        if (amount() <= 0.05f && !level().isClientSide) discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientParticles();
            return;
        }
        setAmount(amount() - 0.0015f);
        if (amount() <= 0.05f) {
            discard();
            return;
        }
        Vec3 v = getDeltaMovement().multiply(0.92, 0.9, 0.92);
        v = v.add((random.nextFloat() - 0.5f) * 0.006, -0.002, (random.nextFloat() - 0.5f) * 0.006);
        if (tickCount % 5 == 0) {
            // spread out: push away from neighbouring clouds
            for (GasCloud other : level().getEntitiesOfClass(GasCloud.class, getBoundingBox().inflate(3), c -> c != this)) {
                Vec3 away = position().subtract(other.position());
                double d = Math.max(0.3, away.length());
                v = v.add(away.normalize().scale(0.012 / d).multiply(1, 0, 1));
            }
        }
        move(MoverType.SELF, v);
        if (horizontalCollision) v = v.multiply(-0.4, 1, -0.4);
        setDeltaMovement(v);
        if (tickCount % 20 == 0) {
            infect();
            if (amount() > 3f && random.nextInt(2) == 0) split();
        }
    }

    private void infect() {
        float r = radius();
        for (ServerPlayer player : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r))) {
            float c = concentrationAt(player.getEyePosition());
            if (c <= 0 || Breathing.filtered(player)) continue;
            Infection.infect(player, strain(), c > 0.45f ? 2 : 1, Infection.Source.GAS);
        }
    }

    private void split() {
        if (level().getEntitiesOfClass(GasCloud.class, getBoundingBox().inflate(16)).size() >= CROWD) return;
        float angle = random.nextFloat() * Mth.TWO_PI;
        Vec3 dir = new Vec3(Mth.cos(angle), 0, Mth.sin(angle));
        Vec3 target = position().add(dir.scale(radius() * 0.7));
        // only through open air: walls and shut doors keep the gas in
        if (level().clip(new ClipContext(position().add(0, 0.25, 0), target.add(0, 0.25, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) return;
        if (!level().noCollision(this, getBoundingBox().move(target.subtract(position())))) return;
        GasCloud child = spawn(level(), target, strain(), amount() * 0.4f);
        child.setDeltaMovement(dir.scale(0.05));
        setAmount(amount() * 0.6f);
    }

    private void clientParticles() {
        float r = radius();
        int color = strain().liquidColor();
        int n = 1 + (int) (r * r * 0.35f);
        if (tickCount % 2 != 0) return;
        for (int i = 0; i < n; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(random.nextDouble()) * r;
            double y = random.nextDouble() * r * 0.75;
            float alpha = 0.18f + 0.3f * amount() / MAX;
            int argb = FastColor.ARGB32.color((int) (alpha * 255), FastColor.ARGB32.red(color), FastColor.ARGB32.green(color), FastColor.ARGB32.blue(color));
            level().addParticle(ColorParticleOption.create(GasRegistry.GAS_PARTICLE.get(), argb),
                    getX() + Math.cos(a) * d, getY() + y, getZ() + Math.sin(a) * d,
                    (random.nextDouble() - 0.5) * 0.01, 0.002, (random.nextDouble() - 0.5) * 0.01);
        }
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean shouldBeSaved() { return true; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setStrain(Strain.values()[Mth.clamp(tag.getInt("Strain"), 0, Strain.values().length - 1)]);
        setAmount(tag.getFloat("Amount"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Strain", strain().ordinal());
        tag.putFloat("Amount", amount());
    }
}
