package com.latexoutbreak.entity;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Strain;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The lumen otter: a small, rare, shy creature of glowing teal goo that lives by rivers, swamps and lush caves.
 * It isn't a strain and can't infect anyone. Wild ones flee from people, but hold out a fish and one may come
 * closer; feed it and it may decide to trust you. A tame otter follows you, fights any latex beast it sees (diving
 * after the ones under water), and can be told to sit (sneak + use with an empty hand).
 * <p>
 * Trust can be lost. Hurt it and it turns on you at once. Leave it unfed for days and it grows hungry, then feral:
 * it forgets you and attacks.
 */
public class LumenOtterEntity extends TamableAnimal {
    /** After this long without food a tame otter gets hungry and lets you know... */
    public static final long HUNGRY_AFTER = 3 * 24000L;
    /** ...and after this long it gives up on you. */
    public static final long FERAL_AFTER = 5 * 24000L;
    private static final int TAME_CHANCE = 3;
    private static final int GRUDGE_TICKS = 20 * 60;

    private long lastFed;
    private boolean warnedHungry;
    @Nullable private UUID grudge;
    private int grudgeTicks;
    /** Swimming down after something under water (and, when its breath runs low, on its way back up). */
    private boolean diving, surfacing;

    public LumenOtterEntity(EntityType<? extends TamableAnimal> type, Level world) {
        super(type, world);
        this.moveControl = new com.latexoutbreak.entity.brain.BeastMoveControl(this); // keeps steering while it swims
        var swim = getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY); // and it's an otter
        if (swim != null) swim.setBaseValue(1.0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 18)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 20);
    }

    public static boolean canOtterSpawn(EntityType<LumenOtterEntity> type, LevelAccessor world, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Mob.checkMobSpawnRules(type, world, reason, pos, random) && world.getBlockState(pos.below()).isSolid();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override public boolean canUse() { return !diving && super.canUse(); }
            @Override public boolean canContinueToUse() { return !diving && super.canContinueToUse(); }
        });
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5) {
            @Override public boolean canUse() { return !isTame() && grudge == null && super.canUse(); }
        });
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.3, true));
        this.goalSelector.addGoal(4, new TemptGoal(this, 0.8, this::isFood, true));
        // Shy: wild otters keep their distance unless you're holding a fish.
        this.goalSelector.addGoal(5, new AvoidEntityGoal<>(this, Player.class, 10f, 1.0, 1.45,
                p -> !isTame() && grudge == null && !(p instanceof Player pl && (isFood(pl.getMainHandItem()) || isFood(pl.getOffhandItem())))));
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.1, 8f, 2.5f));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        // A tame otter hunts down latex beasts on sight.
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                t -> isTame() && !isOrderedToSit() && t instanceof LatexBeast));
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                p -> grudge != null && p.getUUID().equals(grudge)));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ItemTags.FISHES);
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal other) { return false; }

    @Override
    @Nullable
    public AgeableMob getBreedOffspring(ServerLevel world, AgeableMob partner) { return null; }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isFood(stack)) {
            if (level().isClientSide) return InteractionResult.CONSUME;
            if (grudge != null && grudge.equals(player.getUUID())) return InteractionResult.PASS; // it won't take food from you yet
            stack.consume(1, player);
            heal(6);
            playSound(SoundEvents.GENERIC_EAT, 0.8f, 1.4f);
            if (isTame()) {
                lastFed = level().getGameTime();
                warnedHungry = false;
                level().broadcastEntityEvent(this, (byte) 7); // hearts
            } else if (random.nextInt(TAME_CHANCE) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                tame(player);
                lastFed = level().getGameTime();
                warnedHungry = false;
                grudge = null;
                setTarget(null);
                getNavigation().stop();
                setOrderedToSit(false);
                level().broadcastEntityEvent(this, (byte) 7);
                player.displayClientMessage(Component.translatable("message.latexoutbreak.otter.tamed").withStyle(ChatFormatting.AQUA), true);
            } else {
                level().broadcastEntityEvent(this, (byte) 6); // smoke: not yet
            }
            return InteractionResult.SUCCESS;
        }
        if (isTame() && isOwnedBy(player) && stack.isEmpty() && player.isShiftKeyDown()) {
            if (!level().isClientSide) {
                setOrderedToSit(!isOrderedToSit());
                jumping = false;
                getNavigation().stop();
                setTarget(null);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        Entity attacker = source.getEntity();
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && attacker instanceof Player player && isTame() && isOwnedBy(player)) {
            betray(player, "message.latexoutbreak.otter.betrayed");
        }
        if (hurt && !level().isClientSide) setOrderedToSit(false);
        return hurt;
    }

    /** Trust is gone: the otter forgets its owner and goes for them. */
    private void betray(@Nullable Player owner, String message) {
        UUID ownerId = getOwnerUUID();
        setTame(false, true);
        setOwnerUUID(null);
        setOrderedToSit(false);
        setInSittingPose(false);
        grudge = ownerId;
        grudgeTicks = GRUDGE_TICKS;
        if (owner != null) {
            setTarget(owner);
            owner.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.RED), false);
        }
        playSound(ModSounds.voice(Strain.FOX).call(), 1.2f, 1.5f);
        if (level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getEyeY() + 0.3, getZ(), 4, 0.3, 0.2, 0.3, 0);
        }
    }

    /** Otters hold their breath for two minutes. */
    @Override
    public int getMaxAirSupply() { return 2400; }

    /**
     * An otter is at home under water: when what it's fighting is below the surface it goes down after it instead
     * of bobbing about overhead, and comes up when it needs air.
     */
    private void dive() {
        diving = false;
        if (getAirSupply() < 100) surfacing = true;
        else if (getAirSupply() > getMaxAirSupply() / 2) surfacing = false;
        LivingEntity target = getTarget();
        if (surfacing || target == null || !target.isAlive() || !isInWater() || !target.isInWater()) return;
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(position());
        if (to.y > 0.2 || to.x * to.x + to.z * to.z > 64) return;
        diving = true;
        double len = to.length();
        if (len > 0.3) setDeltaMovement(getDeltaMovement().add(to.scale(0.06 / len)));
        getLookControl().setLookAt(target, 30f, 30f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        dive();
        if (grudge != null && --grudgeTicks <= 0) {
            grudge = null;
            setTarget(null);
        }
        if (!isTame() || tickCount % 100 != 0) return;
        long hungry = level().getGameTime() - lastFed;
        LivingEntity owner = getOwner();
        if (hungry > FERAL_AFTER) {
            betray(owner instanceof Player p && distanceToSqr(p) < 32 * 32 ? p : null, "message.latexoutbreak.otter.feral");
        } else if (hungry > HUNGRY_AFTER) {
            if (level() instanceof ServerLevel world) {
                world.sendParticles(ParticleTypes.SMOKE, getX(), getEyeY() + 0.2, getZ(), 2, 0.1, 0.1, 0.1, 0);
            }
            if (!warnedHungry && owner instanceof Player p && distanceToSqr(p) < 24 * 24) {
                warnedHungry = true;
                p.displayClientMessage(Component.translatable("message.latexoutbreak.otter.hungry").withStyle(ChatFormatting.GOLD), false);
                playSound(ModSounds.voice(Strain.FOX).ambient(), 1f, 1.8f);
            }
        }
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof TamableAnimal t && t.isTame()) return false;
        if (target instanceof Player p && owner instanceof Player o && !o.canHarmPlayer(p)) return false;
        return true;
    }

    @Override
    public boolean canBeLeashed() { return isTame() && super.canBeLeashed(); }

    @Override
    public boolean removeWhenFarAway(double distance) { return !isTame() && tickCount > 2400 && grudge == null; }

    // Sounds: a small, bright voice
    @Override protected SoundEvent getAmbientSound() { return random.nextInt(3) == 0 ? ModSounds.voice(Strain.FOX).ambient() : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.voice(Strain.FOX).hurt(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.voice(Strain.FOX).death(); }
    @Override public float getVoicePitch() { return 1.75f + (random.nextFloat() - 0.5f) * 0.2f; }
    @Override protected float getSoundVolume() { return 0.6f; }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(ModSounds.GOO_STEP.get(), 0.2f, 1.5f);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("LastFed", lastFed);
        tag.putBoolean("WarnedHungry", warnedHungry);
        if (grudge != null) {
            tag.putUUID("Grudge", grudge);
            tag.putInt("GrudgeTicks", grudgeTicks);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        lastFed = tag.getLong("LastFed");
        warnedHungry = tag.getBoolean("WarnedHungry");
        grudge = tag.hasUUID("Grudge") ? tag.getUUID("Grudge") : null;
        grudgeTicks = tag.getInt("GrudgeTicks");
    }

    /** For tests and commands: pretend it was last fed this many ticks ago. */
    public void setLastFedAgo(long ticks) {
        lastFed = level().getGameTime() - ticks;
        warnedHungry = false;
    }
}
