package com.moulberry.flashback.mixin;

import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(OptionsScreen.class)
public interface OptionsScreenAccessor {
    @Invoker("applyPacks")
    void flashback$applyPacks(PackRepository repository);
}
