package io.github.naskan0tfound.soundradar.client.hud;

import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.core.Indicator;
import io.github.naskan0tfound.soundradar.core.Placement;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import io.github.naskan0tfound.soundradar.core.SoundType;
import io.github.naskan0tfound.soundradar.mixin.DrawContextAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

/**
 * Draws an engine's indicators around a point. Use one renderer per place on screen: the HUD and a
 * settings preview can both be drawn in one frame and must not share pooled geometry.
 */
public final class RadarRenderer {
    private static final int TEXTURE = 48;
    private static final Identifier[] ICONS = new Identifier[SoundType.values().length];
    private static final Identifier CHEVRON_UP = SoundRadarClient.id("textures/icon/chevron_up.png");
    private static final Identifier CHEVRON_DOWN = SoundRadarClient.id("textures/icon/chevron_down.png");

    static {
        for (SoundType type : SoundType.values()) {
            ICONS[type.ordinal()] = icon(type);
        }
    }

    private final ArcElement[] arcs = new ArcElement[RadarConfig.MAX_INDICATORS + 2];
    private int usedArcs;

    public RadarRenderer() {
        for (int i = 0; i < arcs.length; i++) {
            arcs[i] = new ArcElement();
        }
    }

    public static Identifier icon(SoundType type) {
        return SoundRadarClient.id("textures/icon/" + type.id() + ".png");
    }

    /** Draws an icon centered on a point with sub-pixel precision. */
    public static void drawIcon(GuiGraphicsExtractor context, Identifier texture, float x, float y, float size, int argb) {
        Matrix3x2fStack matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(size / TEXTURE, size / TEXTURE);
        context.blit(RenderPipelines.GUI_TEXTURED, texture, -TEXTURE / 2, -TEXTURE / 2, 0f, 0f, TEXTURE,
                TEXTURE, TEXTURE, TEXTURE, argb);
        matrices.popMatrix();
    }

    public void draw(GuiGraphicsExtractor context, RadarConfig config, RadarEngine engine, RadarEngine.Listener listener,
            double now, float centerX, float centerY) {
        engine.update(config, now);
        int count = engine.layout(config, listener, now);
        if (count == 0) {
            return;
        }
        usedArcs = 0;

        if (config.showRing) {
            float strongest = 0f;
            for (int i = 0; i < count; i++) {
                strongest = Math.max(strongest, engine.placement(i).alpha);
            }
            arc(context, centerX, centerY, config.radius, 0.7f, 0.8f, 0f, 360f, false, 0xFFFFFF,
                    0.14f * strongest * config.opacity);
        }

        // Arcs first, so that no glow is painted over an icon.
        for (int i = 0; i < count; i++) {
            Placement placement = engine.placement(i);
            if (placement.selfSlot >= 0) {
                continue;
            }
            Indicator indicator = placement.indicator;
            float loud = indicator.shownIntensity();
            float alpha = config.opacity * placement.alpha * (0.6f + 0.4f * loud);
            float radius = config.radius + placement.layer * RadarEngine.layerStep(config);
            float sweep = 24f + 22f * loud + 10f * placement.pulse;
            arc(context, centerX, centerY, radius, 1.2f + 2f * loud + placement.pulse, 3f + 8f * loud,
                    placement.bearing, sweep, true, color(config, indicator), alpha);
        }

        int selfCount = 0;
        for (int i = 0; i < count; i++) {
            if (engine.placement(i).selfSlot >= 0) {
                selfCount++;
            }
        }

        for (int i = 0; i < count; i++) {
            Placement placement = engine.placement(i);
            Indicator indicator = placement.indicator;
            float loud = indicator.shownIntensity();
            int rgb = color(config, indicator);
            float alpha = config.opacity * placement.alpha * (0.65f + 0.35f * loud);
            float size = config.iconSize * (0.85f + 0.15f * loud) * (1f + 0.18f * placement.pulse);
            float x;
            float y;
            if (placement.selfSlot >= 0) {
                size *= 0.85f;
                float spacing = config.iconSize + 3f;
                x = centerX + (placement.selfSlot - (selfCount - 1) / 2f) * spacing;
                y = centerY + config.radius * 0.55f;
            } else {
                double angle = Math.toRadians(placement.bearing);
                float distance = config.radius + placement.layer * RadarEngine.layerStep(config)
                        - config.iconSize * 0.5f - 2.5f;
                x = centerX + (float) Math.sin(angle) * distance;
                y = centerY - (float) Math.cos(angle) * distance;
            }
            drawIcon(context, ICONS[indicator.type().ordinal()], x, y, size, argb(rgb, alpha));
            if (placement.vertical != 0) {
                float offset = size * 0.62f;
                drawIcon(context, placement.vertical > 0 ? CHEVRON_UP : CHEVRON_DOWN, x,
                        y - placement.vertical * offset, size * 0.62f, argb(rgb, alpha));
            }
        }
    }

    private static int color(RadarConfig config, Indicator indicator) {
        return config.rgb(indicator.threat() ? SoundType.HOSTILE : indicator.type());
    }

    private static int argb(int rgb, float alpha) {
        return Math.max(0, Math.min(255, (int) (alpha * 255f))) << 24 | rgb;
    }

    private void arc(GuiGraphicsExtractor context, float centerX, float centerY, float radius, float thickness, float glow,
            float bearing, float sweep, boolean taper, int rgb, float alpha) {
        if (usedArcs >= arcs.length || alpha < 0.004f) {
            return;
        }
        ArcElement element = arcs[usedArcs++];
        element.set(context.pose(), centerX, centerY, radius, thickness, glow, bearing, sweep, taper, rgb,
                alpha);
        ((DrawContextAccessor) context).soundradar$getState().submitGuiElement(element);
    }
}
