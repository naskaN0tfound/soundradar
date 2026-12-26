package io.github.naskan0tfound.soundradar.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Base of the mod's screens (the file for 26.4): the game's drawing hooks differ between versions, so
 * the screens override {@link #background} and {@link #content} instead. Since 26.4 the mouse
 * position and the frame time come from the drawing context.
 */
abstract class RadarScreen extends Screen {
    protected RadarScreen(Component title) {
        super(title);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor context) {
        background(context, context.mouseX(), context.mouseY(), context.partialTicks());
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor context) {
        content(context, context.mouseX(), context.mouseY(), context.partialTicks());
    }

    protected void background(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.extractBackground(context);
    }

    protected void content(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.extractRenderState(context);
    }
}
