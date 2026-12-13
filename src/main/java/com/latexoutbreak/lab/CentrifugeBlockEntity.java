package com.latexoutbreak.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class CentrifugeBlockEntity extends BlockEntity implements GeoBlockEntity {
    public static final int SLOTS = 4;
    public static final int SPIN_TICKS = 20 * 8;
    private static final int SLOW_DOWN_TICKS = 30;
    private static final RawAnimation LID_OPEN = RawAnimation.begin().thenPlayAndHold("lid_open");
    private static final RawAnimation LID_OPENED = RawAnimation.begin().thenLoop("lid_opened");
    private static final RawAnimation LID_CLOSE = RawAnimation.begin().thenPlayAndHold("lid_close");
    private static final RawAnimation SPIN = RawAnimation.begin().thenPlay("spin_up").thenLoop("spin");
    private static final RawAnimation SPIN_DOWN = RawAnimation.begin().thenPlay("spin_down").thenLoop("idle");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int spin;                      // ticks of spinning left; 0 = stopped with the lid open
    @Nullable private Boolean shownRunning;

    public CentrifugeBlockEntity(BlockPos pos, BlockState state) {
        super(LabRegistry.CENTRIFUGE_BE.get(), pos, state);
    }

    public boolean isRunning() { return spin > 0; }
    public int spinLeft() { return spin; }
    public NonNullList<ItemStack> items() { return items; }

    public void insert(Player player, ItemStack stack) {
        if (isRunning()) return;
        for (int i = 0; i < SLOTS; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, stack.copyWithCount(1));
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 1.4f);
                changed();
                return;
            }
        }
    }

    public void use(Player player) {
        if (isRunning()) return;
        boolean canSpin = items.stream().anyMatch(CentrifugeRecipes::accepts);
        if (canSpin && !player.isShiftKeyDown()) {
            spin = SPIN_TICKS;
            level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.6f, 1.2f);
            level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.6f);
            changed();
            return;
        }
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            if (!player.getInventory().add(stack)) player.drop(stack, false);
            items.set(i, ItemStack.EMPTY);
            any = true;
        }
        if (any) {
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 1.2f);
            changed();
        }
    }

    public void tick() {
        if (spin <= 0) return;
        spin--;
        if (level instanceof ServerLevel server) {
            if (spin % 8 == 0 && spin > SLOW_DOWN_TICKS) {
                float pitch = 0.8f + 1.2f * Math.min(1f, (SPIN_TICKS - spin) / 30f);
                server.playSound(null, worldPosition, SoundEvents.MINECART_INSIDE, SoundSource.BLOCKS, 0.12f, pitch);
            }
            if (spin % 10 == 0) {
                server.sendParticles(ParticleTypes.WHITE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 0.7,
                        worldPosition.getZ() + 0.5, 1, 0.2, 0.05, 0.2, 0.0);
            }
            if (spin == 0) finish();
        }
    }

    private void finish() {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack result = CentrifugeRecipes.result(items.get(i));
            if (!result.isEmpty()) items.set(i, result);
        }
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7f, 1.5f);
        level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, 1.4f);
        changed();
    }

    public void dropAll() {
        Containers.dropContents(level, worldPosition, items);
    }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Spin", spin);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
        spin = tag.getInt("Spin");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "lid", 0, state -> {
            boolean running = isRunning();
            if (shownRunning == null) {
                shownRunning = running;
                state.setAnimation(running ? LID_CLOSE : LID_OPENED);
                return PlayState.CONTINUE;
            }
            if (running != shownRunning) {
                shownRunning = running;
                state.setAnimation(running ? LID_CLOSE : LID_OPEN);
            }
            return PlayState.CONTINUE;
        }));
        controllers.add(new AnimationController<>(this, "rotor", 0, state -> {
            if (!isRunning()) return state.setAndContinue(IDLE);
            return state.setAndContinue(spin > SLOW_DOWN_TICKS ? SPIN : SPIN_DOWN);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
