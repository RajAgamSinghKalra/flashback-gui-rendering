package com.moulberry.flashback.mixin.audio;

import net.minecraft.client.sounds.SoundEngineExecutor;
import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Queue;

@Mixin(BlockableEventLoop.class)
abstract class MixinSoundExecutorDequeue<R extends Runnable> {
    @Shadow @Final private Queue<R> pendingRunnables;
    @Shadow protected abstract void doRunTask(R task);

    @Inject(method = "pollTask", at = @At(value = "INVOKE", target = "Ljava/util/Queue;remove()Ljava/lang/Object;"),
        cancellable = true)
    private void flashback$pollDuringSoundDeviceShutdown(CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof SoundEngineExecutor)) return;
        // Export switches OpenAL devices. Shutdown can clear the queue between peek and remove.
        R task = this.pendingRunnables.poll();
        if (task != null) this.doRunTask(task);
        cir.setReturnValue(task != null);
    }
}
