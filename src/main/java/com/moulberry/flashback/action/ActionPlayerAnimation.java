package com.moulberry.flashback.action;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

/** Indexed by the renderer. Playback can skip the action on the simulation thread. */
public final class ActionPlayerAnimation implements Action {
    public static final ActionPlayerAnimation INSTANCE = new ActionPlayerAnimation();
    private static final Identifier NAME = Flashback.createIdentifier("action/player_animation_optional");

    private ActionPlayerAnimation() {}

    @Override
    public Identifier name() {
        return NAME;
    }

    @Override
    public void handle(ReplayServer server, RegistryFriendlyByteBuf buffer) {
        buffer.skipBytes(buffer.readableBytes());
    }
}
