package io.github.naskan0tfound.soundradar.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The in-game radar as a HUD element (the file for 26.3; the drawing is in {@link RadarHudBody}). */
public final class RadarHud implements HudElement {
    private final RadarHudBody body = new RadarHudBody();

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, DeltaTracker tickCounter) {
        body.draw(context);
    }
}
