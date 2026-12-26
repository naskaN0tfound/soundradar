package io.github.naskan0tfound.soundradar.client.hud;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;

/**
 * One curved band for the game's GUI renderer (the file for 26.3; the shape itself is in
 * {@link ArcGeometry}). Instances are pooled: the game reads them later in the same frame.
 */
final class ArcElement implements GuiElementRenderState {
    private final ArcGeometry geometry = new ArcGeometry();

    void set(Matrix3x2fc matrix, float centerX, float centerY, float radius, float thickness, float glow,
            float bearing, float sweep, boolean taper, int rgb, float alpha) {
        geometry.set(matrix, centerX, centerY, radius, thickness, glow, bearing, sweep, taper, rgb, alpha);
    }

    @Override
    public void buildVertices(VertexConsumer vertices) {
        geometry.buildVertices(vertices);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public ScreenRectangle scissorArea() {
        return null;
    }

    @Override
    public ScreenRectangle bounds() {
        return geometry.bounds();
    }
}
