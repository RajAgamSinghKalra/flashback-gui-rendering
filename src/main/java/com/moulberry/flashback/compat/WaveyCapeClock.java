package com.moulberry.flashback.compat;

/** Time modulo the common period of WaveyCapes' air and underwater winds. */
public final class WaveyCapeClock {
    public static final long PERIOD_MILLIS = 3240L;

    private WaveyCapeClock() {}

    public static long replayMillis(int initialPhase, double replayTicks) {
        double millis = replayTicks * 50.0;
        if (!Double.isFinite(millis)) millis = 0.0;
        // Reduce milliseconds, not ticks: 64.8 is not exactly representable
        // and reducing ticks first can shift wind by a millisecond at boundaries.
        long elapsed = (long) Math.floor(millis % PERIOD_MILLIS);
        return Math.floorMod(initialPhase + elapsed, PERIOD_MILLIS);
    }
}
