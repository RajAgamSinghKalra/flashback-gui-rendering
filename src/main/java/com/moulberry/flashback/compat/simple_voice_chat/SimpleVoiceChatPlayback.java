package com.moulberry.flashback.compat.simple_voice_chat;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.packet.FlashbackVoiceChatSound;
import com.moulberry.flashback.sound.RecordedVoiceMixer;
import com.moulberry.flashback.state.EditorState;
import com.moulberry.flashback.state.EditorStateManager;
import de.maxhenkel.voicechat.api.Position;
import de.maxhenkel.voicechat.api.audiochannel.ClientEntityAudioChannel;
import de.maxhenkel.voicechat.api.audiochannel.ClientLocationalAudioChannel;
import de.maxhenkel.voicechat.api.audiochannel.ClientStaticAudioChannel;
import de.maxhenkel.voicechat.api.internal.VoicechatClientApiExtension;
import de.maxhenkel.voicechat.voice.client.ClientManager;
import de.maxhenkel.voicechat.VoicechatClient;
import net.minecraft.world.phys.Vec3;

import java.time.Duration;
import java.util.UUID;

public class SimpleVoiceChatPlayback {

    private static final Cache<UUID, ClientStaticAudioChannel> staticAudioChannelCache = CacheBuilder.newBuilder().expireAfterAccess(Duration.ofMinutes(1)).build();
    private static final Cache<UUID, ClientLocationalAudioChannel> locationAudioChannelCache = CacheBuilder.newBuilder().expireAfterAccess(Duration.ofMinutes(1)).build();
    private static final Cache<UUID, ClientEntityAudioChannel> entityAudioChannelCache = CacheBuilder.newBuilder().expireAfterAccess(Duration.ofMinutes(1)).build();

    private static final int ERROR_LOG_MAX = 8;
    private static int errorLogCount = 0;
    private static boolean previewActive;

    public static void play(FlashbackVoiceChatSound sound) {
        try {
            UUID source = sound.source();

            EditorState editorState = EditorStateManager.getCurrent();
            if (editorState == null || editorState.hideDuringExport.contains(source) || editorState.muteVoice.contains(source)) {
                return;
            }
            var job = Flashback.EXPORT_JOB;
            if (job != null) {
                if (job.getSettings().recordAudio()) {
                    float gain = (float)(VoicechatClient.CLIENT_CONFIG.voiceChatVolume.get() *
                        VoicechatClient.PLAYER_VOLUME_CONFIG.getVolume(source));
                    RecordedVoiceMixer.submit(sound, gain);
                }
                return;
            }
            if (SimpleVoiceChatPlugin.CLIENT_API == null) return;

            boolean whispering = false;
            switch (sound) {
                case FlashbackVoiceChatSound.SoundStatic soundStatic -> {
                    ClientStaticAudioChannel channel = staticAudioChannelCache.get(source,
                        () -> SimpleVoiceChatPlugin.CLIENT_API.createStaticAudioChannel(source));
                    channel.play(sound.samples());
                }
                case FlashbackVoiceChatSound.SoundLocational soundLocational -> {
                    Vec3 pos = soundLocational.position();
                    Position position = SimpleVoiceChatPlugin.CLIENT_API.createPosition(pos.x, pos.y, pos.z);
                    ClientLocationalAudioChannel channel = locationAudioChannelCache.get(source,
                        () -> SimpleVoiceChatPlugin.CLIENT_API.createLocationalAudioChannel(source, position));
                    channel.setLocation(position);
                    channel.setDistance(soundLocational.distance());
                    channel.play(sound.samples());
                }
                case FlashbackVoiceChatSound.SoundEntity soundEntity -> {
                    ClientEntityAudioChannel channel = entityAudioChannelCache.get(source,
                        () -> SimpleVoiceChatPlugin.CLIENT_API.createEntityAudioChannel(source));
                    channel.setWhispering(soundEntity.whispering());
                    channel.setDistance(soundEntity.distance());
                    channel.play(sound.samples());
                    whispering = soundEntity.whispering();
                }
                default -> {
                }
            }

            ((VoicechatClientApiExtension) SimpleVoiceChatPlugin.CLIENT_API).updateAudioLevel(sound.source(), null, whispering, sound.samples());
            previewActive = true;
        } catch (Exception | NoSuchMethodError e) {
            ReplayUI.setInfoOverlay("Error while playing Simple Voice Chat audio. Ensure that both Simple Voice Chat and Flashback are up-to-date");

            if (errorLogCount < ERROR_LOG_MAX) {
                Flashback.LOGGER.error("Error while trying to play voice chat sound", e);

                errorLogCount += 1;
                if (errorLogCount == ERROR_LOG_MAX) {
                    Flashback.LOGGER.error("Stopping logging voice chat playback errors since there are too many");
                }
            }
        }
    }

    public static void cleanUp() {
        RecordedVoiceMixer.clear();
        var client = ClientManager.getClient();
        if (client != null) {
            var channels = new java.util.HashSet<>(staticAudioChannelCache.asMap().keySet());
            channels.addAll(locationAudioChannelCache.asMap().keySet());
            channels.addAll(entityAudioChannelCache.asMap().keySet());
            for (UUID channel : channels) client.closeAudioChannel(channel);
        }
        staticAudioChannelCache.invalidateAll();
        locationAudioChannelCache.invalidateAll();
        entityAudioChannelCache.invalidateAll();
        errorLogCount = 0;
        previewActive = false;
    }

    public static void tick() {
        var replay = Flashback.getReplayServer();
        if (previewActive && (replay == null || replay.replayPaused || !replay.doClientRendering())) cleanUp();
    }

}
