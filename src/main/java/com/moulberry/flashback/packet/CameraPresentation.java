package com.moulberry.flashback.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public record CameraPresentation(@Nullable Shoulder shoulder, @Nullable Zoom zoom, @Nullable Focus focus,
                                 @Nullable Music music, boolean passiveChat, float shoulderOpacity) {
    public record Shoulder(int flags, float x, float y) {
        public static final int OFFSET = 1, DYNAMIC = 2, VISIBLE = 4, OBSTRUCTED = 8, INDICATOR = 16;
        public boolean has(int flag) { return (this.flags & flag) != 0; }
    }

    public record Zoom(int overlay, @Nullable Identifier texture, float amount, float hudScale, float crosshairAlpha) {
        public static final int VIGNETTE = 1, SPYGLASS = 2;
    }

    public record Focus(float distance, float halfWidth, float radius, float opacity, long generation, boolean depth) {}

    public record Music(Identifier path, int startTick, float seconds, float gain) {}

    public static CameraPresentation read(FriendlyByteBuf buffer, int version) {
        int flags = buffer.readUnsignedByte();
        Shoulder shoulder = (flags & 1) == 0 ? null : new Shoulder(buffer.readUnsignedByte(), buffer.readFloat(), buffer.readFloat());
        Zoom zoom = null;
        if ((flags & 2) != 0) {
            int overlay = buffer.readUnsignedByte();
            zoom = new Zoom(overlay, overlay == 0 ? null : buffer.readIdentifier(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
        }
        Focus focus = (flags & 4) == 0 ? null : new Focus(buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
            buffer.readFloat(), buffer.readLong(), buffer.readBoolean());
        Music music = (flags & 8) == 0 ? null : new Music(buffer.readIdentifier(), buffer.readVarInt(), buffer.readFloat(), buffer.readFloat());
        float opacity = version >= 8 && (flags & 32) != 0 ? buffer.readFloat() : 1f;
        return new CameraPresentation(shoulder, zoom, focus, music, (flags & 16) != 0, opacity);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeByte((shoulder != null ? 1 : 0) | (zoom != null ? 2 : 0) | (focus != null ? 4 : 0)
            | (music != null ? 8 : 0) | (passiveChat ? 16 : 0) | (shoulderOpacity < 1f ? 32 : 0));
        if (shoulder != null) {
            buffer.writeByte(shoulder.flags());
            buffer.writeFloat(shoulder.x());
            buffer.writeFloat(shoulder.y());
        }
        if (zoom != null) {
            buffer.writeByte(zoom.overlay());
            if (zoom.overlay() != 0) buffer.writeIdentifier(Objects.requireNonNull(zoom.texture()));
            buffer.writeFloat(zoom.amount());
            buffer.writeFloat(zoom.hudScale());
            buffer.writeFloat(zoom.crosshairAlpha());
        }
        if (focus != null) {
            buffer.writeFloat(focus.distance());
            buffer.writeFloat(focus.halfWidth());
            buffer.writeFloat(focus.radius());
            buffer.writeFloat(focus.opacity());
            buffer.writeLong(focus.generation());
            buffer.writeBoolean(focus.depth());
        }
        if (music != null) {
            buffer.writeIdentifier(music.path());
            buffer.writeVarInt(music.startTick());
            buffer.writeFloat(music.seconds());
            buffer.writeFloat(music.gain());
        }
        if (shoulderOpacity < 1f) buffer.writeFloat(shoulderOpacity);
    }

    public CameraPresentation interpolate(@Nullable CameraPresentation next, float t) {
        if (next == null) return this;
        Shoulder s = this.shoulder;
        if (s != null && next.shoulder != null && next.shoulder.flags == s.flags) {
            s = new Shoulder(s.flags, Mth.lerp(t, s.x, next.shoulder.x), Mth.lerp(t, s.y, next.shoulder.y));
        }
        Zoom z = this.zoom;
        if (z != null && next.zoom != null && next.zoom.overlay == z.overlay && Objects.equals(z.texture, next.zoom.texture)) {
            z = new Zoom(z.overlay, z.texture, Mth.lerp(t, z.amount, next.zoom.amount),
                Mth.lerp(t, z.hudScale, next.zoom.hudScale), Mth.lerp(t, z.crosshairAlpha, next.zoom.crosshairAlpha));
        }
        Focus f = this.focus;
        if (f != null && next.focus != null && next.focus.depth == f.depth && next.focus.generation == f.generation) {
            f = new Focus(Mth.lerp(t, f.distance, next.focus.distance), Mth.lerp(t, f.halfWidth, next.focus.halfWidth),
                Mth.lerp(t, f.radius, next.focus.radius), Mth.lerp(t, f.opacity, next.focus.opacity), f.generation, f.depth);
        }
        Music m = this.music;
        if (m != null && next.music != null && next.music.startTick == m.startTick && next.music.path.equals(m.path)) {
            m = new Music(m.path, m.startTick, Mth.lerp(t, m.seconds, next.music.seconds), Mth.lerp(t, m.gain, next.music.gain));
        }
        return new CameraPresentation(s, z, f, m, this.passiveChat, Mth.lerp(t, this.shoulderOpacity, next.shoulderOpacity));
    }
}
