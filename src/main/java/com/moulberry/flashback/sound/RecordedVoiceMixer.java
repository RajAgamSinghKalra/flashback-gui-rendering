package com.moulberry.flashback.sound;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackVoiceChatSound;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mixes voice PCM on the export clock. The normal voice chat speaker consumes
 * packets on a real-time worker, independently of the exported audio frames.
 */
public final class RecordedVoiceMixer {
    private static final int MAX_SPEAKERS = 128;
    private static final int MAX_FRAMES_PER_SPEAKER = 25;
    private static final Map<UUID, Stream> streams = new LinkedHashMap<>();

    private record Frame(FlashbackVoiceChatSound data, float gain) {}
    private static final class Stream {
        final ArrayDeque<Frame> frames = new ArrayDeque<>();
        int offset;
    }

    private RecordedVoiceMixer() {}

    public static void submit(FlashbackVoiceChatSound sound, float gain) {
        if (sound.samples().length == 0 || !Float.isFinite(gain) || gain <= 0f) return;
        var stream = streams.get(sound.source());
        if (stream == null) {
            if (streams.size() >= MAX_SPEAKERS) return;
            stream = new Stream();
            streams.put(sound.source(), stream);
        }
        if (stream.frames.size() >= MAX_FRAMES_PER_SPEAKER) return;
        stream.frames.addLast(new Frame(sound, gain));
    }

    public static void mix(Minecraft mc, FloatBuffer output, int channels) {
        if (streams.isEmpty()) return;
        var job = Flashback.EXPORT_JOB;
        if (job == null || !job.getSettings().recordAudio() || mc.level == null) {
            clear();
            return;
        }
        var state = job.getSettings().editorState();
        Camera camera = state.getAudioCamera();
        if (camera == null) camera = mc.gameRenderer.mainCamera();
        int length = output.remaining() / channels;
        int start = output.position();
        for (var iterator = streams.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            if (state.muteVoice.contains(entry.getKey()) || state.hideDuringExport.contains(entry.getKey())) {
                iterator.remove();
                continue;
            }
            var stream = entry.getValue();
            int sampleIndex = 0;
            while (sampleIndex < length && !stream.frames.isEmpty()) {
                var frame = stream.frames.getFirst();
                float pan = 0f;
                float gain = frame.gain;
                Vec3 point = null;
                float distance = 0f;
                switch (frame.data) {
                    case FlashbackVoiceChatSound.SoundLocational locational -> {
                        point = locational.position();
                        distance = locational.distance();
                    }
                    case FlashbackVoiceChatSound.SoundEntity entitySound -> {
                        var entity = mc.level.getEntities().get(entitySound.source());
                        if (entity != null) point = entitySound.whispering() ? entity.getEyePosition() : entity.position();
                        else gain = 0f;
                        distance = entitySound.distance();
                    }
                    default -> {}
                }
                if (point != null && distance > 0f) {
                    var relative = point.subtract(camera.position());
                    gain *= Mth.clamp(1f - (float)(relative.length() / distance), 0f, 1f);
                    var left = camera.leftVector();
                    var direction = relative.normalize();
                    pan = Mth.clamp(-(float)(direction.x * left.x() + direction.y * left.y() + direction.z * left.z()), -1f, 1f);
                }
                float leftGain = gain * (channels == 1 ? 1f : (float)Math.sqrt(1f - pan));
                float rightGain = gain * (float)Math.sqrt(1f + pan);
                short[] data = frame.data.samples();
                int count = Math.min(length - sampleIndex, data.length - stream.offset);
                for (int i = 0; i < count; i++, sampleIndex++) {
                    float value = data[stream.offset + i] / 32768f;
                    int index = start + sampleIndex * channels;
                    output.put(index, output.get(index) + value * leftGain);
                    if (channels == 2) output.put(index + 1, output.get(index + 1) + value * rightGain);
                }
                stream.offset += count;
                if (stream.offset == data.length) {
                    stream.frames.removeFirst();
                    stream.offset = 0;
                }
            }
            if (stream.frames.isEmpty()) iterator.remove();
        }
        for (int i = start; i < output.limit(); i++) output.put(i, Mth.clamp(output.get(i), -1f, 1f));
    }

    public static void clear() {
        streams.clear();
    }
}
