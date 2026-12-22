package io.github.naskan0tfound.soundradar.core;

/** Where and how strongly to draw one indicator this frame. Reused between frames. */
public final class Placement {
    public Indicator indicator;
    /** Degrees clockwise from screen-up. Unused for own sounds. */
    public float bearing;
    /** 0 is the radar circle; higher layers sit further out to avoid overlap. */
    public int layer;
    /** Position in the row under the crosshair for own sounds, or -1. */
    public int selfSlot;
    public float alpha;
    /** 0 to 1, for the short "bump" when a sound repeats. */
    public float pulse;
    /** 1 above, -1 below, 0 level. */
    public int vertical;
}
