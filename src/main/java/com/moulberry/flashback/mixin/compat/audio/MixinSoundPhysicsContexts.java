package com.moulberry.flashback.mixin.compat.audio;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.moulberry.flashback.sound.SoundPhysicsContexts;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@IfModLoaded("sound_physics_remastered")
@Pseudo
@Mixin(targets = "com.sonicether.soundphysics.SoundPhysics", remap = false)
public abstract class MixinSoundPhysicsContexts {
    @Shadow private static int auxFXSlot0;
    @Shadow private static int auxFXSlot1;
    @Shadow private static int auxFXSlot2;
    @Shadow private static int auxFXSlot3;
    @Shadow private static int reverb0;
    @Shadow private static int reverb1;
    @Shadow private static int reverb2;
    @Shadow private static int reverb3;
    @Shadow private static int directFilter0;
    @Shadow private static int sendFilter0;
    @Shadow private static int sendFilter1;
    @Shadow private static int sendFilter2;
    @Shadow private static int sendFilter3;
    @Shadow private static int maxAuxSends;
    @Unique private static boolean flashback$initializing;

    @WrapMethod(method = "init")
    private static void flashback$initializeContext(Operation<Void> original) {
        synchronized (SoundPhysicsContexts.effects) {
            long context = SoundPhysicsContexts.current();
            if (context == 0L) {
                original.call();
                return;
            }
            int[] previous = flashback$readHandles();
            flashback$setHandles(new int[previous.length]);
            flashback$initializing = true;
            try {
                original.call();
                SoundPhysicsContexts.effects.put(context, flashback$readHandles());
            } finally {
                flashback$initializing = false;
                flashback$setHandles(previous);
            }
        }
    }

    @WrapMethod(method = "syncReverbParams")
    private static void flashback$updateContextReverb(Operation<Void> original) {
        synchronized (SoundPhysicsContexts.effects) {
            if (flashback$initializing) {
                original.call();
                return;
            }
            int[] handles = SoundPhysicsContexts.effects.get(SoundPhysicsContexts.current());
            if (handles == null || handles[8] == 0) return;
            flashback$setHandles(handles);
            original.call();
        }
    }

    @WrapMethod(method = "setEnvironment")
    private static void flashback$useContextFilters(int sourceID, float gain0, float gain1, float gain2, float gain3,
        float cutoff0, float cutoff1, float cutoff2, float cutoff3, float directCutoff, float directGain,
        Operation<Void> original) {
        synchronized (SoundPhysicsContexts.effects) {
            int[] handles = SoundPhysicsContexts.effects.get(SoundPhysicsContexts.current());
            if (handles == null || handles[8] == 0) return;
            flashback$setHandles(handles);
            original.call(sourceID, gain0, gain1, gain2, gain3, cutoff0, cutoff1, cutoff2, cutoff3, directCutoff, directGain);
        }
    }

    @Unique
    private static int[] flashback$readHandles() {
        return new int[]{auxFXSlot0, auxFXSlot1, auxFXSlot2, auxFXSlot3, reverb0, reverb1, reverb2, reverb3,
            directFilter0, sendFilter0, sendFilter1, sendFilter2, sendFilter3, maxAuxSends};
    }

    @Unique
    private static void flashback$setHandles(int[] handles) {
        auxFXSlot0 = handles[0];
        auxFXSlot1 = handles[1];
        auxFXSlot2 = handles[2];
        auxFXSlot3 = handles[3];
        reverb0 = handles[4];
        reverb1 = handles[5];
        reverb2 = handles[6];
        reverb3 = handles[7];
        directFilter0 = handles[8];
        sendFilter0 = handles[9];
        sendFilter1 = handles[10];
        sendFilter2 = handles[11];
        sendFilter3 = handles[12];
        maxAuxSends = handles[13];
    }
}
