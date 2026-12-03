package com.moulberry.flashback.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.gl.program.ProgramUniforms;
import org.jetbrains.annotations.Nullable;

public class IrisApiWrapper {

    public static boolean isIrisAvailable() {
        return FabricLoader.getInstance().isModLoaded("iris");
    }

    public static boolean isShaderPackInUse() {
        return IrisApi.getInstance().isShaderPackInUse();
    }

    public static @Nullable String getCurrentPackName() {
        return Iris.getCurrentPackName();
    }

    public static Screen openShaderPackScreen(@Nullable Screen parent) {
        return (Screen) IrisApi.getInstance().openMainIrisScreenObj(parent);
    }

    public static String getShaderPackScreenLanguageKey() {
        return IrisApi.getInstance().getMainScreenLanguageKey();
    }

    public static void clearActiveUniformListeners() {
        ProgramUniforms.clearActiveUniforms();
    }

}
