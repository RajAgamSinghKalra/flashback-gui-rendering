package com.moulberry.flashback.packet;

import com.moulberry.flashback.Flashback;
import io.netty.handler.codec.DecoderException;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record FlashbackSoundscape(Identifier dimension, @Nullable List<Sound> ambience, List<Sound> effects)
        implements CustomPacketPayload {
    public static final int MAX_AMBIENCE = 64;
    public static final int MAX_EFFECTS = 256;
    public static final Type<FlashbackSoundscape> TYPE = new Type<>(Flashback.createIdentifier("soundscape"));
    public static final StreamCodec<FriendlyByteBuf, FlashbackSoundscape> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> {
            buffer.writeIdentifier(packet.dimension);
            buffer.writeBoolean(packet.ambience != null);
            if (packet.ambience != null) writeSounds(buffer, packet.ambience);
            writeSounds(buffer, packet.effects);
        },
        buffer -> new FlashbackSoundscape(buffer.readIdentifier(),
            buffer.readBoolean() ? readSounds(buffer, MAX_AMBIENCE) : null, readSounds(buffer, MAX_EFFECTS)));

    @Override
    public Type<FlashbackSoundscape> type() {
        return TYPE;
    }

    public enum Origin {
        AMBIENT, DRIP, FOOTSTEPS, SOUNDS, SURROUNDINGS, WORLD_ALIVE, SUBTLE_EFFECTS, IMMERSIVE_VFX, PARTICLE_RAIN;

        public int bit() { return 1 << this.ordinal(); }

        public boolean tracksActive(SoundInstance sound) {
            return this == AMBIENT || this.ordinal() >= SURROUNDINGS.ordinal()
                && (sound.isLooping() || sound instanceof net.minecraft.client.resources.sounds.TickableSoundInstance);
        }

        public static @Nullable Origin identify(SoundInstance sound) {
            var identifier = sound.getIdentifier();
            if (identifier == null) return null;
            String namespace = identifier.getNamespace();
            String className = sound.getClass().getName();
            if (className.startsWith("team.creative.ambientsounds.sound.AmbientSound")) return AMBIENT;
            if (namespace.equals("presencefootsteps") || className.startsWith("eu.ha3.presencefootsteps.")) return FOOTSTEPS;
            if (namespace.equals("sounds") || className.startsWith("dev.imb11.sounds.")) return SOUNDS;
            if (namespace.equals("dsurround") || className.startsWith("org.orecruncher.dsurround.")) return SURROUNDINGS;
            if (namespace.equals("worldalive") || namespace.equals("cosycritters") || className.startsWith("pigcart.cosycritters.")) return WORLD_ALIVE;
            if (namespace.equals("subtle_effects") || className.startsWith("einstein.subtle_effects.")) return SUBTLE_EFFECTS;
            if (namespace.equals("immersivevfx") || className.startsWith("com.shinyflvres.immersivevfx.")) return IMMERSIVE_VFX;
            if (namespace.equals("particlerain") || className.startsWith("pigcart.particlerain.")) return PARTICLE_RAIN;
            if (namespace.equals("minecraft") && (identifier.getPath().equals("block.pointed_dripstone.drip_water")
                || identifier.getPath().equals("block.pointed_dripstone.drip_lava"))) return DRIP;
            return null;
        }
    }

    public record Sound(Origin origin, int channel, Identifier event, Identifier file, SoundSource category,
                        SoundInstance.Attenuation attenuation, boolean relative, boolean looping, boolean stream,
                        int distance, float volume, float pitch, double x, double y, double z) {}

    private static void writeSounds(FriendlyByteBuf buffer, List<Sound> sounds) {
        buffer.writeVarInt(sounds.size());
        for (Sound sound : sounds) {
            buffer.writeEnum(sound.origin);
            buffer.writeVarInt(sound.channel);
            buffer.writeIdentifier(sound.event);
            buffer.writeIdentifier(sound.file);
            buffer.writeEnum(sound.category);
            buffer.writeEnum(sound.attenuation);
            buffer.writeBoolean(sound.relative);
            buffer.writeBoolean(sound.looping);
            buffer.writeBoolean(sound.stream);
            buffer.writeVarInt(sound.distance).writeFloat(sound.volume).writeFloat(sound.pitch);
            buffer.writeDouble(sound.x).writeDouble(sound.y).writeDouble(sound.z);
        }
    }

    private static List<Sound> readSounds(FriendlyByteBuf buffer, int max) {
        int size = buffer.readVarInt();
        if (size < 0 || size > max) throw new DecoderException("Invalid recorded sound count");
        List<Sound> sounds = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            Sound sound = new Sound(buffer.readEnum(Origin.class), buffer.readVarInt(), buffer.readIdentifier(),
                buffer.readIdentifier(), buffer.readEnum(SoundSource.class), buffer.readEnum(SoundInstance.Attenuation.class),
                buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(),
                buffer.readFloat(), buffer.readFloat(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            if (sound.distance < 0 || sound.distance > 65536 || !Float.isFinite(sound.volume) || !Float.isFinite(sound.pitch)
                || !Double.isFinite(sound.x) || !Double.isFinite(sound.y) || !Double.isFinite(sound.z)) {
                throw new DecoderException("Invalid recorded sound parameters");
            }
            sounds.add(sound);
        }
        return sounds;
    }
}
