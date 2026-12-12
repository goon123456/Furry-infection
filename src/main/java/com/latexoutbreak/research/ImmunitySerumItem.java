package com.latexoutbreak.research;

import com.latexoutbreak.ModSounds;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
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

/** Twenty minutes of immunity to new infection. It doesn't cure anything you already have. */
public class ImmunitySerumItem extends Item {
    public static final int DURATION = 20 * 60 * 20;

    public ImmunitySerumItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        if (!(user instanceof ServerPlayer player)) return stack;
        InfectionData data = Infection.get(player);
        if (data.transformed()) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.immunity.too_late").withStyle(ChatFormatting.RED), true);
            return stack;
        }
        Infection.set(player, data.withImmunity(Math.max(data.immunity(), DURATION)));
        player.serverLevel().playSound(null, player.blockPosition(), ModSounds.CURE.get(), SoundSource.PLAYERS, 0.8f, 1.5f);
        player.displayClientMessage(Component.translatable(data.infected()
                ? "message.latexoutbreak.immunity.still_infected" : "message.latexoutbreak.immunity.granted")
                .withStyle(data.infected() ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
        if (!player.getAbilities().instabuild) {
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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.latexoutbreak.immunity_serum.desc").withStyle(ChatFormatting.GRAY));
    }

    @Override public boolean isFoil(ItemStack stack) { return true; }
}
