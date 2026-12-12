package com.latexoutbreak.client.security;

import com.latexoutbreak.security.CameraBlockEntity;
import com.latexoutbreak.security.MonitorBlock;
import com.latexoutbreak.security.SecurityRegistry;
import com.latexoutbreak.security.WallDeviceBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Watching through security cameras from a monitor. The view jumps to a camera's lens and follows its sweeping head;
 * A / D (strafe keys) switch cameras, sneaking (or getting hurt, or walking away) stops watching.
 */
public final class CameraView {
    private static final List<BlockPos> cameras = new ArrayList<>();
    private static BlockPos monitor;
    private static int index;
    private static Marker eye;
    private static boolean leftWasDown, rightWasDown;
    private static float lastHealth;
    private static int watched;

    public static void init() {
        MonitorBlock.watch = CameraView::start;
        NeoForge.EVENT_BUS.addListener(CameraView::tick);
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent e) -> {
            if (!active()) return;
            var in = e.getInput();
            in.forwardImpulse = 0;
            in.leftImpulse = 0;
            in.jumping = false;
            in.up = in.down = in.left = in.right = false;
        });
        NeoForge.EVENT_BUS.addListener(CameraView::overlay);
    }

    public static boolean active() {
        return monitor != null;
    }

    private static void start(BlockPos monitorPos) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        cameras.clear();
        int r = MonitorBlock.RANGE;
        for (int cx = SectionPos.blockToSectionCoord(monitorPos.getX() - r); cx <= SectionPos.blockToSectionCoord(monitorPos.getX() + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(monitorPos.getZ() - r); cz <= SectionPos.blockToSectionCoord(monitorPos.getZ() + r); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof CameraBlockEntity && be.getBlockPos().closerThan(monitorPos, r)) cameras.add(be.getBlockPos());
                }
            }
        }
        if (cameras.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("message.latexoutbreak.no_cameras").withStyle(ChatFormatting.RED), true);
            return;
        }
        cameras.sort(Comparator.comparingDouble(p -> p.distSqr(monitorPos)));
        monitor = monitorPos;
        index = 0;
        watched = 0;
        lastHealth = mc.player.getHealth();
        eye = new Marker(EntityType.MARKER, level);
        place(true);
        mc.setCameraEntity(eye);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 1.5f, 0.5f));
    }

    public static void stop() {
        Minecraft mc = Minecraft.getInstance();
        monitor = null;
        eye = null;
        if (mc.player != null) mc.setCameraEntity(mc.player);
    }

    /** Puts the eye at the current camera's lens, looking where its head points. */
    private static void place(boolean snap) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos pos = cameras.get(index);
        BlockState state = mc.level.getBlockState(pos);
        if (!state.is(SecurityRegistry.SECURITY_CAMERA.get())) {
            cameras.remove(index);
            if (cameras.isEmpty()) {
                stop();
                return;
            }
            index %= cameras.size();
            place(true);
            return;
        }
        Direction facing = state.getValue(WallDeviceBlock.FACING);
        float time = mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
        float yaw = facing.toYRot() + CameraBlockEntity.sweep(pos, time);
        Vec3 lens = pos.getCenter().add(facing.getStepX() * 0.3, 0.05, facing.getStepZ() * 0.3);
        float prevYaw = eye.getYRot();
        eye.setPos(lens);
        eye.setYRot(yaw);
        eye.setXRot(CameraBlockEntity.TILT);
        if (snap) {
            eye.xo = eye.getX();
            eye.yo = eye.getY();
            eye.zo = eye.getZ();
            eye.xOld = eye.getX();
            eye.yOld = eye.getY();
            eye.zOld = eye.getZ();
            eye.yRotO = yaw;
            eye.xRotO = CameraBlockEntity.TILT;
        } else {
            eye.yRotO = prevYaw;
            eye.xRotO = CameraBlockEntity.TILT;
        }
    }

    private static void tick(ClientTickEvent.Post e) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) {
            stop();
            return;
        }
        watched++;
        boolean hurt = mc.player.getHealth() < lastHealth;
        lastHealth = mc.player.getHealth();
        if (mc.options.keyShift.isDown() || hurt || mc.player.distanceToSqr(monitor.getCenter()) > 64
                || !mc.level.getBlockState(monitor).is(SecurityRegistry.SECURITY_MONITOR.get())) {
            stop();
            return;
        }
        boolean left = mc.options.keyLeft.isDown();
        boolean right = mc.options.keyRight.isDown();
        if (left && !leftWasDown || right && !rightWasDown) {
            index = (index + (right ? 1 : cameras.size() - 1)) % cameras.size();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 1.8f, 0.4f));
            place(true);
            watched = 0;
        } else {
            place(false);
        }
        leftWasDown = left;
        rightWasDown = right;
        if (mc.getCameraEntity() != eye && eye != null) mc.setCameraEntity(eye);
    }

    private static void overlay(RenderGuiEvent.Post e) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth();
        int h = g.guiHeight();
        // scanlines and a dark vignette edge
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, 0x22000000);
        g.fill(0, 0, w, 8, 0x66000000);
        g.fill(0, h - 8, w, h, 0x66000000);
        // static burst right after switching
        if (watched < 6) {
            var rnd = mc.level.random;
            for (int i = 0; i < 400; i++) {
                int x = rnd.nextInt(w), y = rnd.nextInt(h);
                int c = rnd.nextInt(200) + 55;
                g.fill(x, y, x + 2, y + 1, 0xff000000 | c << 16 | c << 8 | c);
            }
        }
        var font = mc.font;
        BlockPos cur = cameras.get(Math.min(index, cameras.size() - 1));
        net.minecraft.world.level.block.state.BlockState cs = mc.level.getBlockState(cur);
        if (cs.hasProperty(com.latexoutbreak.power.PowerConsumer.OFFLINE) && cs.getValue(com.latexoutbreak.power.PowerConsumer.OFFLINE)) {
            // dead camera: snow and NO SIGNAL
            g.fill(0, 0, w, h, 0xff101214);
            var rnd = mc.level.random;
            for (int i = 0; i < 2500; i++) {
                int x = rnd.nextInt(w), y = rnd.nextInt(h);
                int c = rnd.nextInt(160) + 40;
                g.fill(x, y, x + 2, y + 1, 0xff000000 | c << 16 | c << 8 | c);
            }
            g.drawCenteredString(font, Component.translatable("hud.latexoutbreak.no_signal"), w / 2, h / 2 - 4, 0xffff5a50);
        }
        g.drawString(font, Component.translatable("hud.latexoutbreak.camera", index + 1, cameras.size()), 12, 14, 0xffe8ecef);
        BlockPos p = cameras.get(Math.min(index, cameras.size() - 1));
        g.drawString(font, p.getX() + " " + p.getY() + " " + p.getZ(), 12, 26, 0xff9aa2ad);
        if ((mc.level.getGameTime() / 10) % 2 == 0) {
            g.fill(w - 52, 15, w - 46, 21, 0xffe8423a);
        }
        g.drawString(font, "REC", w - 42, 14, 0xffe8ecef);
        long t = mc.level.getDayTime() % 24000;
        int hours = (int) ((t / 1000 + 6) % 24), mins = (int) (t % 1000 * 60 / 1000);
        g.drawString(font, String.format("%02d:%02d", hours, mins), w - 42, 26, 0xff9aa2ad);
        g.drawCenteredString(font, Component.translatable("hud.latexoutbreak.camera_hint"), w / 2, h - 22, 0xffc8ccd2);
        // corner brackets
        int c = 0xccffffff;
        for (int[] q : new int[][]{{6, 6, 1, 1}, {w - 6, 6, -1, 1}, {6, h - 6, 1, -1}, {w - 6, h - 6, -1, -1}}) {
            g.fill(Math.min(q[0], q[0] + q[2] * 20), q[1], Math.max(q[0], q[0] + q[2] * 20), q[1] + q[3], c);
            g.fill(q[0], Math.min(q[1], q[1] + q[3] * 20), q[0] + q[2], Math.max(q[1], q[1] + q[3] * 20), c);
        }
    }

    private CameraView() { }
}
