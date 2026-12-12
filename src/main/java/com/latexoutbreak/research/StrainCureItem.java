package com.latexoutbreak.research;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.lab.LabRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A cure made for one strain, unlocked by researching it. Cheaper than Purified Antiserum, and it also reverses a full
 * transformation, but only works on that strain. On a hybrid it takes out just its strain, leaving the other one.
 */
public class StrainCureItem extends Item {
    public StrainCureItem(Properties properties) {
        super(properties);
    }

    public static Strain strain(ItemStack stack) {
        return stack.getOrDefault(LabRegistry.STRAIN.get(), Strain.NONE);
    }

    public static ItemStack of(Strain strain) {
        ItemStack stack = new ItemStack(ResearchRegistry.STRAIN_CURE.get());
        stack.set(LabRegistry.STRAIN.get(), strain);
        return stack;
    }

    /** Whether this cure would do anything for the player. */
    public static boolean matches(InfectionData data, Strain strain) {
        return strain != Strain.NONE && data.progress() > 0 && data.has(strain);
    }

    /** Applies the cure. Returns false (and says why) if the player's strain doesn't match. */
    public static boolean apply(ServerPlayer player, Strain strain) {
        InfectionData data = Infection.get(player);
        if (!matches(data, strain)) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.strain_cure.wrong",
                    Infection.strainName(strain)).withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (data.isHybrid()) {
            // Take out only this strain; the other one is left as a pure form (or a pure infection).
            Strain rest = data.strain() == strain ? data.hybrid() : data.strain();
            if (data.transformed()) {
                Infection.transform(player, rest);
            } else {
                Infection.set(player, data.withStrain(rest).withHybrid(Strain.NONE));
            }
            player.serverLevel().playSound(null, player.blockPosition(), ModSounds.CURE.get(), SoundSource.PLAYERS, 1f, 1.2f);
            player.displayClientMessage(Component.translatable("message.latexoutbreak.strain_cure.unfused",
                    Infection.strainName(strain), Infection.strainName(rest)).withStyle(ChatFormatting.GREEN), true);
            return true;
        }
        boolean wasTransformed = data.transformed();
        Infection.cure(player);
        player.displayClientMessage(Component.translatable(wasTransformed
                ? "message.latexoutbreak.purified" : "message.latexoutbreak.cured").withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        if (user instanceof ServerPlayer player && apply(player, strain(stack)) && !player.getAbilities().instabuild) {
            stack.shrink(1);
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) return bottle;
            if (!player.getInventory().add(bottle)) player.drop(bottle, false);
        }
        return stack;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 32; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(world, user, hand);
    }

    @Override
    public Component getName(ItemStack stack) {
        Strain strain = strain(stack);
        if (strain == Strain.NONE) return super.getName(stack);
        return Component.translatable("item.latexoutbreak.strain_cure.of", Infection.strainName(strain)).withStyle(strain.color());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.latexoutbreak.strain_cure.desc").withStyle(ChatFormatting.GRAY));
    }
}
