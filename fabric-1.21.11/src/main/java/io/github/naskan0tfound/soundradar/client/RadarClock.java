package io.github.naskan0tfound.soundradar.client;

import net.minecraft.client.MinecraftClient;

/** Seconds of unpaused time, so that indicators freeze with the game. */
public final class RadarClock {
    private static final double MAX_STEP = 0.1;

    private static long last = System.nanoTime();
    private static double seconds;

    private RadarClock() {
    }

    /** Advances and returns the clock. Read at least once per tick by {@link SoundCapture}. */
    public static double now(MinecraftClient client) {
        long nanos = System.nanoTime();
        if (!client.isPaused()) {
            seconds += Math.min((nanos - last) / 1.0e9, MAX_STEP);
        }
        last = nanos;
        return seconds;
    }
}
