package io.github.naskan0tfound.soundradar.core;

import java.util.Locale;

/**
 * A visual sound category. Each one has its own icon, color, and on/off toggle.
 *
 * <p>{@code weight} ranks categories when more sounds are active than the radar can show:
 * danger first, scenery last.
 */
public enum SoundType {
    FOOTSTEPS(0.90f),
    HOSTILE(0.95f),
    PASSIVE(0.45f),
    PLAYER(0.60f),
    COMBAT(0.80f),
    PROJECTILE(0.92f),
    EXPLOSION(1.00f),
    BLOCK_BREAK(0.65f),
    BLOCK_PLACE(0.55f),
    CHEST(0.85f),
    DOOR(0.75f),
    MECHANISM(0.50f),
    WATER(0.30f),
    LAVA_FIRE(0.40f),
    VEHICLE(0.70f),
    ELYTRA(0.82f),
    PICKUP(0.35f),
    CONSUME(0.58f),
    MUSIC(0.25f),
    ENVIRONMENT(0.20f),
    OTHER(0.42f);

    private static final SoundType[] VALUES = values();

    private final float weight;
    private final String id;

    SoundType(float weight) {
        this.weight = weight;
        this.id = name().toLowerCase(Locale.ROOT);
    }

    /** Lower-case identifier used in config files, translation keys and icon file names. */
    public String id() {
        return id;
    }

    public float weight() {
        return weight;
    }

    /** Returns the type with this id (case-insensitive), or {@code null}. */
    public static SoundType byId(String id) {
        if (id == null) {
            return null;
        }
        for (SoundType type : VALUES) {
            if (type.id.equalsIgnoreCase(id.trim())) {
                return type;
            }
        }
        return null;
    }
}
