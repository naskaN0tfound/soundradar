package io.github.naskan0tfound.soundradar.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class SpatialAndRulesTest {

    @Test
    public void bearingsAreClockwiseFromTheCameraHeading() {
        // Facing south (+Z): west (-X) is on the right.
        assertEquals(0f, Spatial.relativeBearing(0f, 0, 5), 0.001f);
        assertEquals(90f, Spatial.relativeBearing(0f, -5, 0), 0.001f);
        assertEquals(-90f, Spatial.relativeBearing(0f, 5, 0), 0.001f);
        assertEquals(180f, Spatial.relativeBearing(0f, 0, -5), 0.001f);
        // Facing west: the same western sound is now ahead.
        assertEquals(0f, Spatial.relativeBearing(90f, -5, 0), 0.001f);
        // Yaw is unbounded in the game.
        assertEquals(0f, Spatial.relativeBearing(720f + 90f, -5, 0), 0.001f);
    }

    @Test
    public void wrapKeepsAnglesInRange() {
        assertEquals(180f, Spatial.wrapDegrees(-180f), 0f);
        assertEquals(-179f, Spatial.wrapDegrees(181f), 0.001f);
        assertEquals(10f, Spatial.wrapDegrees(-350f), 0.001f);
    }

    @Test
    public void gainFollowsTheGameAttenuation() {
        assertEquals(1f, Spatial.gain(0, 1f, 16), 0.0001f);
        assertEquals(0.5f, Spatial.gain(8, 1f, 16), 0.0001f);
        assertEquals(0f, Spatial.gain(16, 1f, 16), 0f);
        assertEquals(0f, Spatial.gain(100, 1f, 16), 0f);
        // Volumes above 1 stretch the range but not the gain.
        assertEquals(0.5f, Spatial.gain(32, 4f, 16), 0.0001f);
        // Volumes below 1 lower the gain but not the range.
        assertEquals(0.075f, Spatial.gain(8, 0.15f, 16), 0.0001f);
        assertEquals(0f, Spatial.gain(1, 0f, 16), 0f);
        assertEquals(0f, Spatial.gain(1, -1f, 16), 0f);
        assertEquals(0f, Spatial.gain(1, Float.NaN, 16), 0f);
    }

    @Test
    public void verticalSideIgnoresTheCurrentFloor() {
        double feet = -1.62;
        assertEquals(0, Spatial.verticalSide(feet));
        assertEquals(0, Spatial.verticalSide(0));
        assertEquals(1, Spatial.verticalSide(feet + 4));
        assertEquals(-1, Spatial.verticalSide(feet - 2));
    }

    @Test
    public void volumeModes() {
        assertEquals(1f, VolumeMode.CATEGORIES.factor(0f, 0.3f), 0f);
        assertEquals(0f, VolumeMode.CATEGORIES.factor(1f, 0f), 0f);
        assertEquals(0.25f, VolumeMode.FOLLOW_ALL.factor(0.5f, 0.5f), 0f);
        assertEquals(1f, VolumeMode.IGNORE.factor(0f, 0f), 0f);
    }

    @Test
    public void overridesBeatTheClassifierAndUserBeatsPack() {
        SoundRules rules = new SoundRules();
        Map<String, String> pack = new LinkedHashMap<>();
        pack.put("mod:*", "environment");
        pack.put("mod:boss.*", "hostile");
        pack.put("mod:boss.laugh", "hidden");
        pack.put("block.chest.open", "door");
        rules.setPackOverrides(pack);

        assertEquals(SoundType.ENVIRONMENT, rules.classify("mod:wind", SoundSource.MASTER).type());
        assertEquals(SoundType.HOSTILE, rules.classify("mod:boss.roar", SoundSource.MASTER).type());
        assertNull(rules.classify("mod:boss.laugh", SoundSource.MASTER).type());
        assertEquals(SoundType.DOOR, rules.classify("minecraft:block.chest.open", SoundSource.BLOCKS).type());

        rules.setUserOverrides(Map.of("mod:boss.roar", "explosion"));
        assertEquals(SoundType.EXPLOSION, rules.classify("mod:boss.roar", SoundSource.MASTER).type());
    }

    @Test
    public void aMisspelledOverrideFallsBackToTheClassifier() {
        SoundRules rules = new SoundRules();
        rules.setUserOverrides(Map.of("minecraft:block.chest.open", "chset"));
        assertEquals(SoundType.CHEST, rules.classify("minecraft:block.chest.open", SoundSource.BLOCKS).type());
    }

    @Test
    public void resultsAreCachedAndTheCacheIsBounded() {
        SoundRules rules = new SoundRules();
        SoundRules.Result first = rules.classify("minecraft:block.chest.open", SoundSource.BLOCKS);
        assertSame(first, rules.classify("minecraft:block.chest.open", SoundSource.BLOCKS));
        for (int i = 0; i < SoundRules.CACHE_LIMIT * 2; i++) {
            rules.classify("server:dynamic." + i, SoundSource.MASTER);
        }
        assertTrue(rules.cacheSize() <= SoundRules.CACHE_LIMIT);
    }
}
