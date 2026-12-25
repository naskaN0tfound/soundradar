package io.github.naskan0tfound.soundradar.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.management.ManagementFactory;
import org.junit.Test;

public class RadarEngineTest {
    private final RadarConfig config = new RadarConfig();
    private final RadarEngine engine = new RadarEngine();
    private final RadarEngine.Listener listener = new RadarEngine.Listener().set(0, 1.62, 0, 0f);

    private boolean play(SoundType type, double x, double y, double z, double now) {
        return engine.submit(config, listener, type, false, x, y, z, 0.8f, false, null, now);
    }

    private int layout(double now) {
        engine.update(config, now);
        return engine.layout(config, listener, now);
    }

    @Test
    public void aSoundBecomesOneIndicatorInTheRightDirection() {
        assertTrue(play(SoundType.CHEST, -5, 0, 0, 0));
        assertEquals(1, layout(0.5));
        Placement placement = engine.placement(0);
        assertEquals(90f, placement.bearing, 0.01f);
        assertEquals(1f, placement.alpha, 0.001f);
        assertEquals(0, placement.vertical);
    }

    @Test
    public void turningTheCameraRotatesTheIndicator() {
        play(SoundType.CHEST, 0, 0, 5, 0);
        layout(0.5);
        assertEquals(0f, engine.placement(0).bearing, 0.01f);
        listener.yaw = 90f;
        layout(0.5);
        assertEquals(-90f, engine.placement(0).bearing, 0.01f);
    }

    @Test
    public void indicatorsFadeInThenOutThenDisappear() {
        play(SoundType.CHEST, 0, 0, 5, 0);
        layout(0.05);
        float early = engine.placement(0).alpha;
        assertTrue(early > 0f && early < 1f);
        layout(config.duration - 0.1);
        float late = engine.placement(0).alpha;
        assertTrue(late > 0f && late < 1f);
        assertEquals(0, layout(config.duration + 0.01));
        assertEquals(0, engine.activeCount());
    }

    @Test
    public void silentAndTooQuietSoundsAreRejected() {
        assertFalse(engine.submit(config, listener, SoundType.CHEST, false, 1, 0, 1, 0f, false, null, 0));
        config.sensitivity = 0.2f;
        assertFalse(engine.submit(config, listener, SoundType.CHEST, false, 1, 0, 1, 0.02f, false, null, 0));
        assertTrue(engine.submit(config, listener, SoundType.CHEST, false, 1, 0, 1, 1f, false, null, 0));
    }

    @Test
    public void disabledCategoriesAndOwnSoundsAreRejected() {
        config.setEnabled(SoundType.WATER, false);
        assertFalse(play(SoundType.WATER, 3, 0, 3, 0));
        assertFalse(engine.submit(config, listener, SoundType.FOOTSTEPS, false, 0, 0, 0, 0.5f, true, null, 0));
        config.showOwnSounds = true;
        assertTrue(engine.submit(config, listener, SoundType.FOOTSTEPS, false, 0, 0, 0, 0.5f, true, null, 0));
        layout(0.3);
        assertEquals(0, engine.placement(0).selfSlot);
        config.enabled = false;
        assertFalse(play(SoundType.CHEST, 3, 0, 3, 0));
    }

    @Test
    public void nearbySoundsOfOneKindMerge() {
        play(SoundType.FOOTSTEPS, -5, 0, 0, 0);
        play(SoundType.FOOTSTEPS, -5, 0, 0.8, 0.3);
        assertEquals(1, engine.activeCount());
        play(SoundType.FOOTSTEPS, 5, 0, 0, 0.4);
        play(SoundType.CHEST, -5, 0, 0, 0.4);
        assertEquals(3, engine.activeCount());
    }

    @Test
    public void aRepeatedSoundStaysAlive() {
        play(SoundType.FOOTSTEPS, -5, 0, 0, 0);
        play(SoundType.FOOTSTEPS, -5, 0, 0, 1.0);
        assertEquals(1, layout(config.duration + 0.5));
    }

    @Test
    public void soundsAboveAndBelowAreMarkedAndKeptApart() {
        play(SoundType.HOSTILE, -5, 8, 0, 0);
        play(SoundType.HOSTILE, -5, -6, 0, 0);
        assertEquals(2, layout(0.5));
        assertEquals(1, engine.placement(0).vertical * engine.placement(0).vertical);
        assertEquals(0, engine.placement(0).vertical + engine.placement(1).vertical);
        assertEquals(1, engine.placement(0).layer + engine.placement(1).layer);
    }

    @Test
    public void overlappingCategoriesAreStackedOutward() {
        play(SoundType.EXPLOSION, 0, 0, 5, 0);
        play(SoundType.CHEST, 0, 0, 5, 0);
        play(SoundType.WATER, 0, 0, 5, 0);
        play(SoundType.DOOR, 0, 0, 5, 0);
        assertEquals("only three layers are drawn", 3, layout(0.5));
        assertEquals(SoundType.EXPLOSION, engine.placement(0).indicator.type());
        for (int i = 0; i < 3; i++) {
            assertEquals(i, engine.placement(i).layer);
        }
    }

    @Test
    public void theVisibleCountIsCappedByPriority() {
        config.maxIndicators = 3;
        SoundType[] types = {SoundType.ENVIRONMENT, SoundType.WATER, SoundType.EXPLOSION, SoundType.HOSTILE,
                SoundType.PROJECTILE, SoundType.PASSIVE};
        for (int i = 0; i < types.length; i++) {
            double angle = i * Math.PI * 2 / types.length;
            play(types[i], Math.sin(angle) * 6, 0, Math.cos(angle) * 6, 0);
        }
        assertEquals(3, layout(0.5));
        assertEquals(SoundType.EXPLOSION, engine.placement(0).indicator.type());
        assertEquals(SoundType.HOSTILE, engine.placement(1).indicator.type());
        assertEquals(SoundType.PROJECTILE, engine.placement(2).indicator.type());
    }

    @Test
    public void thePoolNeverOverflows() {
        for (int i = 0; i < 2000; i++) {
            double angle = i * 0.7;
            play(SoundType.values()[i % SoundType.values().length], Math.sin(angle) * 8, (i % 3) * 6 - 6,
                    Math.cos(angle) * 8, i * 0.0005);
        }
        assertTrue(engine.activeCount() <= RadarEngine.CAPACITY);
        assertTrue(layout(1.0) <= config.maxIndicators + RadarEngine.MAX_SELF);
    }

    @Test
    public void aContinuingSoundLastsUntilItStopsReporting() {
        Object loop = new Object();
        double now = 0;
        while (now < 10) {
            engine.submit(config, listener, SoundType.VEHICLE, false, -4, 0, now, 0.6f, false, loop, now);
            engine.update(config, now);
            now += 0.05;
        }
        assertEquals(1, engine.activeCount());
        assertEquals(1, layout(now));
        assertEquals(0, layout(now + config.duration + 1));
    }

    @Test
    public void aContinuingSoundCanGetQuieter() {
        Object loop = new Object();
        engine.submit(config, listener, SoundType.VEHICLE, false, -4, 0, 0, 1f, false, loop, 0);
        // Reports arrive every tick, well inside the burst window.
        engine.submit(config, listener, SoundType.VEHICLE, false, -9, 0, 0, 0.05f, false, loop, 0.05);
        engine.update(config, 0.05);
        engine.update(config, 1.0);
        engine.layout(config, listener, 1.0);
        Indicator indicator = engine.placement(0).indicator;
        assertEquals(RadarEngine.intensity(0.05f), indicator.shownIntensity(), 0.01f);
        assertEquals(-9, indicator.shownX(), 0.05);
    }

    @Test
    public void aMovingSourceIsFollowedSmoothly() {
        Object loop = new Object();
        engine.submit(config, listener, SoundType.VEHICLE, false, -5, 0, 0, 0.6f, false, loop, 0);
        engine.update(config, 0);
        engine.submit(config, listener, SoundType.VEHICLE, false, 5, 0, 0, 0.6f, false, loop, 0.2);
        engine.update(config, 0.21);
        engine.layout(config, listener, 0.21);
        double shown = engine.placement(0).indicator.shownX();
        assertTrue("moving, not jumping: " + shown, shown > -5 && shown < 5);
        engine.update(config, 0.6);
        engine.layout(config, listener, 0.6);
        assertEquals(5, engine.placement(0).indicator.shownX(), 0.1);
    }

    @Test
    public void framesDoNotAllocate() {
        com.sun.management.ThreadMXBean bean =
                (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        for (int i = 0; i < 40; i++) {
            double angle = i;
            play(SoundType.values()[i % SoundType.values().length], Math.sin(angle) * 8, 0,
                    Math.cos(angle) * 8, 0);
        }
        for (int i = 0; i < 20_000; i++) {
            layout(0.5);
        }
        long thread = Thread.currentThread().getId();
        long before = bean.getThreadAllocatedBytes(thread);
        for (int i = 0; i < 10_000; i++) {
            listener.yaw = i;
            layout(0.5);
            play(SoundType.CHEST, 3, 0, 3, 0.5);
        }
        long allocated = bean.getThreadAllocatedBytes(thread) - before;
        assertTrue("allocated " + allocated + " bytes over 10000 frames", allocated < 100_000);
    }

    @Test
    public void intensityUsesADecibelScale() {
        assertEquals(1f, RadarEngine.intensity(1f), 0.0001f);
        assertEquals(0f, RadarEngine.intensity(0f), 0f);
        assertTrue("a nearby footstep is clearly visible", RadarEngine.intensity(0.15f) > 0.5f);
    }
}
