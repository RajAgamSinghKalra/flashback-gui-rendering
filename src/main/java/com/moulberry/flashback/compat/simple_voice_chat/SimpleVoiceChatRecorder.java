package com.moulberry.flashback.compat.simple_voice_chat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackVoiceChatSound;
import com.moulberry.flashback.record.Recorder;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.internal.VoicechatClientApiExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class SimpleVoiceChatRecorder {

    private static Recorder activeRecorder() {
        var recorder = Flashback.RECORDER;
        return recorder != null && recorder.readyToWrite() && !recorder.isPaused() && Flashback.getConfig().recording.recordVoiceChat
            ? recorder : null;
    }

    public static void onReceiveEntitySound(ClientReceiveSoundEvent.EntitySound event) {
        var recorder = activeRecorder();
        if (recorder == null || event.getRawAudio() == null || event.getEntityId() == null) {
            return;
        }

        FlashbackVoiceChatSound soundPacket = new FlashbackVoiceChatSound.SoundEntity(event.getEntityId(), event.getRawAudio().clone(), event.isWhispering(), event.getDistance());
        submitSoundPacket(recorder, soundPacket);
    }

    public static void onReceiveLocationalSound(ClientReceiveSoundEvent.LocationalSound event) {
        var recorder = activeRecorder();
        if (recorder == null || event.getRawAudio() == null) {
            return;
        }

        Vec3 position = new Vec3(event.getPosition().getX(), event.getPosition().getY(), event.getPosition().getZ());
        FlashbackVoiceChatSound soundPacket = new FlashbackVoiceChatSound.SoundLocational(event.getId(), event.getRawAudio().clone(), position, event.getDistance());
        submitSoundPacket(recorder, soundPacket);
    }

    public static void onReceiveStaticSound(ClientReceiveSoundEvent.StaticSound event) {
        var recorder = activeRecorder();
        if (recorder == null || event.getRawAudio() == null) {
            return;
        }

        FlashbackVoiceChatSound soundPacket = new FlashbackVoiceChatSound.SoundStatic(event.getId(), event.getRawAudio().clone());
        submitSoundPacket(recorder, soundPacket);
    }

    public static void onSendSound(ClientSoundEvent event) {
        var recorder = activeRecorder();
        var api = SimpleVoiceChatPlugin.CLIENT_API;
        if (recorder == null || api == null || event.getRawAudio() == null) {
            return;
        }

        UUID id = ((VoicechatClientApiExtension) api).getOwnId();
        if (id == null) return;

        FlashbackVoiceChatSound soundPacket;
        if (api.getGroup() != null) {
            soundPacket = new FlashbackVoiceChatSound.SoundStatic(id, event.getRawAudio().clone());
        } else {
            soundPacket = new FlashbackVoiceChatSound.SoundEntity(id, event.getRawAudio().clone(), event.isWhispering(),
                (float) api.getVoiceChatDistance());
        }

        submitSoundPacket(recorder, soundPacket);
    }

    private static void submitSoundPacket(Recorder recorder, FlashbackVoiceChatSound soundPacket) {
        if (soundPacket.samples().length > FlashbackVoiceChatSound.MAX_FRAME_SAMPLES) return;
        Minecraft.getInstance().submit(() -> {
            if (activeRecorder() == recorder) {
                recorder.submitCustomTask(writer -> {
                    writer.startAction(ActionSimpleVoiceChatSound.INSTANCE);
                    FlashbackVoiceChatSound.STREAM_CODEC.encode(writer.friendlyByteBuf(), soundPacket);
                    writer.finishAction(ActionSimpleVoiceChatSound.INSTANCE);
                });
            }
        });
    }

}
