package io.github.naskan0tfound.soundradar.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Classifies sounds, applying user and resource-pack overrides first, and caches the result.
 *
 * <p>Override keys are sound ids ({@code mypack:boss.roar}) or prefixes ending in {@code *}
 * ({@code mypack:boss.*}). Values are a category id, or {@code "hidden"}. User overrides win over
 * resource-pack ones; exact ids win over prefixes; longer prefixes win over shorter ones.
 */
public final class SoundRules {
    public static final String HIDDEN = "hidden";
    static final int CACHE_LIMIT = 4096;

    /** A {@code null} type means the sound is hidden. */
    public record Result(SoundType type, boolean threat) {
    }

    private static final Result IGNORED = new Result(null, false);

    private final Layer user = new Layer();
    private final Layer pack = new Layer();
    /**
     * Built-in rules, below user and pack ones. Rain splashes arrive about once per tick all around
     * the player and would drown out everything else, so they are hidden unless the player asks.
     */
    private final Layer defaults = new Layer();

    public SoundRules() {
        defaults.load(Map.of("minecraft:weather.rain", HIDDEN, "minecraft:weather.rain.above", HIDDEN));
    }

    private final Map<String, Result[]> cache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Result[]> eldest) {
            return size() > CACHE_LIMIT;
        }
    };

    public void setUserOverrides(Map<String, String> overrides) {
        user.load(overrides);
        cache.clear();
    }

    public void setPackOverrides(Map<String, String> overrides) {
        pack.load(overrides);
        cache.clear();
    }

    /**
     * @param id full sound id, {@code namespace:path}; used as the cache key so that repeated
     *           sounds cost one map lookup.
     */
    public Result classify(String id, SoundSource source) {
        Result[] bySource = cache.get(id);
        if (bySource == null) {
            bySource = new Result[SoundSource.values().length];
            cache.put(id, bySource);
        }
        Result result = bySource[source.ordinal()];
        if (result == null) {
            result = compute(id, source);
            bySource[source.ordinal()] = result;
        }
        return result;
    }

    int cacheSize() {
        return cache.size();
    }

    private Result compute(String id, SoundSource source) {
        String override = user.find(id);
        if (override == null) {
            override = pack.find(id);
        }
        if (override == null) {
            override = defaults.find(id);
        }
        int colon = id.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);
        String path = colon < 0 ? id : id.substring(colon + 1);

        SoundType type;
        if (override != null) {
            type = HIDDEN.equalsIgnoreCase(override) ? null : SoundType.byId(override);
            if (type == null && !HIDDEN.equalsIgnoreCase(override)) {
                type = SoundClassifier.classify(namespace, path, source);
            }
        } else {
            type = SoundClassifier.classify(namespace, path, source);
        }
        if (type == null) {
            return IGNORED;
        }
        return new Result(type, SoundClassifier.isThreat(type, source));
    }

    private static final class Layer {
        private final Map<String, String> exact = new LinkedHashMap<>();
        private final List<Map.Entry<String, String>> prefixes = new ArrayList<>();

        void load(Map<String, String> overrides) {
            exact.clear();
            prefixes.clear();
            if (overrides == null) {
                return;
            }
            for (Map.Entry<String, String> entry : overrides.entrySet()) {
                String key = entry.getKey();
                String value = entry.getValue();
                if (key == null || value == null || key.isBlank()) {
                    continue;
                }
                key = key.trim();
                if (key.indexOf(':') < 0 && !key.equals("*")) {
                    key = "minecraft:" + key;
                }
                if (key.endsWith("*")) {
                    prefixes.add(Map.entry(key.substring(0, key.length() - 1), value.trim()));
                } else {
                    exact.put(key, value.trim());
                }
            }
            prefixes.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
        }

        String find(String id) {
            String value = exact.get(id);
            if (value != null) {
                return value;
            }
            for (Map.Entry<String, String> prefix : prefixes) {
                if (id.startsWith(prefix.getKey())) {
                    return prefix.getValue();
                }
            }
            return null;
        }
    }
}
