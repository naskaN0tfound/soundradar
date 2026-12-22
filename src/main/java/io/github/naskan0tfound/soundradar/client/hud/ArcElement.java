package io.github.naskan0tfound.soundradar.client.hud;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * A soft-edged curved band drawn from colored quads, so it stays smooth at every GUI scale and
 * radius. Instances are pooled: the game reads them later in the same frame.
 */
final class ArcElement implements SimpleGuiElementRenderState {
    private static final float FEATHER = 0.8f;
    private static final float SEGMENT_DEGREES = 3f;

    private final Matrix3x2f pose = new Matrix3x2f();
    private float centerX;
    private float centerY;
    private float radius;
    private float thickness;
    private float glow;
    private float bearing;
    private float sweep;
    private boolean taper;
    private int rgb;
    private float alpha;
    private ScreenRect bounds;

    /**
     * @param bearing degrees clockwise from screen-up of the middle of the band
     * @param sweep   angular length in degrees; 360 with {@code taper} false draws a full ring
     */
    void set(Matrix3x2fc matrix, float centerX, float centerY, float radius, float thickness, float glow,
            float bearing, float sweep, boolean taper, int rgb, float alpha) {
        pose.set(matrix);
        this.centerX = centerX;
        this.centerY = centerY;
        this.radius = radius;
        this.thickness = thickness;
        this.glow = glow;
        this.bearing = bearing;
        this.sweep = sweep;
        this.taper = taper;
        this.rgb = rgb & 0xFFFFFF;
        this.alpha = alpha;
        updateBounds();
    }

    private void updateBounds() {
        float inner = radius - FEATHER;
        float outer = radius + thickness + glow;
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        if (sweep >= 180f) {
            minX = centerX - outer;
            minY = centerY - outer;
            maxX = centerX + outer;
            maxY = centerY + outer;
        } else {
            // Ends and middle of both edges cover a band narrower than half a circle closely enough,
            // once padded by the sagitta of the longest piece.
            for (int i = 0; i <= 4; i++) {
                double angle = Math.toRadians(bearing - sweep / 2 + sweep * i / 4);
                float sin = (float) Math.sin(angle);
                float cos = (float) Math.cos(angle);
                for (int edge = 0; edge < 2; edge++) {
                    float r = edge == 0 ? inner : outer;
                    float x = centerX + sin * r;
                    float y = centerY - cos * r;
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
            float pad = outer * (float) (1 - Math.cos(Math.toRadians(sweep / 8))) + 1f;
            minX -= pad;
            minY -= pad;
            maxX += pad;
            maxY += pad;
        }
        int left = (int) Math.floor(minX);
        int top = (int) Math.floor(minY);
        bounds = new ScreenRect(left, top, (int) Math.ceil(maxX) - left, (int) Math.ceil(maxY) - top)
                .transformEachVertex(pose);
    }

    @Override
    public void setupVertices(VertexConsumer vertices) {
        int segments = Math.max(6, (int) Math.ceil(sweep / SEGMENT_DEGREES));
        float r0 = radius - FEATHER;
        float r1 = radius;
        float r2 = radius + thickness;
        float r3 = radius + thickness + glow;

        double start = Math.toRadians(bearing - sweep / 2);
        double step = Math.toRadians(sweep) / segments;
        float previousSin = (float) Math.sin(start);
        float previousCos = (float) Math.cos(start);
        float previousAlpha = alphaAt(0f);

        for (int i = 1; i <= segments; i++) {
            double angle = start + step * i;
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            float nextAlpha = alphaAt((float) i / segments);

            // Soft inner edge, solid core, then the outward glow.
            band(vertices, r0, r1, 0f, 1f, previousSin, previousCos, previousAlpha, sin, cos, nextAlpha);
            band(vertices, r1, r2, 1f, 1f, previousSin, previousCos, previousAlpha, sin, cos, nextAlpha);
            band(vertices, r2, r3, 0.45f, 0f, previousSin, previousCos, previousAlpha, sin, cos, nextAlpha);

            previousSin = sin;
            previousCos = cos;
            previousAlpha = nextAlpha;
        }
    }

    private float alphaAt(float along) {
        if (!taper) {
            return alpha;
        }
        float edge = Math.min(along, 1f - along) / 0.3f;
        edge = Math.max(0f, Math.min(1f, edge));
        return alpha * edge * edge * (3f - 2f * edge);
    }

    private void band(VertexConsumer vertices, float inner, float outer, float innerAlpha, float outerAlpha,
            float sinA, float cosA, float alphaA, float sinB, float cosB, float alphaB) {
        // Same winding as the game's own GUI quads: top-left, bottom-left, bottom-right, top-right.
        vertex(vertices, outer, sinA, cosA, alphaA * outerAlpha);
        vertex(vertices, inner, sinA, cosA, alphaA * innerAlpha);
        vertex(vertices, inner, sinB, cosB, alphaB * innerAlpha);
        vertex(vertices, outer, sinB, cosB, alphaB * outerAlpha);
    }

    private void vertex(VertexConsumer vertices, float r, float sin, float cos, float a) {
        int color = Math.max(0, Math.min(255, (int) (a * 255f))) << 24 | rgb;
        vertices.vertex(pose, centerX + sin * r, centerY - cos * r).color(color);
    }

    // The four methods below are interface methods that have no name in the Yarn mappings for this
    // game version, so they carry their intermediary names: comp_4055 is pipeline(), comp_4056 is
    // textureSetup(), comp_4069 is scissorArea() and comp_4274 is bounds().

    @Override
    public RenderPipeline comp_4055() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup comp_4056() {
        return TextureSetup.empty();
    }

    @Override
    public ScreenRect comp_4069() {
        return null;
    }

    @Override
    public ScreenRect comp_4274() {
        return bounds;
    }
}
