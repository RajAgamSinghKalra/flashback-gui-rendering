package com.moulberry.flashback.mixin.playback;

import com.mojang.math.Transformation;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DisplayRenderer.class)
public abstract class MixinDisplayRenderer {
    @Unique
    private static final boolean flashback$recordTerrainDisplays = FabricLoader.getInstance().isModLoaded("timber_tales")
        || FabricLoader.getInstance().isModLoaded("veinminer");

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Display;Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;F)V",
        at = @At("RETURN"))
    private void flashback$restoreDisplayPose(Display entity, DisplayEntityRenderState state, float partialTick, CallbackInfo ci) {
        if (state.renderState == null || !(entity instanceof Display.BlockDisplay || entity instanceof Display.ItemDisplay)) return;
        var nativeState = state.renderState;
        var track = RecordedEntityAnimation.Track.DISPLAY_TRANSFORM;
        if (Flashback.isInReplay()) {
            var pose = RecordedEntityAnimation.pose(entity.getUUID(), track, "", 14);
            if (pose == null) return;
            var transform = new Transformation(new Vector3f(pose[0], pose[1], pose[2]),
                new Quaternionf(pose[3], pose[4], pose[5], pose[6]), new Vector3f(pose[7], pose[8], pose[9]),
                new Quaternionf(pose[10], pose[11], pose[12], pose[13]));
            state.renderState = new Display.RenderState(ignored -> transform, nativeState.billboardConstraints(),
                nativeState.brightnessOverride(), nativeState.shadowRadius(), nativeState.shadowStrength(), nativeState.glowColorOverride());
        } else if (flashback$recordTerrainDisplays && Flashback.RECORDER != null) {
            var pose = nativeState.transformation().get(state.interpolationProgress);
            var offset = pose.translation();
            var left = pose.leftRotation();
            var scale = pose.scale();
            var right = pose.rightRotation();
            RecordedEntityAnimation.capture(entity.getUUID(), track, "", false,
                offset.x(), offset.y(), offset.z(), left.x(), left.y(), left.z(), left.w(), scale.x(), scale.y(), scale.z(),
                right.x(), right.y(), right.z(), right.w());
        }
    }
}
