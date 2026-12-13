package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.ext.AnimationActorState;
import com.moulberry.flashback.mixin.playback.AccessorAnimationModelPart;
import com.moulberry.flashback.visuals.RecordedEntityAnimation;
import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

public final class FoxReplayPose {
    private static final boolean EMF = FabricLoader.getInstance().isModLoaded("entity_model_features");
    private static final Identifier FOX_MODEL = Identifier.withDefaultNamespace("optifine/cem/fox.jem");
    private static final Map<ModelPart, List<ModelPart>> modelParts = new IdentityHashMap<>();
    private static PackResources modelSource;
    private static String activeModel;

    private FoxReplayPose() {}

    public static void apply(ModelPart root, FoxRenderState state) {
        if (!EMF || Flashback.RECORDER == null && !Flashback.isInReplay()) return;
        var actor = ((AnimationActorState) state).flashback$getAnimationActor();
        if (actor == null) return;
        var resource = Minecraft.getInstance().getResourceManager().getResource(FOX_MODEL);
        var sourcePack = resource.map(net.minecraft.server.packs.resources.Resource::source).orElse(null);
        if (sourcePack != modelSource) {
            modelSource = sourcePack;
            modelParts.clear();
            activeModel = resource.map(model -> {
                try (var source = model.open()) {
                    var crc = new CRC32();
                    crc.update(source.readAllBytes());
                    return Long.toHexString(crc.getValue());
                } catch (IOException e) {
                    Flashback.LOGGER.warn("Could not identify the active fox model", e);
                    return null;
                }
            }).orElse(null);
        }
        if (activeModel == null) return;
        var parts = modelParts.computeIfAbsent(root, part -> {
            var ordered = new ArrayList<ModelPart>();
            collectParts(part, ordered);
            return List.copyOf(ordered);
        });
        String variant = activeModel + (state.isBaby ? "/baby" : "/adult");
        if (Flashback.isInReplay()) {
            float[] values = RecordedEntityAnimation.pose(actor, Track.FOX_MODEL, variant, parts.size() * 10);
            if (values == null) return;
            int i = 0;
            for (ModelPart part : parts) {
                part.setPos(values[i++], values[i++], values[i++]);
                part.setRotation(values[i++], values[i++], values[i++]);
                part.xScale = values[i++];
                part.yScale = values[i++];
                part.zScale = values[i++];
                int visibility = (int)values[i++];
                part.visible = (visibility & 1) != 0;
                part.skipDraw = (visibility & 2) != 0;
            }
            return;
        }
        float[] values = new float[parts.size() * 10];
        int i = 0;
        for (ModelPart part : parts) {
            values[i++] = part.x;
            values[i++] = part.y;
            values[i++] = part.z;
            values[i++] = part.xRot;
            values[i++] = part.yRot;
            values[i++] = part.zRot;
            values[i++] = part.xScale;
            values[i++] = part.yScale;
            values[i++] = part.zScale;
            values[i++] = (part.visible ? 1 : 0) | (part.skipDraw ? 2 : 0);
        }
        RecordedEntityAnimation.capture(actor, Track.FOX_MODEL, variant, false, values);
    }

    private static void collectParts(ModelPart part, ArrayList<ModelPart> parts) {
        parts.add(part);
        ((AccessorAnimationModelPart)(Object) part).flashback$animationChildren().entrySet().stream()
            .sorted(Map.Entry.comparingByKey()).forEach(child -> collectParts(child.getValue(), parts));
    }
}
