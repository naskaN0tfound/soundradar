package io.github.naskan0tfound.soundradar.core;

/** Direction and loudness math, matching how the game itself positions and attenuates sound. */
public final class Spatial {
    /** Horizontal distance (blocks) below which a sound has no meaningful direction. */
    public static final double CENTER_RADIUS = 0.75;
    /** Height difference (blocks) from the middle of the body that counts as above or below. */
    public static final double VERTICAL_THRESHOLD = 2.0;
    /** Offset from the eyes down to the middle of a standing player's body. */
    public static final double BODY_OFFSET = 0.72;

    private Spatial() {
    }

    /**
     * Screen-relative bearing of a sound.
     *
     * @param cameraYaw Minecraft yaw in degrees (0 = south/+Z, 90 = west/-X)
     * @param dx        sound x minus listener x
     * @param dz        sound z minus listener z
     * @return degrees in (-180, 180]; 0 is straight ahead and positive is to the right
     */
    public static float relativeBearing(float cameraYaw, double dx, double dz) {
        double target = Math.toDegrees(Math.atan2(-dx, dz));
        return wrapDegrees((float) (target - cameraYaw));
    }

    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped > 180.0f) {
            wrapped -= 360.0f;
        } else if (wrapped <= -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    /**
     * The gain the game would play a positional sound at, ignoring the volume sliders.
     *
     * <p>Mirrors the game's linear distance model: the audible range is the sound's attenuation
     * distance, stretched by volumes above 1, and gain falls linearly to zero at that range.
     *
     * @return 0 when the sound cannot be heard, up to 1 at the source
     */
    public static float gain(double distance, float volume, int attenuationDistance) {
        if (!(volume > 0.0f) || attenuationDistance <= 0 || Double.isNaN(distance)) {
            return 0.0f;
        }
        double range = Math.max(volume, 1.0f) * (double) attenuationDistance;
        if (distance >= range) {
            return 0.0f;
        }
        return (float) (Math.min(volume, 1.0f) * (1.0 - distance / range));
    }

    /**
     * @param dy sound height minus the listener's eye height
     * @return 1 if clearly above, -1 if clearly below, otherwise 0
     */
    public static int verticalSide(double dy) {
        double fromBody = dy + BODY_OFFSET;
        if (fromBody > VERTICAL_THRESHOLD) {
            return 1;
        }
        if (fromBody < -VERTICAL_THRESHOLD) {
            return -1;
        }
        return 0;
    }

    public static boolean isCentered(double dx, double dz) {
        return dx * dx + dz * dz < CENTER_RADIUS * CENTER_RADIUS;
    }
}
