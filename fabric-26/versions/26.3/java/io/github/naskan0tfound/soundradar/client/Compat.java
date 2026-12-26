package io.github.naskan0tfound.soundradar.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The few game calls whose names differ between Minecraft versions. This is the file for 26.3; the
 * other versions have their own copy under {@code versions/}, and the rest of the mod calls only
 * these methods.
 */
public final class Compat {
    private Compat() {
    }

    /** The screen that is open, or null while playing. */
    public static Screen screen(Minecraft client) {
        return client.gui.screen();
    }

    public static void setScreen(Minecraft client, Screen screen) {
        client.gui.setScreen(screen);
    }

    /** True while the player has hidden the HUD (F1). */
    public static boolean hudHidden(Minecraft client) {
        return client.gui.hud.isHidden();
    }

    /** Text above the hotbar. */
    public static void overlayMessage(Minecraft client, Component message, boolean animate) {
        client.gui.hud.setOverlayMessage(message, animate);
    }

    /** The camera the game listens from. */
    public static Camera camera(Minecraft client) {
        return client.gameRenderer.mainCamera();
    }

    /** The concrete sound file entry of a sound, or null if nothing would be heard. */
    public static Sound resolveSound(Minecraft client, SoundInstance sound) {
        Sound resolved = sound.getSound();
        if (resolved == null) {
            // The game skips this step when audio is unavailable; the radar should still work.
            if (sound.getOrResolve(client.getSoundManager()) == null) {
                return null;
            }
            resolved = sound.getSound();
        }
        if (resolved == null || resolved == SoundManager.EMPTY_SOUND
                || resolved == SoundManager.INTENTIONALLY_EMPTY_SOUND) {
            return null;
        }
        return resolved;
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    public static boolean isVisible(AbstractWidget widget) {
        return widget.visible;
    }

    /** Draws a square icon texture (the whole texture, {@code size} pixels wide) tinted by {@code argb}. */
    public static void blitIcon(GuiGraphicsExtractor context, Identifier texture, int x, int y, int size, int argb) {
        context.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, size, size, size, size, argb);
    }
}
