package com.latexoutbreak.compat;

import com.latexoutbreak.LatexConfig;
import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.Noise;
import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;

/**
 * Simple Voice Chat integration: the infected can hear you talk. Simple Voice Chat finds this class by its annotation
 * and only loads it when it's installed, so nothing else in the mod refers to it.
 *
 * Each microphone packet is decoded to measure how loud you are: whispering carries a few blocks, normal talking about
 * 16, shouting further. Creatures in range that aren't already hunting come after you.
 */
@ForgeVoicechatPlugin
public class VoiceChatPlugin implements VoicechatPlugin {
    /** How often one player's voice can alert creatures. */
    private static final long COOLDOWN_MS = 500;
    /** Speech quieter than this (RMS of 16-bit samples) is breathing or background hiss. */
    private static final double SILENCE = 180;
    /** RMS of ordinary speaking volume: heard at the configured radius. */
    private static final double NORMAL = 2200;

    private VoicechatApi api;
    private final Map<UUID, OpusDecoder> decoders = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastAlert = new ConcurrentHashMap<>();
    private final Map<UUID, Double> loudest = new ConcurrentHashMap<>();

    @Override
    public String getPluginId() {
        return LatexOutbreak.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        this.api = api;
        LatexOutbreak.LOGGER.info("Simple Voice Chat found: the infected can hear players talking");
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
    }

    /** Runs on the voice chat thread: measure, rate-limit, then hand over to the server thread. */
    private void onMicrophone(MicrophonePacketEvent event) {
        if (!LatexConfig.VOICE_ENABLED.get()) return;
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null || !(sender.getPlayer().getPlayer() instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        double rms = loudness(id, event.getPacket().getOpusEncodedData());
        loudest.merge(id, rms, Math::max);
        long now = System.currentTimeMillis();
        Long last = lastAlert.get(id);
        if (last != null && now - last < COOLDOWN_MS) return;
        double peak = loudest.getOrDefault(id, 0.0);
        loudest.remove(id);
        if (peak < SILENCE) return;
        lastAlert.put(id, now);
        double radius = event.getPacket().isWhispering()
                ? LatexConfig.VOICE_WHISPER_RADIUS.get()
                : LatexConfig.VOICE_RADIUS.get() * Math.max(0.4, Math.min(2.0, peak / NORMAL));
        player.server.execute(() -> Noise.alert(player, radius));
    }

    private double loudness(UUID id, byte[] opus) {
        if (api == null || opus == null || opus.length == 0) return 0;
        try {
            OpusDecoder decoder = decoders.computeIfAbsent(id, k -> api.createDecoder());
            short[] pcm = decoder.decode(opus);
            if (pcm == null || pcm.length == 0) return 0;
            double sum = 0;
            for (short s : pcm) sum += (double) s * s;
            return Math.sqrt(sum / pcm.length);
        } catch (RuntimeException ex) {
            // can't decode: treat any packet as normal speech
            return NORMAL;
        }
    }
}
