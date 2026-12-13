package com.latexoutbreak.compat;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.LabRegistry;
import com.latexoutbreak.research.ResearchRegistry;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

import java.util.List;

/** EMI support (only loaded when EMI is installed). Shows the same pages as {@link JeiCompat}. */
@EmiEntrypoint
public class EmiCompat implements EmiPlugin {
    private static final EmiStack CENTRIFUGE_STACK = EmiStack.of(LabRegistry.CENTRIFUGE.get());
    private static final EmiStack TABLE_STACK = EmiStack.of(ResearchRegistry.RESEARCH_TABLE.get());
    static final EmiRecipeCategory CENTRIFUGE = new EmiRecipeCategory(LatexOutbreak.id("centrifuge"), CENTRIFUGE_STACK);
    static final EmiRecipeCategory RESEARCH = new EmiRecipeCategory(LatexOutbreak.id("research"), TABLE_STACK);

    @Override
    public void register(EmiRegistry reg) {
        for (Item item : RecipeViewerData.strainItems()) reg.setDefaultComparison(item, Comparison.compareComponents());
        reg.addCategory(CENTRIFUGE);
        reg.addCategory(RESEARCH);
        reg.addWorkstation(CENTRIFUGE, CENTRIFUGE_STACK);
        reg.addWorkstation(RESEARCH, TABLE_STACK);
        int n = 0;
        for (RecipeViewerData.Spin spin : RecipeViewerData.spins()) reg.addRecipe(new SpinRecipe(spin, n++));
        n = 0;
        for (RecipeViewerData.Study study : RecipeViewerData.studies()) reg.addRecipe(new StudyRecipe(study, n++));
        n = 0;
        for (RecipeViewerData.Info info : RecipeViewerData.infos()) {
            List<EmiIngredient> stacks = info.items().stream().<EmiIngredient>map(EmiStack::of).toList();
            reg.addRecipe(new EmiInfoRecipe(stacks, List.of(info.text()), LatexOutbreak.id("/info/" + n++)));
        }
    }

    private static final class SpinRecipe extends BasicEmiRecipe {
        SpinRecipe(RecipeViewerData.Spin spin, int n) {
            super(CENTRIFUGE, LatexOutbreak.id("/centrifuge/" + n), 84, 30);
            inputs = List.of(EmiStack.of(spin.input()));
            outputs = List.of(EmiStack.of(spin.output()));
        }

        @Override
        public void addWidgets(WidgetHolder w) {
            w.addSlot(inputs.get(0), 4, 6);
            w.addFillingArrow(29, 7, 8000);
            w.addText(Component.translatable("recipe_viewer.latexoutbreak.seconds", 8), 31, 22, 0xff808080, false);
            w.addSlot(outputs.get(0), 58, 2).large(true).recipeContext(this);
        }
    }

    private static final class StudyRecipe extends BasicEmiRecipe {
        private final Component note;

        StudyRecipe(RecipeViewerData.Study study, int n) {
            super(RESEARCH, LatexOutbreak.id("/research/" + n), 150, 48);
            inputs = List.of(EmiIngredient.of(study.samples().stream().map(EmiStack::of).toList()));
            outputs = study.unlocks().stream().map(EmiStack::of).toList();
            catalysts = List.of(TABLE_STACK);
            note = study.note();
        }

        @Override
        public void addWidgets(WidgetHolder w) {
            w.addSlot(inputs.get(0), 4, 6);
            w.addTexture(EmiTexture.EMPTY_ARROW, 26, 6);
            for (int i = 0; i < outputs.size(); i++) w.addSlot(outputs.get(i), 56 + i * 20, 6).recipeContext(this);
            var lines = Minecraft.getInstance().font.split(note, 146);
            for (int i = 0; i < lines.size(); i++) w.addText(lines.get(i), 4, 28 + i * 10, 0xff606060, false);
        }
    }
}
