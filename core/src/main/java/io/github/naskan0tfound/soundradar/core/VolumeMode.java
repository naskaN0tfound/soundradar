package io.github.naskan0tfound.soundradar.core;

/** How the game's volume sliders affect the radar. */
public enum VolumeMode {
    /**
     * A category slider at 0 hides that category; the master slider is ignored, so muting the
     * game does not blank the radar.
     */
    CATEGORIES,
    /** Master and category sliders both scale intensity and can hide sounds. */
    FOLLOW_ALL,
    /** Behave as if every slider were at 100%. */
    IGNORE;

    /**
     * @param master   master slider, 0 to 1
     * @param category slider of the sound's category, 0 to 1 (1 for the master category)
     * @return factor to apply to the sound's gain
     */
    public float factor(float master, float category) {
        return switch (this) {
            case CATEGORIES -> category > 0.0f ? 1.0f : 0.0f;
            case FOLLOW_ALL -> Math.max(0.0f, master) * Math.max(0.0f, category);
            case IGNORE -> 1.0f;
        };
    }
}
