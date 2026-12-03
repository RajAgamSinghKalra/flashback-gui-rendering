package com.moulberry.flashback.sound;

import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.EXTThreadLocalContext;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SoundPhysicsContexts {
    public static final Map<Long, int[]> effects = new LinkedHashMap<>();

    private SoundPhysicsContexts() {}

    public static long current() {
        if (ALC.getCapabilities().ALC_EXT_thread_local_context) {
            long thread = EXTThreadLocalContext.alcGetThreadContext();
            if (thread != 0L) return thread;
        }
        return ALC10.alcGetCurrentContext();
    }

    public static void forget(long context) {
        synchronized (effects) {
            effects.remove(context);
        }
    }
}
