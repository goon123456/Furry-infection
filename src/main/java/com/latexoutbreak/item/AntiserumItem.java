package com.latexoutbreak.item;

import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

import java.util.List;

/**
 * Antiserum clears an infection that hasn't finished yet and gives a few minutes of immunity.
 * Purified antiserum also reverses a full transformation.
 */
public class AntiserumItem extends Item {
    private final boolean purified;

    public AntiserumItem(boolean purified, Settings settings) {
        super(settings);
        this.purified = purified;
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (user instanceof ServerPlayerEntity player) {
            Criteria.CONSUME_ITEM.trigger(player, stack);
            InfectionData data = Infection.get(player);
            if (data.transformed() && !purified) {
                player.sendMessage(Text.translatable("message.latexoutbreak.antiserum_too_weak").formatted(Formatting.RED), true);
            } else {
                Infection.cure(player);
                player.sendMessage(Text.translatable(data.transformed()
                        ? "message.latexoutbreak.purified" : "message.latexoutbreak.cured").formatted(Formatting.GREEN), true);
            }
            world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BREWING_STAND_BREW, player.getSoundCategory(), 1f, 1.2f);
        }
        if (user instanceof PlayerEntity player && !player.getAbilities().creativeMode) {
            stack.decrement(1);
            if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
            if (!player.getInventory().insertStack(new ItemStack(Items.GLASS_BOTTLE))) {
                player.dropItem(new ItemStack(Items.GLASS_BOTTLE), false);
            }
        }
        return stack;
    }

    @Override public int getMaxUseTime(ItemStack stack, LivingEntity user) { return 32; }
    @Override public UseAction getUseAction(ItemStack stack) { return UseAction.DRINK; }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable(purified ? "item.latexoutbreak.purified_antiserum.desc" : "item.latexoutbreak.antiserum.desc")
                .formatted(Formatting.GRAY));
    }

    @Override public boolean hasGlint(ItemStack stack) { return purified; }
}
