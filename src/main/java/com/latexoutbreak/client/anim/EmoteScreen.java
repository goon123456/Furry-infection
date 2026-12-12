package com.latexoutbreak.client.anim;

import com.latexoutbreak.anim.BeastAction;
import com.latexoutbreak.network.EmotePayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/** A ring of emote buttons for transformed players (opened with the emote key, B by default). */
public class EmoteScreen extends Screen {
    private static final List<BeastAction> EMOTES = List.of(BeastAction.EMOTE_HOWL, BeastAction.SIT, BeastAction.STRETCH,
            BeastAction.WAG, BeastAction.SNIFF, BeastAction.SHAKE);

    public EmoteScreen() {
        super(Component.translatable("screen.latexoutbreak.emotes"));
    }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2, r = 62, w = 74, h = 20;
        for (int i = 0; i < EMOTES.size(); i++) {
            BeastAction emote = EMOTES.get(i);
            float a = -Mth.HALF_PI + i * Mth.TWO_PI / EMOTES.size();
            int x = cx + Math.round(Mth.cos(a) * r) - w / 2, y = cy + Math.round(Mth.sin(a) * r) - h / 2;
            addRenderableWidget(Button.builder(Component.translatable("emote.latexoutbreak." + emote.name().toLowerCase()), b -> {
                PacketDistributor.sendToServer(new EmotePayload(emote.ordinal()));
                onClose();
            }).bounds(x, y, w, h).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 4, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
