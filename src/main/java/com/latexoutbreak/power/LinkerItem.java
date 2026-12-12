package com.latexoutbreak.power;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Facility Linker. Click a hub (Security Console, Breaker Box or Generator) to pick it, then click blocks to link them
 * to it; click a linked block again to unlink it. Sneak-click a hub to pick it even when the current hub could link it,
 * and sneak-use in the air to let go of the hub.
 */
public class LinkerItem extends Item {
    public LinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack stack = ctx.getItemInHand();
        BlockPos target = Links.normalize(level, ctx.getClickedPos());
        BlockState state = level.getBlockState(target);
        LinkHub clickedHub = Links.hubAt(level, target);
        GlobalPos picked = stack.get(PowerRegistry.LINK_HUB.get());

        if (player.isShiftKeyDown() && clickedHub != null) return select(level, player, stack, target, clickedHub);
        if (picked != null && picked.dimension() == level.dimension() && !picked.pos().equals(target)) {
            LinkHub hub = level.isLoaded(picked.pos()) ? Links.hubAt(level, picked.pos()) : null;
            if (hub == null) {
                stack.remove(PowerRegistry.LINK_HUB.get());
                return say(player, Component.translatable("linker.latexoutbreak.hub_gone").withStyle(ChatFormatting.RED), false, level, target);
            }
            if (hub.accepts(level, target, state)) {
                LinkHub.Result r = hub.toggle(level, target);
                Component hubName = level.getBlockState(picked.pos()).getBlock().getName();
                return switch (r) {
                    case LINKED -> say(player, Component.translatable("linker.latexoutbreak.linked", state.getBlock().getName(), hubName,
                            hub.linkCount()).withStyle(ChatFormatting.AQUA), true, level, target);
                    case UNLINKED -> say(player, Component.translatable("linker.latexoutbreak.unlinked", state.getBlock().getName(), hubName,
                            hub.linkCount()).withStyle(ChatFormatting.YELLOW), true, level, target);
                    case FULL -> say(player, Component.translatable("linker.latexoutbreak.full", hubName).withStyle(ChatFormatting.RED), false, level, target);
                };
            }
            if (clickedHub != null) return select(level, player, stack, target, clickedHub);
            return say(player, Component.translatable("linker.latexoutbreak.cant_link", hub.linksWhat()).withStyle(ChatFormatting.RED), false, level, target);
        }
        if (clickedHub != null) return select(level, player, stack, target, clickedHub);
        return say(player, Component.translatable("linker.latexoutbreak.pick_hub").withStyle(ChatFormatting.GRAY), false, level, target);
    }

    private static InteractionResult select(Level level, Player player, ItemStack stack, BlockPos pos, LinkHub hub) {
        stack.set(PowerRegistry.LINK_HUB.get(), GlobalPos.of(level.dimension(), pos));
        return say(player, Component.translatable("linker.latexoutbreak.picked", level.getBlockState(pos).getBlock().getName(),
                hub.linkCount(), hub.linksWhat()).withStyle(ChatFormatting.AQUA), true, level, pos);
    }

    private static InteractionResult say(Player player, Component msg, boolean good, Level level, BlockPos pos) {
        player.displayClientMessage(msg, true);
        level.playSound(null, pos, good ? SoundEvents.NOTE_BLOCK_BIT.value() : SoundEvents.NOTE_BLOCK_BASS.value(),
                SoundSource.PLAYERS, 0.5f, good ? 1.6f : 0.6f);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(PowerRegistry.LINK_HUB.get())) {
            if (!level.isClientSide) {
                stack.remove(PowerRegistry.LINK_HUB.get());
                player.displayClientMessage(Component.translatable("linker.latexoutbreak.cleared"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(PowerRegistry.LINK_HUB.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos hub = stack.get(PowerRegistry.LINK_HUB.get());
        if (hub != null) {
            BlockPos p = hub.pos();
            tooltip.add(Component.translatable("linker.latexoutbreak.tooltip_hub", p.getX(), p.getY(), p.getZ()).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("linker.latexoutbreak.tooltip1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("linker.latexoutbreak.tooltip2").withStyle(ChatFormatting.GRAY));
    }
}
