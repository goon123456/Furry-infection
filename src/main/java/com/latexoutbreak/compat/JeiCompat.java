package com.latexoutbreak.compat;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.LabRegistry;
import com.latexoutbreak.research.ResearchRegistry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** JEI support (only loaded when JEI is installed). EMI has its own plugin, {@link EmiCompat}. */
@JeiPlugin
public class JeiCompat implements IModPlugin {
    static final RecipeType<RecipeViewerData.Spin> CENTRIFUGE =
            RecipeType.create(LatexOutbreak.MOD_ID, "centrifuge", RecipeViewerData.Spin.class);
    static final RecipeType<RecipeViewerData.Study> RESEARCH =
            RecipeType.create(LatexOutbreak.MOD_ID, "research", RecipeViewerData.Study.class);

    @Override
    public ResourceLocation getPluginUid() {
        return LatexOutbreak.id("jei_plugin");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration reg) {
        // Serum vials, strain cures and filled syringes differ only by their data components.
        for (Item item : RecipeViewerData.strainItems()) {
            reg.registerSubtypeInterpreter(item, new ISubtypeInterpreter<>() {
                @Override
                public Object getSubtypeData(ItemStack stack, UidContext context) {
                    var strain = stack.get(LabRegistry.STRAIN.get());
                    if (strain != null) return strain;
                    return stack.get(LabRegistry.SYRINGE.get());
                }

                @Override
                public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                    Object data = getSubtypeData(stack, context);
                    return data == null ? "" : data.toString();
                }
            });
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        IGuiHelper gui = reg.getJeiHelpers().getGuiHelper();
        reg.addRecipeCategories(new CentrifugeCategory(gui), new ResearchCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        reg.addRecipes(CENTRIFUGE, RecipeViewerData.spins());
        reg.addRecipes(RESEARCH, RecipeViewerData.studies());
        for (RecipeViewerData.Info info : RecipeViewerData.infos()) reg.addItemStackInfo(info.items(), info.text());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        reg.addRecipeCatalyst(new ItemStack(LabRegistry.CENTRIFUGE.get()), CENTRIFUGE);
        reg.addRecipeCatalyst(new ItemStack(ResearchRegistry.RESEARCH_TABLE.get()), RESEARCH);
    }

    private static final class CentrifugeCategory implements IRecipeCategory<RecipeViewerData.Spin> {
        private final IDrawable icon;
        private final IDrawable arrow;

        CentrifugeCategory(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(LabRegistry.CENTRIFUGE.get()));
            arrow = gui.createAnimatedRecipeArrow(160);
        }

        @Override public RecipeType<RecipeViewerData.Spin> getRecipeType() { return CENTRIFUGE; }
        @Override public Component getTitle() { return Component.translatable("recipe_viewer.latexoutbreak.centrifuge"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 84; }
        @Override public int getHeight() { return 30; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerData.Spin recipe, IFocusGroup focuses) {
            builder.addInputSlot(4, 7).setStandardSlotBackground().addItemStack(recipe.input());
            builder.addOutputSlot(62, 7).setOutputSlotBackground().addItemStack(recipe.output());
        }

        @Override
        public void draw(RecipeViewerData.Spin recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, 29, 7);
            g.drawString(Minecraft.getInstance().font, Component.translatable("recipe_viewer.latexoutbreak.seconds", 8), 31, 23, 0xff808080, false);
        }
    }

    private static final class ResearchCategory implements IRecipeCategory<RecipeViewerData.Study> {
        private final IDrawable icon;
        private final IDrawable arrow;

        ResearchCategory(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(ResearchRegistry.RESEARCH_TABLE.get()));
            arrow = gui.getRecipeArrow();
        }

        @Override public RecipeType<RecipeViewerData.Study> getRecipeType() { return RESEARCH; }
        @Override public Component getTitle() { return Component.translatable("recipe_viewer.latexoutbreak.research"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 150; }
        @Override public int getHeight() { return 48; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerData.Study recipe, IFocusGroup focuses) {
            builder.addInputSlot(4, 6).setStandardSlotBackground().addItemStacks(recipe.samples());
            for (int i = 0; i < recipe.unlocks().size(); i++) {
                builder.addOutputSlot(56 + i * 20, 6).setOutputSlotBackground().addItemStack(recipe.unlocks().get(i));
            }
        }

        @Override
        public void draw(RecipeViewerData.Study recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, 26, 6);
            g.drawWordWrap(Minecraft.getInstance().font, recipe.note(), 4, 28, 146, 0xff606060);
        }
    }
}
