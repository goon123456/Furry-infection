package com.latexoutbreak.lab;

import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.item.AntiserumItem;
import com.latexoutbreak.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;

/**
 * Holds one dose. Fill it from a serum vial or antiserum in your other hand (or from a frozen creature in a cryo
 * chamber), then use it on a player or creature. Sneak-use to inject yourself.
 *
 * Strain serum: transforms you or a restrained player on the spot; a player who is still fighting gets +40% infection.
 * Villagers and beasts of another strain turn into the serum's strain.
 */
public class SyringeItem extends Item implements GeoItem {
    public static final int FIGHTING_INFECTION = 40;
    private static final RawAnimation FULL = RawAnimation.begin().thenLoop("full");
    private static final RawAnimation EMPTY = RawAnimation.begin().thenLoop("empty");
    private static final RawAnimation INJECT = RawAnimation.begin().thenPlayAndHold("inject");
    private static final RawAnimation FILL = RawAnimation.begin().thenPlayAndHold("fill");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public SyringeItem(Properties properties) {
        super(properties);
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public static SyringeContents contents(ItemStack stack) {
        return stack.getOrDefault(LabRegistry.SYRINGE.get(), SyringeContents.EMPTY);
    }

    public static void setContents(ItemStack stack, SyringeContents contents) {
        stack.set(LabRegistry.SYRINGE.get(), contents);
    }

    // ---- filling -------------------------------------------------------------------------------

    /** What a dose taken from this item would be, or null if it can't fill a syringe. */
    private static SyringeContents doseFrom(ItemStack source) {
        if (source.is(LabRegistry.SERUM_VIAL.get())) {
            Strain strain = SerumVialItem.strain(source);
            return strain == Strain.NONE ? null : SyringeContents.of(strain);
        }
        if (source.is(ModItems.ANTISERUM.get())) return SyringeContents.ANTISERUM;
        if (source.is(ModItems.PURIFIED_ANTISERUM.get())) return SyringeContents.PURIFIED;
        return null;
    }

    /** Fills from a dose source; used by vials in the other hand and by the cryo chamber. */
    public static void fill(Player player, ItemStack syringe, SyringeContents dose) {
        setContents(syringe, dose);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8f, 1.4f);
        if (player.level() instanceof ServerLevel server && syringe.getItem() instanceof SyringeItem item) {
            item.triggerAnim(player, GeoItem.getOrAssignId(syringe, server), "main", "fill");
        }
    }

    // ---- using ---------------------------------------------------------------------------------

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack syringe = player.getItemInHand(hand);
        SyringeContents held = contents(syringe);
        if (held.isEmpty()) {
            InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack source = player.getItemInHand(other);
            SyringeContents dose = doseFrom(source);
            if (dose == null) return InteractionResultHolder.pass(syringe);
            if (!level.isClientSide) {
                fill(player, syringe, dose);
                if (!player.getAbilities().instabuild) {
                    ItemStack leftover = source.is(LabRegistry.SERUM_VIAL.get())
                            ? new ItemStack(LabRegistry.EMPTY_VIAL.get()) : new ItemStack(Items.GLASS_BOTTLE);
                    source.shrink(1);
                    if (!player.getInventory().add(leftover)) player.drop(leftover, false);
                }
            }
            return InteractionResultHolder.sidedSuccess(syringe, level.isClientSide);
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) inject(player, syringe, player);
            return InteractionResultHolder.sidedSuccess(syringe, level.isClientSide);
        }
        return InteractionResultHolder.pass(syringe);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (contents(stack).isEmpty()) return InteractionResult.PASS;
        // The interaction hands us a copy in creative; work on the real stack.
        ItemStack real = player.getItemInHand(hand);
        if (!player.level().isClientSide) inject(player, real, target);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private void inject(Player user, ItemStack syringe, LivingEntity target) {
        SyringeContents dose = contents(syringe);
        boolean worked = switch (dose.kind()) {
            case STRAIN -> injectStrain(user, target, dose.strain());
            case ANTISERUM, PURIFIED -> target instanceof ServerPlayer p && AntiserumItem.apply(p, dose.kind() == SyringeContents.Kind.PURIFIED);
            case EMPTY -> false;
        };
        if (!worked) {
            user.displayClientMessage(Component.translatable("message.latexoutbreak.syringe_no_effect").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        setContents(syringe, SyringeContents.EMPTY);
        user.getCooldowns().addCooldown(this, 20);
        user.level().playSound(null, target.blockPosition(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 0.8f, 1.6f);
        if (user.level() instanceof ServerLevel server) {
            triggerAnim(user, GeoItem.getOrAssignId(syringe, server), "main", "inject");
        }
    }

    private static boolean injectStrain(Player user, LivingEntity target, Strain strain) {
        if (target instanceof ServerPlayer victim) {
            if (victim == user || Capture.isRestrained(victim)) {
                Infection.injectSerum(victim, strain);
                return true;
            }
            if (Infection.isTransformed(victim) || victim.isCreative()) return false;
            Infection.infect(victim, strain, FIGHTING_INFECTION, Infection.Source.INJECTION);
            return true;
        }
        if (target instanceof Villager villager) return Infection.convert(villager, strain) != null;
        if (target instanceof LatexBeast beast && beast.strain() != strain && target instanceof Mob mob) {
            return Infection.convert(mob, strain) != null;
        }
        return false;
    }

    @Override
    public Component getName(ItemStack stack) {
        SyringeContents c = contents(stack);
        return switch (c.kind()) {
            case EMPTY -> super.getName(stack);
            case STRAIN -> Component.translatable("item.latexoutbreak.syringe.strain",
                    Component.translatable("strain.latexoutbreak." + c.strain().id())).withStyle(c.strain().color());
            case ANTISERUM -> Component.translatable("item.latexoutbreak.syringe.antiserum").withStyle(ChatFormatting.GREEN);
            case PURIFIED -> Component.translatable("item.latexoutbreak.syringe.purified").withStyle(ChatFormatting.AQUA);
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        String key = contents(stack).isEmpty() ? "tooltip.latexoutbreak.syringe.empty" : "tooltip.latexoutbreak.syringe.full";
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }

    // ---- animation -----------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            ItemStack stack = state.getData(DataTickets.ITEMSTACK);
            return state.setAndContinue(stack == null || contents(stack).isEmpty() ? EMPTY : FULL);
        }).triggerableAnim("inject", INJECT).triggerableAnim("fill", FILL));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (renderer == null) renderer = com.latexoutbreak.client.lab.LabRenderers.syringe();
                return renderer;
            }
        });
    }
}
