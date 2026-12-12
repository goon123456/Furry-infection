package com.latexoutbreak.lab;

import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Optional;
import java.util.UUID;

/**
 * Holds one frozen creature (saved as NBT) or one frozen player (held in place every tick).
 * Open the door to let them out. A syringe draws the occupant's serum.
 */
public class CryoChamberBlockEntity extends BlockEntity implements GeoBlockEntity {
    private static final RawAnimation OPEN = RawAnimation.begin().thenPlayAndHold("open");
    private static final RawAnimation OPENED = RawAnimation.begin().thenLoop("opened");
    private static final RawAnimation CLOSE = RawAnimation.begin().thenPlayAndHold("close");
    private static final RawAnimation CLOSED = RawAnimation.begin().thenLoop("closed");
    private static final RawAnimation HUM = RawAnimation.begin().thenLoop("hum");
    private static final int SERUM_COOLDOWN = 20 * 30;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private CompoundTag mob;
    @Nullable private UUID player;
    private long serumReady;

    // client-side
    @Nullable private Boolean shownOpen;
    @Nullable private Entity renderMob;
    private int openTicks = 99;

    public CryoChamberBlockEntity(BlockPos pos, BlockState state) {
        super(LabRegistry.CRYO_CHAMBER_BE.get(), pos, state);
    }

    public boolean isOpen() { return getBlockState().getValue(CryoChamberBlock.OPEN); }
    public boolean isOccupied() { return mob != null || player != null; }
    public Direction facing() { return getBlockState().getValue(CryoChamberBlock.FACING); }

    /** Bottom centre of the 2x2 footprint, standing on the pod floor. */
    public Vec3 center() {
        Direction f = facing();
        Vec3 off = Vec3.atLowerCornerOf(CryoChamberBlock.left(f).getNormal())
                .add(Vec3.atLowerCornerOf(CryoChamberBlock.back(f).getNormal())).scale(0.5);
        return Vec3.atBottomCenterOf(worldPosition).add(off).add(0, 4.0 / 16.0, 0);
    }

    private Vec3 inFront() {
        Vec3 c = center();
        return new Vec3(c.x, worldPosition.getY(), c.z).add(Vec3.atLowerCornerOf(facing().getNormal()).scale(1.7));
    }

    // ---- interaction ---------------------------------------------------------------------------

    public void use(Player user) {
        if (isOpen() && !isOccupied()) {
            CageEntity cage = findCage(user);
            if (cage != null) {
                load(cage, user);
                return;
            }
        }
        setOpen(!isOpen());
        if (isOpen()) release();
    }

    /** A cage with someone in it, on a lead held by this player, close enough to load. */
    private @Nullable CageEntity findCage(Player user) {
        AABB area = new AABB(worldPosition).inflate(8);
        for (CageEntity cage : level.getEntitiesOfClass(CageEntity.class, area)) {
            if (cage.getLeashHolder() == user && cage.captive() != null && !cage.isOpening()) return cage;
        }
        return null;
    }

    private void load(CageEntity cage, Player user) {
        Entity captive = cage.captive();
        cage.releaseCaptive();
        cage.dropLeash(true, false);
        cage.discard();
        // The empty cage and the lead go back to whoever loaded the chamber.
        if (!user.getAbilities().instabuild) {
            for (ItemStack back : new ItemStack[]{new ItemStack(LabRegistry.CAGE_ITEM.get()), new ItemStack(Items.LEAD)}) {
                if (!user.getInventory().add(back)) user.drop(back, false);
            }
        }

        if (captive instanceof ServerPlayer p) {
            player = p.getUUID();
            Capture.wakeUp(p);
            hold(p);
        } else if (captive instanceof LivingEntity living) {
            Capture.wakeUp(living);
            CompoundTag tag = new CompoundTag();
            if (living.save(tag)) {
                mob = tag;
                living.discard();
            }
        }
        setOpen(false);
        ServerLevel server = (ServerLevel) level;
        Vec3 c = center();
        server.playSound(null, worldPosition, SoundEvents.POWDER_SNOW_PLACE, SoundSource.BLOCKS, 1.2f, 0.7f);
        server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 0.6f);
        server.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 1, c.z, 40, 0.3, 0.8, 0.3, 0.02);
        changed();
    }

    /** Lets whoever is inside out. */
    public void release() {
        if (!(level instanceof ServerLevel server)) return;
        Vec3 out = inFront();
        if (mob != null) {
            CompoundTag tag = mob;
            mob = null;
            Entity freed = EntityType.loadEntityRecursive(tag, server, e -> {
                e.moveTo(out.x, out.y, out.z, facing().toYRot(), 0f);
                return e;
            });
            if (freed != null) {
                if (freed instanceof LivingEntity living) living.setTicksFrozen(120);
                server.addFreshEntity(freed);
            }
        }
        if (player != null) {
            ServerPlayer p = server.getServer().getPlayerList().getPlayer(player);
            player = null;
            if (p != null) {
                Capture.unfreeze(p);
                p.setTicksFrozen(0);
                if (p.level() == server) p.connection.teleport(out.x, out.y, out.z, facing().toYRot(), 0f);
            }
        }
        server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 1.2f);
        server.sendParticles(ParticleTypes.CLOUD, out.x, out.y + 1, out.z, 20, 0.3, 0.6, 0.3, 0.02);
        changed();
    }

    public void extractSerum(Player user, ItemStack syringe) {
        Strain strain = occupantStrain();
        long now = level.getGameTime();
        if (strain == null || strain == Strain.NONE) {
            user.displayClientMessage(Component.translatable("message.latexoutbreak.chamber_no_serum").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (now < serumReady) {
            user.displayClientMessage(Component.translatable("message.latexoutbreak.chamber_recharging", (serumReady - now) / 20 + 1)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        serumReady = now + SERUM_COOLDOWN;
        SyringeItem.fill(user, syringe, SyringeContents.of(strain));
        setChanged();
    }

    private @Nullable Strain occupantStrain() {
        if (mob != null) {
            Optional<EntityType<?>> type = EntityType.by(mob);
            if (type.isPresent()) {
                for (Strain s : Strain.values()) {
                    if (s != Strain.NONE && Infection.beastFor(s) == type.get()) return s;
                }
            }
            return null;
        }
        if (player != null && level instanceof ServerLevel server) {
            ServerPlayer p = server.getServer().getPlayerList().getPlayer(player);
            return p != null ? Infection.beastStrain(p) : null;
        }
        return null;
    }

    private void setOpen(boolean open) {
        Block block = getBlockState().getBlock();
        for (BlockPos p : CryoChamberBlock.parts(worldPosition, facing())) {
            BlockState s = level.getBlockState(p);
            if (s.is(block) && s.getValue(CryoChamberBlock.OPEN) != open) level.setBlock(p, s.setValue(CryoChamberBlock.OPEN, open), Block.UPDATE_ALL);
        }
        Vec3 c = center();
        level.playSound(null, c.x, c.y + 1, c.z, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.7f);
        level.playSound(null, c.x, c.y + 1, c.z, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, open ? 1.3f : 0.9f);
        if (open) level.playSound(null, c.x, c.y + 2, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 0.5f);
    }

    /** A filled syringe used on the pod injects whoever is frozen inside. */
    public void injectOccupant(Player user, ItemStack syringe) {
        SyringeContents dose = SyringeItem.contents(syringe);
        boolean worked = false;
        if (player != null && level instanceof ServerLevel server) {
            ServerPlayer p = server.getServer().getPlayerList().getPlayer(player);
            if (p != null) {
                worked = switch (dose.kind()) {
                    case STRAIN -> { Infection.injectSerum(p, dose.strain()); yield true; }
                    case ANTISERUM, PURIFIED -> com.latexoutbreak.item.AntiserumItem.apply(p, dose.kind() == SyringeContents.Kind.PURIFIED);
                    case EMPTY -> false;
                };
            }
        } else if (mob != null && dose.kind() == SyringeContents.Kind.STRAIN) {
            worked = convertMob(dose.strain());
        }
        if (!worked) {
            user.displayClientMessage(Component.translatable("message.latexoutbreak.syringe_no_effect").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        SyringeItem.setContents(syringe, SyringeContents.EMPTY);
        Vec3 c = center();
        level.playSound(null, c.x, c.y + 1, c.z, SoundEvents.HONEY_DRINK, SoundSource.BLOCKS, 0.8f, 1.4f);
        if (level instanceof ServerLevel server) {
            server.sendParticles(new net.minecraft.core.particles.DustParticleOptions(
                    Vec3.fromRGB24(dose.kind() == SyringeContents.Kind.STRAIN ? dose.strain().liquidColor() : 0xb0e0ff).toVector3f(), 1.5f),
                    c.x, c.y + 1.2, c.z, 30, 0.4, 0.7, 0.4, 0.0);
        }
        changed();
    }

    /** Turns the frozen villager (or a beast of another strain) into a beast of this strain, still frozen. */
    private boolean convertMob(Strain strain) {
        if (!(level instanceof ServerLevel server)) return false;
        Entity old = EntityType.create(mob, server).orElse(null);
        boolean convertible = old instanceof net.minecraft.world.entity.npc.AbstractVillager
                || (old instanceof LatexBeast beast && beast.strain() != strain);
        if (!convertible) return false;
        Entity beast = Infection.beastFor(strain).create(server);
        if (beast == null) return false;
        beast.moveTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), 0f);
        if (old.hasCustomName()) beast.setCustomName(old.getCustomName());
        if (beast instanceof net.minecraft.world.entity.Mob m) m.setPersistenceRequired();
        CompoundTag tag = new CompoundTag();
        if (!beast.save(tag)) return false;
        mob = tag;
        level.playSound(null, worldPosition, com.latexoutbreak.ModSounds.TRANSFORM.get(), SoundSource.BLOCKS, 1f, 1f);
        return true;
    }

    // ---- ticking: keep a frozen player in place ----------------------------------------------

    public void serverTick() {
        if (player == null || !(level instanceof ServerLevel server)) return;
        ServerPlayer p = server.getServer().getPlayerList().getPlayer(player);
        if (p == null) return;                         // offline: they'll still be inside when they come back
        if (!p.isAlive() || p.level() != server || p.isSpectator()) {
            player = null;
            Capture.unfreeze(p);
            changed();
            return;
        }
        hold(p);
    }

    private void hold(ServerPlayer p) {
        Vec3 c = center();
        if (p.position().distanceToSqr(c) > 0.04) p.connection.teleport(c.x, c.y, c.z, facing().toYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.setTicksFrozen(Math.max(p.getTicksFrozen(), p.getTicksRequiredToFreeze() - 1));
        Capture.markFrozen(p);
    }

    // ---- saving and syncing ----------------------------------------------------------------------

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (mob != null) tag.put("Mob", mob);
        if (player != null) tag.putUUID("Player", player);
        tag.putLong("SerumReady", serumReady);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        mob = tag.contains("Mob") ? tag.getCompound("Mob") : null;
        player = tag.hasUUID("Player") ? tag.getUUID("Player") : null;
        serumReady = tag.getLong("SerumReady");
        renderMob = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Synced", true);   // never empty: an empty update is ignored, so an emptied pod would never clear
        if (mob != null) tag.put("Mob", mob);
        if (player != null) tag.putUUID("Player", player);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---- client rendering helpers ----------------------------------------------------------------

    /** The frozen creature, rebuilt from its saved data for drawing. Client only. */
    public @Nullable Entity renderMob() {
        if (mob == null || level == null) return null;
        if (renderMob == null) {
            renderMob = EntityType.create(mob, level).orElse(null);
            if (renderMob != null) {
                renderMob.setYRot(facing().toYRot());
                renderMob.setYBodyRot(facing().toYRot());
                renderMob.setYHeadRot(facing().toYRot());
            }
        }
        return renderMob;
    }

    public boolean showsFrost() {
        return mob != null || player != null;
    }

    public AABB renderBox() {
        Vec3 c = center();
        return new AABB(c.x - 1.5, worldPosition.getY(), c.z - 1.5, c.x + 1.5, worldPosition.getY() + 3.5, c.z + 1.5);
    }

    /** Cold mist drifting inside an occupied pod, and steam pouring out while it opens. */
    public void clientTick() {
        if (level == null) return;
        var rng = level.random;
        Vec3 c = center();
        if (isOccupied() && rng.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SNOWFLAKE, c.x + (rng.nextDouble() - 0.5) * 1.4, c.y + rng.nextDouble() * 2.3,
                    c.z + (rng.nextDouble() - 0.5) * 1.4, 0, -0.01, 0);
        }
        if (isOpen() && openTicks < 24) {
            openTicks++;
            if (openTicks % 3 == 0) {
                Vec3 n = Vec3.atLowerCornerOf(facing().getNormal());
                level.addParticle(ParticleTypes.CLOUD, c.x + n.x * 1.1 + (rng.nextDouble() - 0.5) * 1.4, c.y + 0.2 + rng.nextDouble() * 1.8,
                        c.z + n.z * 1.1 + (rng.nextDouble() - 0.5) * 1.4, n.x * 0.04, -0.005, n.z * 0.04);
            }
        } else if (!isOpen()) {
            openTicks = 0;
        }
    }

    // ---- animation -----------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "door", 0, state -> {
            boolean open = isOpen();
            if (shownOpen == null) {
                shownOpen = open;
                return state.setAndContinue(open ? OPENED : CLOSED);
            }
            if (open != shownOpen) shownOpen = open;
            RawAnimation want = open ? OPEN : CLOSE;
            if (!state.isCurrentAnimation(want) && !state.isCurrentAnimation(open ? OPENED : CLOSED)) state.setAnimation(want);
            return software.bernie.geckolib.animation.PlayState.CONTINUE;
        }));
        controllers.add(new AnimationController<>(this, "hum", 0, state -> state.setAndContinue(HUM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
