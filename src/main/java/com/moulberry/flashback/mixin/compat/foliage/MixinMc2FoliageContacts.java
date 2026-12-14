package com.moulberry.flashback.mixin.compat.foliage;

import com.moulberry.flashback.visuals.RecordedEntityAnimation.Track;
import com.moulberry.flashback.visuals.RecordedEnvironment;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

@IfModLoaded("mc2_interactivefoliage")
@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageInteraction", remap = false)
public class MixinMc2FoliageContacts {
    @Shadow @Final private static float[] CELL_POSITIONS;
    @Shadow @Final private static float[] CELL_FORCES;
    @Shadow @Final private static float[] CELL_BOUNDS;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private static void flashback$restoreContacts(Vec3 camera, CallbackInfoReturnable<Integer> cir) {
        var sample = RecordedEnvironment.sample(Track.MC2_FOLIAGE_CONTACTS, 2.5);
        if (sample == null) return;
        var data = sample.values();
        if (data.length < 4 || (data.length - 4) % 6 != 0) return;
        int count = (data.length - 4) / 6;
        if (count > CELL_POSITIONS.length / 4) return;
        Arrays.fill(CELL_POSITIONS, 0);
        Arrays.fill(CELL_FORCES, 0);
        Arrays.fill(CELL_BOUNDS, 0);
        int originX = ((int)data[0] << 16) | (int)data[1];
        int originZ = ((int)data[2] << 16) | (int)data[3];
        for (int i = 0; i < count; i++) {
            int source = 4 + i * 6;
            int offset = i * 4;
            CELL_POSITIONS[offset] = (float)(originX - camera.x + data[source]);
            CELL_POSITIONS[offset + 1] = (float)(data[source + 1] - camera.y);
            CELL_POSITIONS[offset + 2] = (float)(originZ - camera.z + data[source + 2]);
            System.arraycopy(data, source + 3, CELL_FORCES, offset, 3);
            for (int axis = 0; axis < 3; axis++) {
                float coordinate = CELL_POSITIONS[offset + axis];
                CELL_BOUNDS[axis] = i == 0 ? coordinate : Math.min(CELL_BOUNDS[axis], coordinate);
                CELL_BOUNDS[axis + 3] = i == 0 ? coordinate : Math.max(CELL_BOUNDS[axis + 3], coordinate);
            }
        }
        cir.setReturnValue(count);
    }

    @Inject(method = "update", at = @At("RETURN"))
    private static void flashback$captureContacts(Vec3 camera, CallbackInfoReturnable<Integer> cir) {
        RecordedEnvironment.capture(Track.MC2_FOLIAGE_CONTACTS, 0.33, () -> {
            int count = cir.getReturnValueI();
            float[] data = new float[4 + count * 6];
            int originX = Mth.floor(camera.x);
            int originZ = Mth.floor(camera.z);
            data[0] = originX >> 16;
            data[1] = originX & 65535;
            data[2] = originZ >> 16;
            data[3] = originZ & 65535;
            for (int i = 0; i < count; i++) {
                int target = 4 + i * 6;
                int offset = i * 4;
                data[target] = Math.round(CELL_POSITIONS[offset] + camera.x - originX);
                data[target + 1] = Math.round(CELL_POSITIONS[offset + 1] + camera.y);
                data[target + 2] = Math.round(CELL_POSITIONS[offset + 2] + camera.z - originZ);
                System.arraycopy(CELL_FORCES, offset, data, target + 3, 3);
            }
            return data;
        });
    }
}
