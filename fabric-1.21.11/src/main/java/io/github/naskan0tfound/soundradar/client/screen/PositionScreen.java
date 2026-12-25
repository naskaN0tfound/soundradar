package io.github.naskan0tfound.soundradar.client.screen;

import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Lets the player place the radar by dragging it over the game. The radar is drawn with the real
 * renderer and live settings; the arrow keys nudge it by a pixel (ten with Shift).
 */
public final class PositionScreen extends Screen {
    private final Screen parent;
    private final RadarConfig config = SoundRadarClient.config();
    private final PreviewRadar preview = new PreviewRadar();

    private boolean wasDown;
    private boolean dragging;
    private float grabX;
    private float grabY;
    private ButtonWidget doneButton;
    private ButtonWidget centerButton;

    public PositionScreen(Screen parent) {
        super(Text.translatable("soundradar.position.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        centerButton = ButtonWidget.builder(Text.translatable("soundradar.center"), button -> {
            config.offsetX = 0;
            config.offsetY = 0;
        }).dimensions(width / 2 - 155, height - 28, 150, 20).build();
        doneButton = ButtonWidget.builder(ScreenTexts.DONE, button -> close())
                .dimensions(width / 2 + 5, height - 28, 150, 20).build();
        addDrawableChild(centerButton);
        addDrawableChild(doneButton);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        // The world stays sharp: the whole point is to see where the radar will sit over it.
        context.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        float centerX = width / 2f + config.offsetX;
        float centerY = height / 2f + config.offsetY;
        updateDrag(mouseX, mouseY, centerX, centerY);
        centerX = width / 2f + config.offsetX;
        centerY = height / 2f + config.offsetY;

        super.render(context, mouseX, mouseY, deltaTicks);

        // The crosshair, which the radar normally surrounds, and the middle of the screen.
        int screenCenterX = width / 2;
        int screenCenterY = height / 2;
        context.fill(screenCenterX - 5, screenCenterY, screenCenterX + 6, screenCenterY + 1, 0x66FFFFFF);
        context.fill(screenCenterX, screenCenterY - 5, screenCenterX + 1, screenCenterY + 6, 0x66FFFFFF);

        preview.draw(context, config, centerX, centerY, Float.MAX_VALUE);
        context.fill((int) centerX - 2, (int) centerY, (int) centerX + 3, (int) centerY + 1, 0xFFFFC857);
        context.fill((int) centerX, (int) centerY - 2, (int) centerX + 1, (int) centerY + 3, 0xFFFFC857);

        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("soundradar.position.help"), width / 2,
                24, 0xFFE0E6EE);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("soundradar.position.offset", config.offsetX, config.offsetY), width / 2, 38,
                0xFFFFC857);
    }

    private void updateDrag(int mouseX, int mouseY, float centerX, float centerY) {
        long window = client.getWindow().getHandle();
        boolean down = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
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
    public boolean keyPressed(KeyInput input) {
        int code = InputUtil.fromKeyCode(input).getCode();
        long window = client.getWindow().getHandle();
        boolean shift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        int step = shift ? 10 : 1;
        switch (code) {
            case GLFW.GLFW_KEY_LEFT -> setOffset(config.offsetX - step, config.offsetY);
            case GLFW.GLFW_KEY_RIGHT -> setOffset(config.offsetX + step, config.offsetY);
            case GLFW.GLFW_KEY_UP -> setOffset(config.offsetX, config.offsetY - step);
            case GLFW.GLFW_KEY_DOWN -> setOffset(config.offsetX, config.offsetY + step);
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public void close() {
        config.sanitize();
        SoundRadarClient.saveConfig();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
