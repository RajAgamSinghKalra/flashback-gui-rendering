package com.moulberry.flashback.compat;

import com.moulberry.flashback.mixin.OptionsScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;

public final class ReplayResourcePacks {
    private ReplayResourcePacks() {
    }

    public static void openSelectionScreen(Minecraft minecraft) {
        var previous = minecraft.gui.screen();
        var optionsScreen = new OptionsScreen(previous, minecraft.options);
        minecraft.gui.setScreen(new PackSelectionScreen(minecraft.getResourcePackRepository(), repository -> {
            // Pack managers hook this vanilla callback, including when only pack options change.
            ((OptionsScreenAccessor) optionsScreen).flashback$applyPacks(repository);
            minecraft.gui.setScreen(previous);
        }, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
    }
}
