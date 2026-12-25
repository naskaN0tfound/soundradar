package io.github.naskan0tfound.soundradar.core;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * All user settings. Field names are the JSON keys. Call {@link #refresh()} after changing
 * {@code categories}, {@code colorPreset} or {@code customColors} directly.
 */
public final class RadarConfig {
    public static final float MIN_RADIUS = 24f;
    public static final float MAX_RADIUS = 180f;
    public static final float MIN_ICON = 8f;
    public static final float MAX_ICON = 32f;
    public static final int MAX_OFFSET = 1000;
    public static final float MIN_OPACITY = 0.1f;
    public static final float MIN_SPEED = 0.25f;
    public static final float MAX_SPEED = 3f;
    public static final float MIN_DURATION = 0.3f;
    public static final float MAX_DURATION = 8f;
    public static final int MAX_INDICATORS = 24;

    public int version = 1;
    public boolean enabled = true;
    public float radius = 58f;
    public float iconSize = 14f;
    public int offsetX = 0;
    public int offsetY = 0;
    public float opacity = 0.9f;
    public float animationSpeed = 1f;
    public float duration = 1.5f;
    public float sensitivity = 1f;
    public int maxIndicators = 10;
    public boolean showRing = true;
    public boolean showVertical = true;
    public boolean showOwnSounds = false;
    public VolumeMode volumeMode = VolumeMode.CATEGORIES;
    public ColorPreset colorPreset = ColorPreset.FORTNITE;
    /** Category id to {@code #RRGGBB}; used by the CUSTOM preset. */
    public Map<String, String> customColors = new LinkedHashMap<>();
    /** Category id to on/off. Missing means on. */
    public Map<String, Boolean> categories = new LinkedHashMap<>();
    /** Sound id or prefix ({@code mod:boss.*}) to category id or {@code hidden}. */
    public Map<String, String> soundOverrides = new LinkedHashMap<>();

    // Resolved once so that rendering never parses strings or boxes values.
    private final transient boolean[] enabledByType = new boolean[SoundType.values().length];
    private final transient int[] rgbByType = new int[SoundType.values().length];

    public RadarConfig() {
        refresh();
    }

    public boolean isEnabled(SoundType type) {
        return enabledByType[type.ordinal()];
    }

    public void setEnabled(SoundType type, boolean on) {
        categories.put(type.id(), on);
        enabledByType[type.ordinal()] = on;
    }

    /** RGB (no alpha) for a category under the current preset. */
    public int rgb(SoundType type) {
        return rgbByType[type.ordinal()];
    }

    /** Switches to the custom preset (seeded with the visible colors) and sets one color. */
    public void setCustomColor(SoundType type, int rgb) {
        if (colorPreset != ColorPreset.CUSTOM) {
            for (SoundType each : SoundType.values()) {
                customColors.put(each.id(), formatRgb(rgb(each)));
            }
            colorPreset = ColorPreset.CUSTOM;
        }
        customColors.put(type.id(), formatRgb(rgb));
        refresh();
    }

    public void setPreset(ColorPreset preset) {
        colorPreset = preset;
        refresh();
    }

    public void refresh() {
        for (SoundType type : SoundType.values()) {
            Boolean on = categories == null ? null : categories.get(type.id());
            enabledByType[type.ordinal()] = on == null || on;
            int rgb = colorPreset == null ? ColorPreset.FORTNITE.rgb(type) : colorPreset.rgb(type);
            if (colorPreset == ColorPreset.CUSTOM && customColors != null) {
                int custom = parseRgb(customColors.get(type.id()));
                if (custom >= 0) {
                    rgb = custom;
                }
            }
            rgbByType[type.ordinal()] = rgb;
        }
    }

    /** Repairs anything a hand-edited file could have broken. */
    public RadarConfig sanitize() {
        radius = clamp(radius, MIN_RADIUS, MAX_RADIUS, 58f);
        iconSize = clamp(iconSize, MIN_ICON, MAX_ICON, 14f);
        offsetX = Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, offsetX));
        offsetY = Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, offsetY));
        opacity = clamp(opacity, MIN_OPACITY, 1f, 0.9f);
        animationSpeed = clamp(animationSpeed, MIN_SPEED, MAX_SPEED, 1f);
        duration = clamp(duration, MIN_DURATION, MAX_DURATION, 1.5f);
        sensitivity = clamp(sensitivity, 0f, 1f, 1f);
        maxIndicators = Math.max(1, Math.min(MAX_INDICATORS, maxIndicators));
        if (volumeMode == null) {
            volumeMode = VolumeMode.CATEGORIES;
        }
        if (colorPreset == null) {
            colorPreset = ColorPreset.FORTNITE;
        }
        if (customColors == null) {
            customColors = new LinkedHashMap<>();
        }
        if (categories == null) {
            categories = new LinkedHashMap<>();
        }
        if (soundOverrides == null) {
            soundOverrides = new LinkedHashMap<>();
        }
        customColors.values().removeIf(value -> parseRgb(value) < 0);
        categories.values().removeIf(value -> value == null);
        soundOverrides.values().removeIf(value -> value == null);
        refresh();
        return this;
    }

    /** Restores every setting except the hand-written sound overrides. */
    public void resetToDefaults() {
        RadarConfig fresh = new RadarConfig();
        fresh.soundOverrides = soundOverrides;
        copyFrom(fresh);
    }

    public void copyFrom(RadarConfig other) {
        version = other.version;
        enabled = other.enabled;
        radius = other.radius;
        iconSize = other.iconSize;
        offsetX = other.offsetX;
        offsetY = other.offsetY;
        opacity = other.opacity;
        animationSpeed = other.animationSpeed;
        duration = other.duration;
        sensitivity = other.sensitivity;
        maxIndicators = other.maxIndicators;
        showRing = other.showRing;
        showVertical = other.showVertical;
        showOwnSounds = other.showOwnSounds;
        volumeMode = other.volumeMode;
        colorPreset = other.colorPreset;
        customColors = new LinkedHashMap<>(other.customColors);
        categories = new LinkedHashMap<>(other.categories);
        soundOverrides = new LinkedHashMap<>(other.soundOverrides);
        refresh();
    }

    /** Parses {@code #RRGGBB} or {@code RRGGBB}; returns -1 if it is neither. */
    public static int parseRgb(String text) {
        if (text == null) {
            return -1;
        }
        String hex = text.startsWith("#") ? text.substring(1) : text;
        if (hex.length() != 6) {
            return -1;
        }
        int value = 0;
        for (int i = 0; i < 6; i++) {
            int digit = Character.digit(hex.charAt(i), 16);
            if (digit < 0) {
                return -1;
            }
            value = value << 4 | digit;
        }
        return value;
    }

    public static String formatRgb(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    private static float clamp(float value, float min, float max, float fallback) {
        if (Float.isNaN(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }
}
