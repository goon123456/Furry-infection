package com.latexoutbreak.gas;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Beeps faster and higher the closer you are to goo gas, from anywhere in your inventory. Hold it for a reading. */
public class GasDetectorItem extends Item {
    public GasDetectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) return;
        // only the first detector in the inventory beeps
        if (player.getInventory().findSlotMatchingItem(stack) != slot && !player.getOffhandItem().is(this)) return;
        boolean held = selected || player.getOffhandItem() == stack;
        float reading = Breathing.sense(level, player.getEyePosition(), 4);
        int interval = reading <= 0 ? 0 : reading > 0.5f ? 5 : reading > 0.2f ? 10 : 20;
        if (interval > 0 && player.tickCount % interval == 0) {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5f, 1.2f + reading);
        }
        if (held && player.tickCount % 10 == 0) {
            Component msg = reading <= 0 ? Component.translatable("message.latexoutbreak.gas_clear").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("message.latexoutbreak.gas_reading", Math.round(reading * 100))
                    .withStyle(reading > 0.3f ? ChatFormatting.RED : ChatFormatting.GOLD);
            player.displayClientMessage(msg, true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.latexoutbreak.gas_detector.desc").withStyle(ChatFormatting.GRAY));
    }
}
