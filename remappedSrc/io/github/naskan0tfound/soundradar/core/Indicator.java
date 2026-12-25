package io.github.naskan0tfound.soundradar.core;

/** One on-screen cue. Instances are pooled by {@link RadarEngine} and reused. */
public final class Indicator {
    boolean active;
    SoundType type;
    boolean threat;
    /** Own sounds have no direction and are drawn under the crosshair. */
    boolean self;
    /** Latest reported position, and the smoothed one that is drawn. */
    double x;
    double y;
    double z;
    double shownX;
    double shownY;
    double shownZ;
    float intensity;
    float shownIntensity;
    double createdAt;
    double refreshedAt;
    double pulseAt;
    double expiresAt;
    /** Identity of a still-playing sound that keeps this cue alive, or null. */
    Object source;
    long sequence;

    public SoundType type() {
        return type;
    }

    public boolean threat() {
        return threat;
    }

    public boolean self() {
        return self;
    }

    public double shownX() {
        return shownX;
    }

    public double shownY() {
        return shownY;
    }

    public double shownZ() {
        return shownZ;
    }

    /** Loudness from 0 (barely audible) to 1. */
    public float shownIntensity() {
        return shownIntensity;
    }

    float priority() {
        return type.weight() * (0.35f + intensity);
    }

    void release() {
        active = false;
        source = null;
        type = null;
    }
}
