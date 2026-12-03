package com.moulberry.flashback.action;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.packet.FlashbackSoundscape;
import com.moulberry.flashback.playback.ReplayServer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

import java.util.List;

public final class ActionSoundscape implements Action {
    public static final ActionSoundscape INSTANCE = new ActionSoundscape();
    private static final Identifier NAME = Flashback.createIdentifier("action/soundscape_optional");

    private ActionSoundscape() {}

    @Override
    public Identifier name() {
        return NAME;
    }

    @Override
    public void handle(ReplayServer replay, RegistryFriendlyByteBuf buffer) {
        var payload = FlashbackSoundscape.STREAM_CODEC.decode(buffer);
        if (payload.ambience() == null && payload.effects().isEmpty()) return;
        var export = Flashback.EXPORT_JOB;
        boolean effects = !replay.isProcessingSnapshot && !replay.fastForwarding &&
            (export != null ? export.getSettings().recordAudio() && export.getCurrentTickDouble() > 0.0 : !replay.replayPaused);
        if (!effects) {
            if (payload.ambience() == null) return;
            payload = new FlashbackSoundscape(payload.dimension(), payload.ambience(), List.of());
        }
        for (var viewer : replay.getReplayViewers()) ServerPlayNetworking.send(viewer, payload);
    }
}
