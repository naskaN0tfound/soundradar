package io.github.naskan0tfound.soundradar.core;

/**
 * Turns sound events into indicators and lays them out around the crosshair.
 *
 * <p>Everything is preallocated: submitting, updating and laying out create no garbage. Times are
 * in seconds on a clock the caller advances (and stops while the game is paused). Not thread-safe;
 * use it from the client thread only.
 */
public final class RadarEngine {
    public static final int CAPACITY = 64;
    public static final int MAX_SELF = 4;
    static final int MAX_LAYERS = 3;
    /** Same-category sounds closer together than this become one indicator. */
    static final float GROUP_DEGREES = 24f;
    /** How long a continuing sound keeps its indicator after the last report. */
    static final double SUSTAIN_SECONDS = 0.35;
    static final double FADE_IN_SECONDS = 0.10;
    static final double FADE_OUT_SECONDS = 0.45;
    static final double PULSE_SECONDS = 0.20;
    private static final double BURST_SECONDS = 0.10;
    private static final float DYNAMIC_RANGE_DB = 46f;

    /** The camera: eye position and yaw, mutated in place by the caller. */
    public static final class Listener {
        public double x;
        public double y;
        public double z;
        public float yaw;

        public Listener set(double x, double y, double z, float yaw) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            return this;
        }
    }

    private final Indicator[] pool = new Indicator[CAPACITY];
    private final Placement[] placements = new Placement[RadarConfig.MAX_INDICATORS + MAX_SELF];
    private final int[] order = new int[CAPACITY];
    private long sequence;
    private double lastUpdate = Double.NaN;

    public RadarEngine() {
        for (int i = 0; i < pool.length; i++) {
            pool[i] = new Indicator();
        }
        for (int i = 0; i < placements.length; i++) {
            placements[i] = new Placement();
        }
    }

    /**
     * Maps a playback gain to a 0..1 loudness on a decibel scale, which follows how loud a sound
     * seems far better than raw gain (vanilla footsteps play at a gain of only 0.15).
     */
    public static float intensity(float gain) {
        if (!(gain > 0f)) {
            return 0f;
        }
        float value = 1f + (float) (20.0 * Math.log10(gain)) / DYNAMIC_RANGE_DB;
        return Math.max(0f, Math.min(1f, value));
    }

    /** Quietest intensity shown at a given sensitivity setting. */
    public static float threshold(float sensitivity) {
        return (1f - sensitivity) * 0.8f;
    }

    /**
     * Reports a sound that is being played now.
     *
     * @param gain   audible gain from {@link Spatial#gain}, after volume sliders
     * @param self   the player made this sound themselves
     * @param source identity of a continuing sound, or {@code null} for a one-off
     * @return true if it is on the radar
     */
    public boolean submit(RadarConfig config, Listener listener, SoundType type, boolean threat,
            double x, double y, double z, float gain, boolean self, Object source, double now) {
        if (type == null || !config.enabled || !config.isEnabled(type)) {
            return false;
        }
        if (self && !config.showOwnSounds) {
            return false;
        }
        float intensity = intensity(gain);
        if (intensity <= 0f || intensity < threshold(config.sensitivity)) {
            return false;
        }

        Indicator match = find(listener, type, threat, x, y, z, self, source);
        if (match != null) {
            refresh(config, match, x, y, z, intensity, source, now);
            return true;
        }

        Indicator slot = freeSlot(now, type.weight() * (0.35f + intensity));
        if (slot == null) {
            return false;
        }
        slot.active = true;
        slot.type = type;
        slot.threat = threat;
        slot.self = self;
        slot.x = slot.shownX = x;
        slot.y = slot.shownY = y;
        slot.z = slot.shownZ = z;
        slot.intensity = slot.shownIntensity = intensity;
        slot.createdAt = slot.refreshedAt = slot.pulseAt = now;
        slot.expiresAt = now + config.duration;
        slot.source = source;
        slot.sequence = ++sequence;
        return true;
    }

    private Indicator find(Listener listener, SoundType type, boolean threat, double x, double y, double z,
            boolean self, Object source) {
        if (source != null) {
            for (Indicator each : pool) {
                if (each.active && each.source == source && each.type == type) {
                    return each;
                }
            }
        }
        int vertical = Spatial.verticalSide(y - listener.y);
        boolean centered = self || Spatial.isCentered(x - listener.x, z - listener.z);
        float bearing = Spatial.relativeBearing(listener.yaw, x - listener.x, z - listener.z);
        Indicator best = null;
        float bestDelta = GROUP_DEGREES;
        for (Indicator each : pool) {
            if (!each.active || each.type != type || each.threat != threat || each.self != self) {
                continue;
            }
            // Two continuing sounds keep their own cues; layout groups them if they overlap.
            if (source != null && each.source != null && each.source != source) {
                continue;
            }
            if (Spatial.verticalSide(each.y - listener.y) != vertical) {
                continue;
            }
            double dx = each.x - listener.x;
            double dz = each.z - listener.z;
            if (centered || Spatial.isCentered(dx, dz)) {
                if (centered && (self || Spatial.isCentered(dx, dz))) {
                    return each;
                }
                continue;
            }
            float delta = Math.abs(Spatial.wrapDegrees(
                    Spatial.relativeBearing(listener.yaw, dx, dz) - bearing));
            if (delta < bestDelta) {
                bestDelta = delta;
                best = each;
            }
        }
        return best;
    }

    private void refresh(RadarConfig config, Indicator indicator, double x, double y, double z,
            float intensity, Object source, double now) {
        // Restart the fade-in from the current opacity so a fading cue does not jump.
        float visible = fade(config, indicator, now);
        if (visible < 1f) {
            indicator.createdAt = now - visible * fadeIn(config);
        }
        boolean continuing = source != null && indicator.source == source;
        if (!continuing && indicator.source != null) {
            // A one-off merged into a continuing cue must not move or quieten it.
            indicator.intensity = Math.max(indicator.intensity, intensity);
        } else if (continuing || now - indicator.refreshedAt >= BURST_SECONDS
                || intensity >= indicator.intensity) {
            // Within one burst of one-offs the loudest wins; otherwise the latest report does.
            indicator.x = x;
            indicator.y = y;
            indicator.z = z;
            indicator.intensity = intensity;
        }
        indicator.expiresAt = Math.max(indicator.expiresAt,
                now + (continuing ? SUSTAIN_SECONDS : config.duration));
        if (!continuing) {
            if (now - indicator.pulseAt > PULSE_SECONDS) {
                indicator.pulseAt = now;
            }
            if (indicator.source == null) {
                indicator.source = source;
            }
        }
        indicator.refreshedAt = now;
    }

    private Indicator freeSlot(double now, float priority) {
        Indicator weakest = null;
        for (Indicator each : pool) {
            if (!each.active || now >= each.expiresAt) {
                each.release();
                return each;
            }
            if (weakest == null || each.priority() < weakest.priority()) {
                weakest = each;
            }
        }
        if (weakest != null && weakest.priority() < priority) {
            weakest.release();
            return weakest;
        }
        return null;
    }

    /** Expires old indicators and eases positions and loudness toward their latest values. */
    public void update(RadarConfig config, double now) {
        double dt = Double.isNaN(lastUpdate) ? 0 : Math.max(0, now - lastUpdate);
        lastUpdate = now;
        double k = 1.0 - Math.exp(-dt * 14.0 * config.animationSpeed);
        for (Indicator each : pool) {
            if (!each.active) {
                continue;
            }
            if (now >= each.expiresAt || !config.isEnabled(each.type) || each.self && !config.showOwnSounds) {
                each.release();
                continue;
            }
            each.shownX += (each.x - each.shownX) * k;
            each.shownY += (each.y - each.shownY) * k;
            each.shownZ += (each.z - each.shownZ) * k;
            each.shownIntensity += (float) ((each.intensity - each.shownIntensity) * k);
        }
    }

    /**
     * Decides what to draw this frame. Read the result with {@link #placement(int)}.
     *
     * @return number of placements
     */
    public int layout(RadarConfig config, Listener listener, double now) {
        int candidates = sortByPriority();
        int count = 0;
        int directional = 0;
        int selfCount = 0;
        for (int i = 0; i < candidates && count < placements.length; i++) {
            Indicator each = pool[order[i]];
            float alpha = fade(config, each, now);
            if (alpha <= 0.004f) {
                continue;
            }
            double dx = each.shownX - listener.x;
            double dz = each.shownZ - listener.z;
            int vertical = config.showVertical ? Spatial.verticalSide(each.shownY - listener.y) : 0;
            boolean centered = each.self || Spatial.isCentered(dx, dz);
            float bearing = centered ? 0f : Spatial.relativeBearing(listener.yaw, dx, dz);
            int layer = 0;
            int selfSlot = -1;
            if (centered) {
                if (selfCount >= MAX_SELF || hasSelf(count, each.type, vertical)) {
                    continue;
                }
                selfSlot = selfCount++;
            } else {
                if (directional >= config.maxIndicators || isGrouped(count, each.type, vertical, bearing)) {
                    continue;
                }
                layer = freeLayer(config, count, bearing);
                if (layer < 0) {
                    continue;
                }
                directional++;
            }
            Placement placement = placements[count++];
            placement.indicator = each;
            placement.bearing = bearing;
            placement.layer = layer;
            placement.selfSlot = selfSlot;
            placement.alpha = alpha;
            placement.vertical = vertical;
            double age = (now - each.pulseAt) * config.animationSpeed;
            placement.pulse = age >= 0 && age < PULSE_SECONDS
                    ? (float) Math.sin(Math.PI * age / PULSE_SECONDS)
                    : 0f;
        }
        return count;
    }

    public Placement placement(int index) {
        return placements[index];
    }

    public int activeCount() {
        int count = 0;
        for (Indicator each : pool) {
            if (each.active) {
                count++;
            }
        }
        return count;
    }

    public void clear() {
        for (Indicator each : pool) {
            each.release();
        }
        for (Placement each : placements) {
            each.indicator = null;
        }
        lastUpdate = Double.NaN;
    }

    /** Insertion sort over at most {@link #CAPACITY} entries; newest wins a tie. */
    private int sortByPriority() {
        int size = 0;
        for (int i = 0; i < pool.length; i++) {
            if (!pool[i].active) {
                continue;
            }
            int j = size++;
            while (j > 0 && ranksAbove(pool[i], pool[order[j - 1]])) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = i;
        }
        return size;
    }

    private static boolean ranksAbove(Indicator a, Indicator b) {
        float pa = a.priority();
        float pb = b.priority();
        return pa > pb || pa == pb && a.sequence > b.sequence;
    }

    private boolean hasSelf(int count, SoundType type, int vertical) {
        for (int i = 0; i < count; i++) {
            Placement each = placements[i];
            if (each.selfSlot >= 0 && each.indicator.type == type && each.vertical == vertical) {
                return true;
            }
        }
        return false;
    }

    private boolean isGrouped(int count, SoundType type, int vertical, float bearing) {
        for (int i = 0; i < count; i++) {
            Placement each = placements[i];
            if (each.selfSlot < 0 && each.indicator.type == type && each.vertical == vertical
                    && Math.abs(Spatial.wrapDegrees(each.bearing - bearing)) < GROUP_DEGREES) {
                return true;
            }
        }
        return false;
    }

    /** First layer where an icon at this bearing would not overlap one already placed. */
    private int freeLayer(RadarConfig config, int count, float bearing) {
        for (int layer = 0; layer < MAX_LAYERS; layer++) {
            float separation = minSeparation(config, layer);
            boolean free = true;
            for (int i = 0; i < count && free; i++) {
                Placement each = placements[i];
                if (each.selfSlot < 0 && each.layer == layer
                        && Math.abs(Spatial.wrapDegrees(each.bearing - bearing)) < separation) {
                    free = false;
                }
            }
            if (free) {
                return layer;
            }
        }
        return -1;
    }

    static float minSeparation(RadarConfig config, int layer) {
        double distance = config.radius + layer * layerStep(config);
        double half = config.iconSize * 0.55 + 0.5;
        return (float) Math.toDegrees(2.0 * Math.atan(half / distance));
    }

    /** Radial distance between stacked layers, in GUI pixels. */
    public static float layerStep(RadarConfig config) {
        return config.iconSize + 5f;
    }

    private static double fadeIn(RadarConfig config) {
        return FADE_IN_SECONDS / config.animationSpeed;
    }

    static float fade(RadarConfig config, Indicator indicator, double now) {
        double in = (now - indicator.createdAt) / fadeIn(config);
        double outLength = Math.min(FADE_OUT_SECONDS / config.animationSpeed, config.duration * 0.6);
        double out = (indicator.expiresAt - now) / outLength;
        double value = Math.min(in, out);
        return (float) Math.max(0.0, Math.min(1.0, value));
    }
}
