package com.moulberry.flashback.action;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

public final class ActionChestLidSnapshot implements Action {
    public static final ActionChestLidSnapshot INSTANCE = new ActionChestLidSnapshot();
    private static final Identifier NAME = Flashback.createIdentifier("action/chest_lid_snapshot_optional");

    private ActionChestLidSnapshot() {}

    @Override
    public Identifier name() {
        return NAME;
    }

    @Override
    public void handle(ReplayServer server, RegistryFriendlyByteBuf buffer) {
        server.handleChestLidSnapshot(buffer);
    }
}
