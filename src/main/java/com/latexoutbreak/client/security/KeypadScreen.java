package com.latexoutbreak.client.security;

import com.latexoutbreak.network.KeypadPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The keypad's number pad. Typing works too: digits, Backspace, Enter. */
public class KeypadScreen extends Screen {
    private static final int PANEL_W = 96;
    private static final int PANEL_H = 140;
    private final BlockPos pos;
    private final boolean hasCode;
    private String entry = "";

    public KeypadScreen(BlockPos pos, boolean hasCode) {
        super(Component.translatable(hasCode ? "screen.latexoutbreak.keypad.enter" : "screen.latexoutbreak.keypad.set"));
        this.pos = pos;
        this.hasCode = hasCode;
    }

    @Override
    protected void init() {
        int x0 = (width - PANEL_W) / 2 + 8;
        int y0 = (height - PANEL_H) / 2 + 38;
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK"};
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            addRenderableWidget(Button.builder(Component.literal(k), b -> press(k))
                    .bounds(x0 + (i % 3) * 27, y0 + (i / 3) * 24, 25, 20).build());
        }
    }

    private void press(String key) {
        switch (key) {
            case "C" -> entry = "";
            case "OK" -> submit();
            default -> {
                if (entry.length() < 4) entry += key;
                if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6f, 0.4f));
            }
        }
    }

    private void submit() {
        if (entry.length() != 4) return;
        PacketDistributor.sendToServer(new KeypadPayload(pos, entry));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            press(String.valueOf(key - GLFW.GLFW_KEY_0));
            return true;
        }
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
            press(String.valueOf(key - GLFW.GLFW_KEY_KP_0));
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !entry.isEmpty()) {
            entry = entry.substring(0, entry.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int x = (width - PANEL_W) / 2;
        int y = (height - PANEL_H) / 2;
        // keypad body
        g.fill(x - 2, y - 2, x + PANEL_W + 2, y + PANEL_H + 2, 0xff2a2d33);
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xff4a505a);
        g.fill(x + 6, y + 14, x + PANEL_W - 6, y + 32, 0xff0c1a14);
        g.drawCenteredString(font, title, width / 2, y + 3, 0xffd0d4da);
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < 4; i++) shown.append(i < entry.length() ? (hasCode ? "*" : entry.charAt(i)) : "_").append(' ');
        g.drawCenteredString(font, shown.toString().trim(), width / 2, y + 19, 0xff5cff8a);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
