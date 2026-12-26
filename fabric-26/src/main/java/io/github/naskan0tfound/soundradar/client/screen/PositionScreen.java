package io.github.naskan0tfound.soundradar.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.naskan0tfound.soundradar.client.Compat;
import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Lets the player place the radar by dragging it over the game. The radar is drawn with the real
 * renderer and live settings; the arrow keys nudge it by a pixel (ten with Shift).
 */
public final class PositionScreen extends RadarScreen {
    private final Screen parent;
    private final RadarConfig config = SoundRadarClient.config();
    private final PreviewRadar preview = new PreviewRadar();

    private boolean leftDown;
    private boolean wasDown;
    private boolean dragging;
    private float grabX;
    private float grabY;
    private Button doneButton;
    private Button centerButton;

    public PositionScreen(Screen parent) {
        super(Component.translatable("soundradar.position.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        centerButton = Button.builder(Component.translatable("soundradar.center"), button -> {
            config.offsetX = 0;
            config.offsetY = 0;
        }).bounds(width / 2 - 155, height - 28, 150, 20).build();
        doneButton = Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 + 5, height - 28, 150, 20).build();
        addRenderableWidget(centerButton);
        addRenderableWidget(doneButton);
    }

    @Override
    protected void background(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        // The world stays sharp: the whole point is to see where the radar will sit over it.
        context.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    protected void content(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        float centerX = width / 2f + config.offsetX;
        float centerY = height / 2f + config.offsetY;
        updateDrag(mouseX, mouseY, centerX, centerY);
        centerX = width / 2f + config.offsetX;
        centerY = height / 2f + config.offsetY;

        super.content(context, mouseX, mouseY, deltaTicks);

        // The crosshair, which the radar normally surrounds, and the middle of the screen.
        int screenCenterX = width / 2;
        int screenCenterY = height / 2;
        context.fill(screenCenterX - 5, screenCenterY, screenCenterX + 6, screenCenterY + 1, 0x66FFFFFF);
        context.fill(screenCenterX, screenCenterY - 5, screenCenterX + 1, screenCenterY + 6, 0x66FFFFFF);

        preview.draw(context, config, centerX, centerY, Float.MAX_VALUE);
        context.fill((int) centerX - 2, (int) centerY, (int) centerX + 3, (int) centerY + 1, 0xFFFFC857);
        context.fill((int) centerX, (int) centerY - 2, (int) centerX + 1, (int) centerY + 3, 0xFFFFC857);

        context.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
        context.centeredText(font, Component.translatable("soundradar.position.help"), width / 2,
                24, 0xFFE0E6EE);
        context.centeredText(font,
                Component.translatable("soundradar.position.offset", config.offsetX, config.offsetY), width / 2, 38,
                0xFFFFC857);
    }

    private void updateDrag(int mouseX, int mouseY, float centerX, float centerY) {
        boolean down = leftDown;
        if (down && !wasDown) {
            boolean onButton = doneButton.isMouseOver(mouseX, mouseY) || centerButton.isMouseOver(mouseX, mouseY);
            float reach = Math.max(40f, PreviewRadar.extent(config));
            dragging = !onButton && Math.abs(mouseX - centerX) <= reach && Math.abs(mouseY - centerY) <= reach;
            grabX = mouseX - centerX;
            grabY = mouseY - centerY;
        }
        if (!down) {
            dragging = false;
        }
        wasDown = down;
        if (dragging) {
            setOffset(Math.round(mouseX - grabX - width / 2f), Math.round(mouseY - grabY - height / 2f));
        }
    }

    private void setOffset(int x, int y) {
        config.offsetX = Math.max(-width / 2, Math.min(width / 2, x));
        config.offsetY = Math.max(-height / 2, Math.min(height / 2, y));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            leftDown = true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            leftDown = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        int code = InputConstants.getKey(input).getValue();
        int step = input.hasShiftDown() ? 10 : 1;
        switch (code) {
            case InputConstants.KEY_LEFT -> setOffset(config.offsetX - step, config.offsetY);
            case InputConstants.KEY_RIGHT -> setOffset(config.offsetX + step, config.offsetY);
            case InputConstants.KEY_UP -> setOffset(config.offsetX, config.offsetY - step);
            case InputConstants.KEY_DOWN -> setOffset(config.offsetX, config.offsetY + step);
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public void onClose() {
        config.sanitize();
        SoundRadarClient.saveConfig();
        Compat.setScreen(minecraft, parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
