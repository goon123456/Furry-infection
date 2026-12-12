package com.latexoutbreak.client.security;

import com.latexoutbreak.network.ConsoleActionPayload;
import com.latexoutbreak.network.ConsoleStatusPayload;
import com.latexoutbreak.security.Clearance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/** The security console: mode buttons and a live list of every linked block. Refreshes every second. */
public class ConsoleScreen extends Screen {
    private static final int W = 340, H = 222, ROWS = 12, ROW_H = 11;
    private static final String[] MODES = {"normal", "lockdown", "evacuate"};
    private static final int[] MODE_COLORS = {0xff5ce08a, 0xffff5a50, 0xffffb02e};
    private ConsoleStatusPayload data;
    private int scroll;
    private int age;
    private final Button[] buttons = new Button[3];

    public ConsoleScreen(ConsoleStatusPayload data) {
        super(Component.translatable("screen.latexoutbreak.console"));
        this.data = data;
    }

    public BlockPos pos() { return data.pos(); }

    public void update(ConsoleStatusPayload next) {
        data = next;
        scroll = Mth.clamp(scroll, 0, Math.max(0, data.entries().size() - ROWS));
        refreshButtons();
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            int action = i + 1;
            buttons[i] = addRenderableWidget(Button.builder(Component.translatable("screen.latexoutbreak.console." + MODES[i]),
                    b -> PacketDistributor.sendToServer(new ConsoleActionPayload(data.pos(), action))).bounds(x + 10 + i * 108, y + 44, 104, 20).build());
        }
        refreshButtons();
    }

    private void refreshButtons() {
        for (int i = 0; i < 3; i++) if (buttons[i] != null) buttons[i].active = data.powered() && data.mode() != i;
    }

    @Override
    public void tick() {
        if (++age % 20 == 0) PacketDistributor.sendToServer(new ConsoleActionPayload(data.pos(), 0));
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(data.pos().getCenter()) > 64) onClose();
    }

    /** The blurred world behind, then the monitor bezel and screen (buttons are drawn on top of this). */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.fill(x - 3, y - 3, x + W + 3, y + H + 3, 0xff2a2d33);
        g.fill(x, y, x + W, y + H, 0xff0c1712);
        for (int sy = y; sy < y + H; sy += 2) g.fill(x, sy, x + W, sy + 1, 0x18000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.drawString(font, title, x + 10, y + 8, 0xff8cffb0);
        int mode = Mth.clamp(data.mode(), 0, 2);
        Component modeName = Component.translatable("screen.latexoutbreak.console.mode_" + MODES[mode]);
        boolean blink = mode != 0 && (age / 10) % 2 == 0;
        g.drawString(font, Component.translatable("screen.latexoutbreak.console.mode", modeName), x + 10, y + 20, blink ? 0xffffffff : MODE_COLORS[mode]);
        Component clearance = Clearance.of(data.clearance()).title();
        g.drawString(font, Component.translatable("screen.latexoutbreak.console.clearance", clearance), x + 10, y + 31, 0xff9aa2ad);
        Component power = Component.translatable(data.powered() ? "screen.latexoutbreak.console.power_ok" : "screen.latexoutbreak.console.power_out");
        g.drawString(font, power, x + W - 10 - font.width(power), y + 20, data.powered() ? 0xff5ce08a : 0xffff5a50);
        Component count = Component.translatable("screen.latexoutbreak.console.linked", data.entries().size());
        g.drawString(font, count, x + W - 10 - font.width(count), y + 31, 0xff9aa2ad);

        // device list
        int ly = y + 72;
        g.fill(x + 8, ly - 2, x + W - 8, ly + ROWS * ROW_H + 2, 0xff07100c);
        if (data.entries().isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.latexoutbreak.console.empty"), x + W / 2, ly + 40, 0xff6f8a7b);
            g.drawCenteredString(font, Component.translatable("screen.latexoutbreak.console.empty2"), x + W / 2, ly + 52, 0xff6f8a7b);
        }
        for (int i = 0; i < ROWS && scroll + i < data.entries().size(); i++) {
            ConsoleStatusPayload.Entry e = data.entries().get(scroll + i);
            int ry = ly + i * ROW_H;
            if (i % 2 == 1) g.fill(x + 8, ry - 1, x + W - 8, ry + ROW_H - 1, 0xff0b1a13);
            String name = font.plainSubstrByWidth(Component.translatable(e.name()).getString(), 112);
            g.drawString(font, name, x + 12, ry + 1, 0xffd8e6dc);
            BlockPos p = e.pos();
            g.drawString(font, p.getX() + " " + p.getY() + " " + p.getZ(), x + 128, ry + 1, 0xff6f8a7b);
            Component status = Component.translatable(e.status(), e.arg());
            g.drawString(font, status, x + W - 12 - font.width(status), ry + 1, 0xff000000 | e.color());
        }
        if (data.entries().size() > ROWS) {
            int barH = ROWS * ROW_H * ROWS / data.entries().size();
            int maxScroll = data.entries().size() - ROWS;
            int by = ly + (ROWS * ROW_H - barH) * scroll / maxScroll;
            g.fill(x + W - 7, by, x + W - 5, by + barH, 0xff5ce08a);
        }
        g.drawCenteredString(font, Component.translatable("screen.latexoutbreak.console.hint"), x + W / 2, y + H - 12, 0xff6f8a7b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Mth.clamp(scroll - (int) Math.signum(sy), 0, Math.max(0, data.entries().size() - ROWS));
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
