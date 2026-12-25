package io.github.naskan0tfound.soundradar.core;

/**
 * Mirror of Minecraft's {@code SoundCategory}, kept free of game classes so that the
 * classifier can be unit-tested. The constant names must match the game's.
 */
public enum SoundSource {
    MASTER,
    MUSIC,
    RECORDS,
    WEATHER,
    BLOCKS,
    HOSTILE,
    NEUTRAL,
    PLAYERS,
    AMBIENT,
    VOICE,
    UI;

    /** Looks a source up by enum name, falling back to {@link #MASTER} for unknown ones. */
    public static SoundSource byName(String name) {
        for (SoundSource source : values()) {
            if (source.name().equals(name)) {
                return source;
            }
        }
        return MASTER;
    }
}
