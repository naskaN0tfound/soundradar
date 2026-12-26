package io.github.naskan0tfound.soundradar.client.screen;

import io.github.naskan0tfound.soundradar.client.hud.RadarRenderer;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import io.github.naskan0tfound.soundradar.core.SoundType;
import io.github.naskan0tfound.soundradar.core.Spatial;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;

/**
 * A radar fed with a looping script of made-up sounds, for the settings screens. It runs the real
 * engine and renderer, so every setting shows exactly what it will do in the game. It has its own
 * clock, because the game clock stops while a menu pauses the world.
 */
final class PreviewRadar {
    /** One sound of the script: where it is relative to a listener facing forward, and what it is. */
    private record Step(SoundType type, float bearing, float distance, float height, boolean threat,
            boolean continuing) {
    }

    private static final Step[] SCRIPT = {
            new Step(SoundType.FOOTSTEPS, 40f, 7f, 0f, false, false),
            new Step(SoundType.HOSTILE, -120f, 10f, 0f, true, false),
            new Step(SoundType.CHEST, 150f, 4f, 0f, false, false),
            new Step(SoundType.EXPLOSION, -35f, 12f, 0f, false, false),
            new Step(SoundType.BLOCK_BREAK, 95f, 6f, -7f, false, false),
            new Step(SoundType.PROJECTILE, 10f, 9f, 0f, true, false),
            new Step(SoundType.DOOR, -80f, 5f, 0f, false, false),
            new Step(SoundType.VEHICLE, 175f, 12f, 0f, false, true),
            new Step(SoundType.PASSIVE, 65f, 8f, 0f, false, false),
            new Step(SoundType.WATER, -160f, 6f, 0f, false, false),
            new Step(SoundType.COMBAT, -15f, 5f, 7f, true, false),
            new Step(SoundType.PICKUP, 125f, 3f, 0f, false, false),
            new Step(SoundType.ELYTRA, -60f, 14f, 8f, false, false),
            new Step(SoundType.CONSUME, 20f, 4f, 0f, false, false),
            new Step(SoundType.MECHANISM, -105f, 7f, 0f, false, false),
            new Step(SoundType.LAVA_FIRE, 85f, 6f, 0f, false, false),
            new Step(SoundType.PLAYER, -45f, 8f, 0f, false, false),
            new Step(SoundType.BLOCK_PLACE, 140f, 5f, 0f, false, false),
            new Step(SoundType.ENVIRONMENT, -140f, 14f, 0f, false, false),
            new Step(SoundType.MUSIC, 55f, 12f, 0f, false, false),
            new Step(SoundType.OTHER, 0f, 10f, 0f, false, false),
    };

    private static final double STEP_SECONDS = 0.45;
    private static final float TURN_DEGREES_PER_SECOND = 9f;
    private static final Object[] SOURCES = new Object[SCRIPT.length];

    static {
        for (int i = 0; i < SOURCES.length; i++) {
            SOURCES[i] = new Object();
        }
    }

    private final RadarEngine engine = new RadarEngine();
    private final RadarRenderer renderer = new RadarRenderer();
    private final RadarEngine.Listener listener = new RadarEngine.Listener();
    /** The settings being previewed; only set while drawing. */
    private RadarConfig shown;
    private final long startNanos = System.nanoTime();
    private double nextStep = 0.0;
    private int index;
    private boolean turning = true;

    /** Whether the imaginary listener slowly turns, which shows how arcs follow the camera. */
    void setTurning(boolean turning) {
        this.turning = turning;
    }

    private double now() {
        return (System.nanoTime() - startNanos) / 1.0e9;
    }

    /**
     * Largest distance from the center that anything of this radar can reach, in GUI pixels.
     */
    static float extent(RadarConfig config) {
        return config.radius + config.iconSize + 3f * RadarEngine.layerStep(config) + 8f;
    }

    /**
     * Draws the radar around a point, scaled down if it would not otherwise fit in {@code room}
     * pixels from the center.
     */
    void draw(GuiGraphicsExtractor context, RadarConfig live, float centerX, float centerY, float room) {
        // The real settings, with the radar forced on so that the preview works while it is off.
        // They are borrowed for the length of one draw call, which avoids copying them every frame.
        boolean wasEnabled = live.enabled;
        int wasMaxIndicators = live.maxIndicators;
        live.enabled = true;
        live.maxIndicators = Math.max(wasMaxIndicators, 6);
        shown = live;
        try {
            drawShown(context, centerX, centerY, room);
        } finally {
            live.enabled = wasEnabled;
            live.maxIndicators = wasMaxIndicators;
            shown = null;
        }
    }

    private void drawShown(GuiGraphicsExtractor context, float centerX, float centerY, float room) {
        double now = now();
        listener.set(0.0, 0.0, 0.0, turning ? (float) (now * TURN_DEGREES_PER_SECOND) : 0f);
        if (nextStep - now > STEP_SECONDS * 3 || now - nextStep > 1.0) {
            nextStep = now;
        }
        while (now >= nextStep) {
            emit(SCRIPT[index], SOURCES[index], now);
            index = (index + 1) % SCRIPT.length;
            nextStep += STEP_SECONDS;
        }

        float scale = Math.min(1f, room / extent(shown));
        Matrix3x2fStack matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(centerX, centerY);
        matrices.scale(scale, scale);
        renderer.draw(context, shown, engine, listener, now, 0f, 0f);
        matrices.popMatrix();
    }

    private void emit(Step step, Object source, double now) {
        double radians = Math.toRadians(step.bearing + listener.yaw);
        // Minecraft yaw 0 faces +Z and positive bearings are to the right, which is -X.
        double dx = -Math.sin(radians) * step.distance;
        double dz = Math.cos(radians) * step.distance;
        float gain = Spatial.gain(step.distance, 1f, 16);
        engine.submit(shown, listener, step.type, step.threat, dx, step.height, dz, gain, false,
                step.continuing ? source : null, now);
    }
}
