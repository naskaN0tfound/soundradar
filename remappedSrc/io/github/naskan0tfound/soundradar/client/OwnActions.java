package io.github.naskan0tfound.soundradar.client;

/**
 * Marks the stretch of code in which the local player is acting (mining, placing, stepping).
 * The game predicts those sounds on the client, so anything played inside is the player's own.
 * Client thread only.
 */
public final class OwnActions {
    private static int depth;

    private OwnActions() {
    }

    public static void begin() {
        depth++;
    }

    public static void end() {
        if (depth > 0) {
            depth--;
        }
    }

    public static boolean active() {
        return depth > 0;
    }

    /** Called every tick in case an exception skipped an {@link #end()}. */
    static void reset() {
        depth = 0;
    }
}
