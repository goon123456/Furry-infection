package com.latexoutbreak.lab;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import org.jetbrains.annotations.Nullable;

/**
 * A cage holding one captured creature or player. Put a lead on it to drag it around, and drag it to an open cryo
 * chamber to freeze whatever is inside. The captive can't get out alone: anyone else can open it (empty hand) or
 * break it open (three hits).
 */
public class CageEntity extends Entity implements Leashable, GeoEntity {
    private static final EntityDataAccessor<Boolean> OPENING = SynchedEntityData.defineId(CageEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int OPEN_TICKS = 14;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation RATTLE = RawAnimation.begin().thenLoop("rattle");
    private static final RawAnimation OPEN = RawAnimation.begin().thenPlayAndHold("open");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private LeashData leashData;
    private boolean releasing;
    private int openTicks;
    private int hits;

    public CageEntity(EntityType<? extends CageEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OPENING, false);
    }

    public boolean isOpening() { return entityData.get(OPENING); }
    public boolean isReleasing() { return releasing; }
    public Entity captive() { return getFirstPassenger(); }

    /** Starts the door animation; the captive steps out when it finishes. */
    public void open() {
        if (isOpening()) return;
        entityData.set(OPENING, true);
        level().playSound(null, blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 0.9f);
    }

    /** Lets the captive out immediately (used when loading it into a cryo chamber). */
    public void releaseCaptive() {
        releasing = true;
        ejectPassengers();
        releasing = false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        move(MoverType.SELF, getDeltaMovement());
        double friction = onGround() ? 0.55 : 0.98;
        setDeltaMovement(getDeltaMovement().multiply(friction, 0.98, friction));
        if (!level().isClientSide) {
            Leashable.tickLeash(this);
            if (isOpening() && ++openTicks >= OPEN_TICKS) {
                Entity captive = captive();
                releaseCaptive();
                if (captive != null) {
                    Vec3 front = Vec3.directionFromRotation(0, getYRot()).scale(-1.1);
                    captive.teleportTo(getX() + front.x, getY(), getZ() + front.z);
                }
                breakApart();
            }
        }
    }

    private void breakApart() {
        if (level() instanceof ServerLevel server) {
            dropLeash(true, true);
            spawnAtLocation(new ItemStack(LabRegistry.CAGE_ITEM.get()));
        }
        discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.getVehicle() == this) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (held.is(Items.LEAD) && canBeLeashed()) {
            setLeashedTo(player, true);
            if (!player.getAbilities().instabuild) held.shrink(1);
            return InteractionResult.CONSUME;
        }
        if (isLeashed() && getLeashHolder() == player) {
            dropLeash(true, !player.getAbilities().instabuild);
            return InteractionResult.CONSUME;
        }
        if (held.isEmpty()) {
            if (captive() != null) open();
            else breakApart();
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || level().isClientSide || isRemoved()) return false;
        Entity attacker = source.getEntity();
        if (attacker != null && attacker == captive()) return false;
        boolean creative = attacker instanceof Player p && p.getAbilities().instabuild;
        level().playSound(null, blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1f, 0.8f);
        if (creative || ++hits >= 3) {
            if (captive() != null) open();
            else breakApart();
        }
        return true;
    }

    // ---- passengers ------------------------------------------------------------------------------

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && !(passenger instanceof CageEntity);
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, 3.0 / 16.0, 0);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        passenger.setYBodyRot(getYRot());
    }

    // ---- physics -------------------------------------------------------------------------------

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isPushable() { return true; }

    @Override
    public void push(Entity other) {
        if (other.getVehicle() != this && !other.hasPassenger(this)) super.push(other);
    }

    // ---- leash ---------------------------------------------------------------------------------

    @Override public @Nullable LeashData getLeashData() { return leashData; }
    @Override public void setLeashData(@Nullable LeashData data) { this.leashData = data; }

    @Override
    public void elasticRangeLeashBehaviour(Entity holder, float distance) {
        // Pull firmly enough to drag the extra weight along.
        Vec3 pull = holder.position().subtract(position()).normalize().scale(Math.min(0.4, (distance - 3) * 0.08));
        setDeltaMovement(getDeltaMovement().add(pull.x, 0, pull.z));
    }

    // ---- saving --------------------------------------------------------------------------------

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        leashData = readLeashData(tag);
        hits = tag.getInt("Hits");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        writeLeashData(tag, leashData);
        tag.putInt("Hits", hits);
    }

    // ---- animation -----------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            if (isOpening()) return state.setAndContinue(OPEN);
            return state.setAndContinue(captive() != null ? RATTLE : IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
