package io.github.naskan0tfound.soundradar.client.hud;

import io.github.naskan0tfound.soundradar.client.Compat;
import io.github.naskan0tfound.soundradar.client.RadarClock;
import io.github.naskan0tfound.soundradar.client.SoundCapture;
import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.client.screen.PositionScreen;
import io.github.naskan0tfound.soundradar.client.screen.SettingsScreen;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The in-game radar, centered on the crosshair plus the user's offset. */
final class RadarHudBody {
    private final RadarRenderer renderer = new RadarRenderer();
    private final RadarEngine.Listener listener = new RadarEngine.Listener();

    void draw(GuiGraphicsExtractor context) {
        Minecraft client = Minecraft.getInstance();
        RadarConfig config = SoundRadarClient.config();
        if (!config.enabled || client.player == null || Compat.hudHidden(client)
                || Compat.screen(client) instanceof SettingsScreen
                || Compat.screen(client) instanceof PositionScreen) {
            return;
        }
        SoundCapture.aim(client, listener);
        // An offset chosen at a small GUI scale must not push the radar out of a smaller window.
        float width = context.guiWidth();
        float height = context.guiHeight();
        renderer.draw(context, config, SoundRadarClient.engine(), listener, RadarClock.now(client),
                Math.max(0f, Math.min(width, width / 2f + config.offsetX)),
                Math.max(0f, Math.min(height, height / 2f + config.offsetY)));
    }
}
