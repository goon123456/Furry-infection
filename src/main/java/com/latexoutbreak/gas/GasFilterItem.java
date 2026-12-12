package com.latexoutbreak.gas;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Use it while wearing a Gas Mask or Hazmat Hood to swap in a fresh filter. */
public class GasFilterItem extends Item {
    public GasFilterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack filter = player.getItemInHand(hand);
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        Integer left = head.get(GasRegistry.FILTER.get());
        if (left == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.latexoutbreak.filter_no_mask"), true);
            return InteractionResultHolder.fail(filter);
        }
        if (left >= Breathing.MAX) return InteractionResultHolder.pass(filter);
        if (!level.isClientSide) {
            head.set(GasRegistry.FILTER.get(), Breathing.MAX);
            filter.consume(1, player);
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1f, 1.4f);
            player.displayClientMessage(Component.translatable("message.latexoutbreak.filter_swapped").withStyle(ChatFormatting.GREEN), true);
        }
        return InteractionResultHolder.sidedSuccess(filter, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.latexoutbreak.gas_filter.desc").withStyle(ChatFormatting.GRAY));
    }
}
