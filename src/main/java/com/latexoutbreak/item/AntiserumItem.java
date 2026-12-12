package com.latexoutbreak.item;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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

/**
 * Antiserum clears an infection that hasn't finished yet and gives a few minutes of immunity.
 * Purified antiserum also reverses a full transformation.
 */
public class AntiserumItem extends Item {
    private final boolean purified;

    public AntiserumItem(boolean purified, Properties settings) {
        super(settings);
        this.purified = purified;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
        if (user instanceof ServerPlayer player) {
            CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
            apply(player, purified);
        }
        if (user instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
            if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
            if (!player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) {
                player.drop(new ItemStack(Items.GLASS_BOTTLE), false);
            }
        }
        return stack;
    }

    /** Cures a player. Regular antiserum can't undo a full transformation. Returns whether it worked. */
    public static boolean apply(ServerPlayer player, boolean purified) {
        InfectionData data = Infection.get(player);
        if (data.transformed() && !purified) {
            player.displayClientMessage(Component.translatable("message.latexoutbreak.antiserum_too_weak").withStyle(ChatFormatting.RED), true);
            return false;
        }
        Infection.cure(player);
        player.displayClientMessage(Component.translatable(data.transformed()
                ? "message.latexoutbreak.purified" : "message.latexoutbreak.cured").withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 32; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(world, user, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag type) {
        tooltip.add(Component.translatable(purified ? "item.latexoutbreak.purified_antiserum.desc" : "item.latexoutbreak.antiserum.desc")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override public boolean isFoil(ItemStack stack) { return purified; }
}
