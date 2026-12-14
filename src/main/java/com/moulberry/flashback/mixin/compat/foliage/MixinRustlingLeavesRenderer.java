package com.moulberry.flashback.mixin.compat.foliage;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.compat.RustlingLeavesReplay;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@IfModLoaded("rustling_leaves")
@Pseudo
@Mixin(targets = "com.pockyl.rustling_leaves.client.LeafRenderer", remap = false)
public class MixinRustlingLeavesRenderer {
    @Unique private final RustlingLeavesReplay.RenderState flashback$leaves = new RustlingLeavesReplay.RenderState();

    @WrapMethod(method = "render")
    private void flashback$recordedLeafRender(Vec3 camera, Vector3fc look, Frustum frustum, Matrix4f modelView,
                                             Matrix4f projection, float partialTick, Operation<Void> original) {
        var restore = RustlingLeavesReplay.prepare(this, this.flashback$leaves, camera);
        try {
            original.call(camera, look, frustum, modelView, projection, restore == null ? partialTick : restore.partialTick());
        } finally {
            if (restore != null) restore.restore();
        }
    }
}
