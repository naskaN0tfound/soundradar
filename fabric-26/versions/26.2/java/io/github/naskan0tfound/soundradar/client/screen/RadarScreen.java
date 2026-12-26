package io.github.naskan0tfound.soundradar.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Base of the mod's screens (the file for 26.2): the game's drawing hooks differ between versions, so
 * the screens override {@link #background} and {@link #content} instead.
 */
abstract class RadarScreen extends Screen {
    protected RadarScreen(Component title) {
        super(title);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        background(context, mouseX, mouseY, deltaTicks);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        content(context, mouseX, mouseY, deltaTicks);
    }

    protected void background(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.extractBackground(context, mouseX, mouseY, deltaTicks);
    }

    protected void content(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.extractRenderState(context, mouseX, mouseY, deltaTicks);
    }
}
