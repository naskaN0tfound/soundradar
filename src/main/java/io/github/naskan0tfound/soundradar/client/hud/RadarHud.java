package io.github.naskan0tfound.soundradar.client.hud;

import io.github.naskan0tfound.soundradar.client.RadarClock;
import io.github.naskan0tfound.soundradar.client.SoundCapture;
import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.client.screen.PositionScreen;
import io.github.naskan0tfound.soundradar.client.screen.SettingsScreen;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** The in-game radar, centered on the crosshair plus the user's offset. */
public final class RadarHud implements HudElement {
    private final RadarRenderer renderer = new RadarRenderer();
    private final RadarEngine.Listener listener = new RadarEngine.Listener();

    @Override
    public void render(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        RadarConfig config = SoundRadarClient.config();
        if (!config.enabled || client.player == null || client.options.hudHidden
                || client.currentScreen instanceof SettingsScreen
                || client.currentScreen instanceof PositionScreen) {
            return;
        }
        SoundCapture.aim(client, listener);
        // An offset chosen at a small GUI scale must not push the radar out of a smaller window.
        float width = context.getScaledWindowWidth();
        float height = context.getScaledWindowHeight();
        renderer.draw(context, config, SoundRadarClient.engine(), listener, RadarClock.now(client),
                Math.max(0f, Math.min(width, width / 2f + config.offsetX)),
                Math.max(0f, Math.min(height, height / 2f + config.offsetY)));
    }
}
