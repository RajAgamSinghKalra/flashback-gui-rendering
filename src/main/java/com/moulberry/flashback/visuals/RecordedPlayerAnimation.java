package com.moulberry.flashback.visuals;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.io.ReplayCameraTracks;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;
import java.util.UUID;

public final class RecordedPlayerAnimation {
    private static final int PART_SIZE = 9;
    private static final boolean RECORD_BODY = FabricLoader.getInstance().isModLoaded("punchy_moves")
        || FabricLoader.getInstance().isModLoaded("touch_n_motion");
    private static boolean worldRender;

    public enum Track {
        BODY(13 * PART_SIZE), LEFT_ARM(2 * PART_SIZE + 16), RIGHT_ARM(2 * PART_SIZE + 16),
        LEFT_ITEM(3 * PART_SIZE + 16), RIGHT_ITEM(3 * PART_SIZE + 16), ITEM_USE(2), BODY_ROTATION(16);

        private final int size;

        Track(int size) {
            this.size = size;
        }
    }

    public record Sample(double time, UUID actor, Track track, float[] values) {
        public void write(FriendlyByteBuf buffer) {
            buffer.writeDouble(time);
            buffer.writeUUID(actor);
            buffer.writeByte(track.ordinal());
            for (float value : values) buffer.writeFloat(value);
        }

        public static Sample read(FriendlyByteBuf buffer) {
            double time = buffer.readDouble();
            UUID actor = buffer.readUUID();
            int channel = buffer.readUnsignedByte();
            if (channel >= Track.values().length) throw new IllegalArgumentException("Unknown player animation track");
            Track track = Track.values()[channel];
            float[] values = new float[track.size];
            for (int i = 0; i < values.length; i++) values[i] = buffer.readFloat();
            return new Sample(time, actor, track, values);
        }
    }

    private RecordedPlayerAnimation() {}

    public static boolean setWorldRender(boolean rendering) {
        boolean previous = worldRender;
        worldRender = rendering;
        return previous;
    }

    public static @Nullable Entity bodyActor(AvatarRenderState state) {
        if (!worldRender || state.isSpectator || (!Flashback.isInReplay() && (!RECORD_BODY || Flashback.RECORDER == null))) return null;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return null;
        Entity actor = minecraft.level.getEntity(state.id);
        if (Flashback.isInReplay()) return RecordedCameraRenderState.isRecordedAvatar(actor) ? actor : null;
        return actor == minecraft.player ? actor : null;
    }

    public record ItemUse(int remaining, @Nullable InteractionHand hand) {}

    public static @Nullable ItemUse itemUse(Entity actor) {
        if (!Flashback.isInReplay() || !RecordedCameraRenderState.isRecordedAvatar(actor)) return null;
        var server = Flashback.getReplayServer();
        if (server == null) return null;
        double time = CameraStateHandler.currentReplaySampleTime(0.0f);
        var samples = server.getCameraTracks(time).playerAnimations().get(Track.ITEM_USE.ordinal());
        int index = ReplayCameraTracks.upperBound(samples, time, Sample::time) - 1;
        if (index < 0) return null;
        var sample = samples.get(index);
        if (time - sample.time > 1.0 || !sample.actor.equals(actor.getUUID())) return null;
        int remaining = (int) sample.values[0];
        var hand = remaining <= 0 ? null : sample.values[1] == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        return new ItemUse(remaining, hand);
    }

    public static void captureItemUse(AbstractClientPlayer player, float partialTick) {
        var recorder = Flashback.RECORDER;
        if (recorder == null || player == null) return;
        double time = recorder.reservePlayerAnimationSample(Track.ITEM_USE, partialTick);
        if (Double.isFinite(time)) {
            int ticks = player.isUsingItem() ? Math.max(0, player.getUseItemRemainingTicks()) : 0;
            recorder.addPlayerAnimationSample(new Sample(time, player.getUUID(), Track.ITEM_USE,
                new float[]{ticks, ticks > 0 && player.getUsedItemHand() == InteractionHand.OFF_HAND ? 1 : 0}));
        }
    }

    public static void body(PlayerModel model, AvatarRenderState state, boolean capture) {
        Entity actor = bodyActor(state);
        if (actor == null) return;
        if (Flashback.isInReplay()) {
            restore(actor, Track.BODY, null, bodyParts(model));
        } else if (capture) {
            submit(actor, Track.BODY, null, bodyParts(model));
        }
    }

    private static ModelPart[] bodyParts(PlayerModel model) {
        return new ModelPart[]{model.root(), model.head, model.hat, model.body, model.leftArm, model.rightArm,
            model.leftLeg, model.rightLeg, model.leftSleeve, model.rightSleeve, model.leftPants, model.rightPants,
            model.jacket};
    }

    public static void submit(Entity actor, Track track, @Nullable Matrix4f matrix, ModelPart... parts) {
        var recorder = Flashback.RECORDER;
        if (recorder == null || Flashback.isInReplay()) return;
        var minecraft = Minecraft.getInstance();
        if (actor != minecraft.player) return;
        double time = recorder.reservePlayerAnimationSample(track, minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (!Double.isFinite(time)) return;

        float[] values = new float[track.size];
        for (int i = 0; i < parts.length; i++) store(parts[i], values, i * PART_SIZE);
        if (matrix != null) matrix.get(values, parts.length * PART_SIZE);
        for (float value : values) if (!Float.isFinite(value)) return;
        recorder.addPlayerAnimationSample(new Sample(time, actor.getUUID(), track, values));
    }

    public static boolean restore(Entity actor, Track track, @Nullable Matrix4f matrix, ModelPart... parts) {
        var server = Flashback.getReplayServer();
        if (server == null) return false;
        double time = CameraStateHandler.currentReplaySampleTime(0.0f);
        List<Sample> samples = server.getCameraTracks(time).playerAnimations().get(track.ordinal());
        int next = ReplayCameraTracks.upperBound(samples, time, Sample::time);
        Sample before = null;
        Sample after = null;
        for (int i = next - 1; i >= 0 && time - samples.get(i).time <= 1.0; i--) {
            Sample sample = samples.get(i);
            if (sample.actor.equals(actor.getUUID())) {
                before = sample;
                break;
            }
        }
        for (int i = next; i < samples.size() && samples.get(i).time - time <= 1.0; i++) {
            Sample sample = samples.get(i);
            if (sample.actor.equals(actor.getUUID())) {
                after = sample;
                break;
            }
        }
        if (before == null && after == null) return false;
        if (before == null || (after != null && after.time - before.time > 1.25 && time - before.time > after.time - time)) {
            before = after;
        }
        if (after == null || after.time - before.time > 1.25) after = before;
        float amount = before == after ? 0.0f : Mth.clamp((float)((time - before.time) / (after.time - before.time)), 0.0f, 1.0f);
        float[] a = before.values;
        float[] b = after.values;
        for (int i = 0; i < parts.length; i++) apply(parts[i], a, b, i * PART_SIZE, amount);
        if (matrix != null) {
            // A sampled matrix contains the mod's full composition. Interpolate model parts,
            // but keep the matrix orthogonal by taking the closest original sample.
            matrix.set(amount < 0.5f ? a : b, parts.length * PART_SIZE);
        }
        return true;
    }

    public static boolean hasPose(Entity actor, Track track) {
        var server = Flashback.getReplayServer();
        if (server == null) return false;
        double time = CameraStateHandler.currentReplaySampleTime(0);
        var samples = server.getCameraTracks(time).playerAnimations().get(track.ordinal());
        int index = ReplayCameraTracks.upperBound(samples, time - 1.0, Sample::time);
        while (index < samples.size() && samples.get(index).time <= time + 1.0) {
            if (samples.get(index++).actor.equals(actor.getUUID())) return true;
        }
        return false;
    }

    private static void store(ModelPart part, float[] values, int i) {
        values[i] = part.x;
        values[i + 1] = part.y;
        values[i + 2] = part.z;
        values[i + 3] = part.xRot;
        values[i + 4] = part.yRot;
        values[i + 5] = part.zRot;
        values[i + 6] = part.xScale;
        values[i + 7] = part.yScale;
        values[i + 8] = part.zScale;
    }

    private static void apply(ModelPart part, float[] a, float[] b, int i, float amount) {
        part.setPos(Mth.lerp(amount, a[i], b[i]), Mth.lerp(amount, a[i + 1], b[i + 1]),
            Mth.lerp(amount, a[i + 2], b[i + 2]));
        part.setRotation(angle(a[i + 3], b[i + 3], amount), angle(a[i + 4], b[i + 4], amount),
            angle(a[i + 5], b[i + 5], amount));
        part.xScale = Mth.lerp(amount, a[i + 6], b[i + 6]);
        part.yScale = Mth.lerp(amount, a[i + 7], b[i + 7]);
        part.zScale = Mth.lerp(amount, a[i + 8], b[i + 8]);
    }

    private static float angle(float from, float to, float amount) {
        return from + (float)Math.IEEEremainder(to - from, 2 * Math.PI) * amount;
    }
}
