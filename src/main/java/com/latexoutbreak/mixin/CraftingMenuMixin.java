package com.latexoutbreak.mixin;

import com.latexoutbreak.research.Research;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


/**
 * Recipes locked behind research give no result until the player has studied enough strains. This covers the crafting
 * table and the inventory grid, which both go through {@code slotChangedCraftingGrid}.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @ModifyExpressionValue(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ResultContainer;setRecipeUsed(Lnet/minecraft/world/level/Level;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/crafting/RecipeHolder;)Z"))
    private static boolean latexoutbreak$researchGate(boolean allowed, AbstractContainerMenu menu, Level level, Player player,
                                                       CraftingContainer grid, ResultContainer result,
                                                       RecipeHolder<CraftingRecipe> previous) {
        if (!allowed) return false;
        RecipeHolder<?> used = result.getRecipeUsed();
        if (Research.canCraft(player, used)) return true;
        result.setRecipeUsed(null);
        return false;
    }
}
