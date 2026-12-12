package com.latexoutbreak.lab;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Use on a knocked-out creature or player to lock them in a cage. */
public class CageItem extends Item {
    public CageItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!Capture.isKnockedOut(target) || target.isPassenger() || target.isVehicle()) {
            if (!player.level().isClientSide) {
                player.displayClientMessage(Component.translatable("message.latexoutbreak.cage_needs_knockout").withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        CageEntity cage = new CageEntity(LabRegistry.CAGE.get(), player.level());
        // The door faces whoever set the cage down.
        cage.moveTo(target.getX(), target.getY(), target.getZ(), player.getYRot() + 180f, 0f);
        player.level().addFreshEntity(cage);
        Capture.wakeUp(target);
        target.startRiding(cage, true);
        player.level().playSound(null, cage.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.8f);
        player.level().playSound(null, cage.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 1f);
        if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.latexoutbreak.cage").withStyle(ChatFormatting.GRAY));
    }
}
