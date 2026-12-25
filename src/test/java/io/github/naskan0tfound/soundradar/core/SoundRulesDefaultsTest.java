package io.github.naskan0tfound.soundradar.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Map;
import org.junit.Test;

public class SoundRulesDefaultsTest {
    @Test
    public void rainSplashesAreHiddenByDefault() {
        SoundRules rules = new SoundRules();
        assertNull(rules.classify("minecraft:weather.rain", SoundSource.WEATHER).type());
        assertNull(rules.classify("minecraft:weather.rain.above", SoundSource.WEATHER).type());
    }

    @Test
    public void thunderIsStillShown() {
        SoundRules rules = new SoundRules();
        assertEquals(SoundType.ENVIRONMENT, rules.classify("minecraft:entity.lightning_bolt.thunder",
                SoundSource.WEATHER).type());
    }

    @Test
    public void thePlayerCanBringRainBack() {
        SoundRules rules = new SoundRules();
        rules.setUserOverrides(Map.of("minecraft:weather.rain", "environment"));
        assertEquals(SoundType.ENVIRONMENT, rules.classify("minecraft:weather.rain", SoundSource.WEATHER).type());
        // The other rain sound is unaffected.
        assertNull(rules.classify("minecraft:weather.rain.above", SoundSource.WEATHER).type());
    }

    @Test
    public void aResourcePackCanAlsoOverrideTheDefault() {
        SoundRules rules = new SoundRules();
        rules.setPackOverrides(Map.of("minecraft:weather.rain.above", "environment"));
        assertEquals(SoundType.ENVIRONMENT,
                rules.classify("minecraft:weather.rain.above", SoundSource.WEATHER).type());
    }
}
