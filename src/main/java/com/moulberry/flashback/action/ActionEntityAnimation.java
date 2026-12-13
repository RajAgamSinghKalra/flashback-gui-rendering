package com.moulberry.flashback.action;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

public final class ActionEntityAnimation implements Action {
    public static final ActionEntityAnimation INSTANCE = new ActionEntityAnimation();
    private static final Identifier NAME = Flashback.createIdentifier("action/entity_animation_optional");

    private ActionEntityAnimation() {}

    @Override
    public Identifier name() {
        return NAME;
    }

    @Override
    public void handle(ReplayServer server, RegistryFriendlyByteBuf buffer) {
        buffer.skipBytes(buffer.readableBytes());
    }
}
