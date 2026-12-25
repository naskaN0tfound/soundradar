package io.github.naskan0tfound.soundradar.client.screen;

import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.client.hud.RadarRenderer;
import io.github.naskan0tfound.soundradar.core.ColorPreset;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.SoundType;
import io.github.naskan0tfound.soundradar.core.VolumeMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/**
 * The settings menu: a scrolling column of controls on the left, a live radar on the right.
 *
 * <p>Controls are laid out in rows of one or two widgets. Only whole rows are shown, and the
 * mouse wheel moves a row at a time, so there is no clipping to get wrong.
 */
public final class SettingsScreen extends Screen {
    private static final int ROW_HEIGHT = 24;
    private static final int CONTROL_HEIGHT = 20;
    private static final int TOP = 50;
    private static final int GAP = 4;
    private static final int MIN_PREVIEW_WIDTH = 110;

    private static Page lastPage = Page.GENERAL;

    private enum Page {
        GENERAL("general"),
        APPEARANCE("appearance"),
        COLORS("colors"),
        SOUNDS("sounds");

        private final String id;

        Page(String id) {
            this.id = id;
        }

        Text title() {
            return Text.translatable("soundradar.tab." + id);
        }
    }

    private record Row(ClickableWidget left, ClickableWidget right) {
    }

    private final Screen parent;
    private final RadarConfig config = SoundRadarClient.config();
    private final PreviewRadar preview = new PreviewRadar();
    private final List<Row> rows = new ArrayList<>();
    private final List<ButtonWidget> categoryButtons = new ArrayList<>();
    private final List<SoundType> categoryTypes = new ArrayList<>();
    private final List<ButtonWidget> tabButtons = new ArrayList<>();

    private Page page = lastPage;
    private int scroll;
    private int panelX;
    private int panelWidth;
    private int listBottom;
    private boolean showPreview;
    private boolean resetArmed;
    private boolean capturingKey;
    private boolean dirty;
    private SoundType colorTarget = SoundType.HOSTILE;
    private ButtonWidget keyButton;
    private ButtonWidget presetButton;
    private ButtonWidget resetButton;

    public SettingsScreen(Screen parent) {
        super(Text.translatable("soundradar.settings.title"));
        this.parent = parent;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        int previewMin = MIN_PREVIEW_WIDTH + 24;
        panelWidth = Math.max(200, Math.min(330, width - previewMin - 20));
        showPreview = width - panelWidth - 20 >= previewMin;
        panelX = showPreview ? 10 : (width - panelWidth) / 2;
        listBottom = height - 34;
        rebuild();
    }

    /** Throws away every widget and builds the chrome and the current page again. */
    private void rebuild() {
        clearChildren();
        rows.clear();
        categoryButtons.clear();
        categoryTypes.clear();
        tabButtons.clear();
        resetArmed = false;
        capturingKey = false;

        int tabWidth = (panelWidth - GAP * (Page.values().length - 1)) / Page.values().length;
        int x = panelX;
        for (Page each : Page.values()) {
            ButtonWidget tab = ButtonWidget.builder(each.title(), button -> {
                page = each;
                lastPage = each;
                scroll = 0;
                rebuild();
            }).dimensions(x, 24, tabWidth, CONTROL_HEIGHT).build();
            tab.active = each != page;
            tabButtons.add(tab);
            addDrawableChild(tab);
            x += tabWidth + GAP;
        }

        resetButton = ButtonWidget.builder(Text.translatable("soundradar.reset"), button -> onReset())
                .dimensions(width / 2 - 155, height - 28, 150, CONTROL_HEIGHT).build();
        addDrawableChild(resetButton);
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, button -> close())
                .dimensions(width / 2 + 5, height - 28, 150, CONTROL_HEIGHT).build());

        switch (page) {
            case GENERAL -> buildGeneral();
            case APPEARANCE -> buildAppearance();
            case COLORS -> buildColors();
            case SOUNDS -> buildSounds();
        }
        for (Row row : rows) {
            addDrawableChild(row.left);
            if (row.right != null) {
                addDrawableChild(row.right);
            }
        }
        layoutRows();
    }

    private int visibleRows() {
        return Math.max(1, (listBottom - TOP) / ROW_HEIGHT);
    }

    private void layoutRows() {
        int visible = visibleRows();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - visible)));
        int half = (panelWidth - GAP) / 2;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            boolean shown = i >= scroll && i < scroll + visible;
            int y = TOP + (i - scroll) * ROW_HEIGHT;
            place(row.left, panelX, y, row.right == null ? panelWidth : half, shown);
            if (row.right != null) {
                place(row.right, panelX + half + GAP, y, panelWidth - half - GAP, shown);
            }
        }
    }

    private static void place(ClickableWidget widget, int x, int y, int width, boolean shown) {
        widget.setX(x);
        widget.setY(y);
        widget.setWidth(width);
        widget.visible = shown;
    }

    private void addRow(ClickableWidget left, ClickableWidget right) {
        rows.add(new Row(left, right));
    }

    private void addRow(ClickableWidget only) {
        rows.add(new Row(only, null));
    }

    // ---------------------------------------------------------------- pages

    private void buildGeneral() {
        addRow(toggle("enabled", () -> config.enabled, value -> {
            config.enabled = value;
            if (!value) {
                SoundRadarClient.engine().clear();
            }
        }), cycle("volume", VolumeMode.values(), () -> config.volumeMode, mode -> config.volumeMode = mode,
                mode -> Text.translatable("soundradar.volume." + mode.name().toLowerCase(Locale.ROOT))));
        addRow(slider("sensitivity", 0.0, 1.0, 0.01, config.sensitivity, value -> config.sensitivity = (float) value,
                value -> Math.round(value * 100) + "%"));
        addRow(slider("duration", RadarConfig.MIN_DURATION, RadarConfig.MAX_DURATION, 0.1, config.duration,
                value -> config.duration = (float) value, value -> String.format("%.1f s", value)));
        addRow(slider("max_indicators", 1, RadarConfig.MAX_INDICATORS, 1, config.maxIndicators,
                value -> config.maxIndicators = (int) Math.round(value), value -> Long.toString(Math.round(value))));
        addRow(toggle("vertical", () -> config.showVertical, value -> config.showVertical = value),
                toggle("ring", () -> config.showRing, value -> config.showRing = value));
        addRow(toggle("own_sounds", () -> config.showOwnSounds, value -> config.showOwnSounds = value));
        keyButton = ButtonWidget.builder(keyLabel(), button -> {
            capturingKey = true;
            button.setMessage(keyLabel());
        }).dimensions(0, 0, 150, CONTROL_HEIGHT).build();
        addRow(keyButton);
    }

    private void buildAppearance() {
        addRow(slider("radius", RadarConfig.MIN_RADIUS, RadarConfig.MAX_RADIUS, 1, config.radius,
                value -> config.radius = (float) value, value -> Math.round(value) + " px"));
        addRow(slider("icon_size", RadarConfig.MIN_ICON, RadarConfig.MAX_ICON, 1, config.iconSize,
                value -> config.iconSize = (float) value, value -> Math.round(value) + " px"));
        addRow(slider("opacity", RadarConfig.MIN_OPACITY, 1.0, 0.01, config.opacity,
                value -> config.opacity = (float) value, value -> Math.round(value * 100) + "%"));
        addRow(slider("speed", RadarConfig.MIN_SPEED, RadarConfig.MAX_SPEED, 0.05, config.animationSpeed,
                value -> config.animationSpeed = (float) value, value -> String.format("%.2fx", value)));
        addRow(slider("offset_x", -600, 600, 1, config.offsetX, value -> config.offsetX = (int) Math.round(value),
                        value -> Long.toString(Math.round(value))),
                slider("offset_y", -400, 400, 1, config.offsetY, value -> config.offsetY = (int) Math.round(value),
                        value -> Long.toString(Math.round(value))));
        addRow(ButtonWidget.builder(Text.translatable("soundradar.move"), button -> {
                    save();
                    client.setScreen(new PositionScreen(this));
                }).dimensions(0, 0, 150, CONTROL_HEIGHT).build(),
                ButtonWidget.builder(Text.translatable("soundradar.center"), button -> {
                    config.offsetX = 0;
                    config.offsetY = 0;
                    dirty = true;
                    rebuild();
                }).dimensions(0, 0, 150, CONTROL_HEIGHT).build());
    }

    private void buildColors() {
        presetButton = cycle("preset", ColorPreset.values(), () -> config.colorPreset, preset -> {
            config.setPreset(preset);
            dirty = true;
            rebuildKeepingScroll();
        }, SettingsScreen::presetName);
        addRow(presetButton);
        addRow(cycle("edit", SoundType.values(), () -> colorTarget, type -> {
            colorTarget = type;
            rebuildKeepingScroll();
        }, type -> Text.translatable("soundradar.category." + type.id())));
        int rgb = config.rgb(colorTarget);
        addRow(channel("red", 16, rgb));
        addRow(channel("green", 8, rgb));
        addRow(channel("blue", 0, rgb));
    }

    private ClickableWidget channel(String key, int shift, int rgb) {
        return slider(key, 0, 255, 1, (rgb >> shift) & 0xFF, value -> {
            int current = config.rgb(colorTarget);
            int next = (current & ~(0xFF << shift)) | ((int) Math.round(value) << shift);
            config.setCustomColor(colorTarget, next);
            // Editing a color switches to the custom palette: say so on the palette button.
            if (presetButton != null) {
                presetButton.setMessage(cycleLabel("preset", presetName(config.colorPreset)));
            }
        }, value -> Long.toString(Math.round(value)));
    }

    private void buildSounds() {
        addRow(ButtonWidget.builder(Text.translatable("soundradar.all_on"), button -> setAll(true))
                        .dimensions(0, 0, 150, CONTROL_HEIGHT).build(),
                ButtonWidget.builder(Text.translatable("soundradar.all_off"), button -> setAll(false))
                        .dimensions(0, 0, 150, CONTROL_HEIGHT).build());
        SoundType[] types = SoundType.values();
        for (int i = 0; i < types.length; i += 2) {
            ButtonWidget left = categoryToggle(types[i]);
            ButtonWidget right = i + 1 < types.length ? categoryToggle(types[i + 1]) : null;
            if (right == null) {
                addRow(left);
            } else {
                addRow(left, right);
            }
        }
    }

    private ButtonWidget categoryToggle(SoundType type) {
        ButtonWidget button = ButtonWidget.builder(categoryLabel(type), pressed -> {
            config.setEnabled(type, !config.isEnabled(type));
            pressed.setMessage(categoryLabel(type));
            dirty = true;
            save();
        }).dimensions(0, 0, 150, CONTROL_HEIGHT).build();
        categoryButtons.add(button);
        categoryTypes.add(type);
        return button;
    }

    private Text categoryLabel(SoundType type) {
        return Text.translatable("soundradar.category." + type.id()).append(": ")
                .append(ScreenTexts.onOrOff(config.isEnabled(type)));
    }

    private void setAll(boolean on) {
        for (SoundType type : SoundType.values()) {
            config.setEnabled(type, on);
        }
        dirty = true;
        save();
        rebuildKeepingScroll();
    }

    private void rebuildKeepingScroll() {
        int kept = scroll;
        rebuild();
        scroll = kept;
        layoutRows();
    }

    // ---------------------------------------------------------------- controls

    private static Text presetName(ColorPreset preset) {
        return Text.translatable("soundradar.preset." + preset.name().toLowerCase(Locale.ROOT));
    }

    private static Text option(String key) {
        return Text.translatable("soundradar.option." + key);
    }

    private ButtonWidget toggle(String key, BooleanSupplier get, Consumer<Boolean> set) {
        return ButtonWidget.builder(toggleLabel(key, get.getAsBoolean()), button -> {
            boolean next = !get.getAsBoolean();
            set.accept(next);
            button.setMessage(toggleLabel(key, next));
            dirty = true;
            save();
        }).dimensions(0, 0, 150, CONTROL_HEIGHT).build();
    }

    private static Text toggleLabel(String key, boolean on) {
        return option(key).copy().append(": ").append(ScreenTexts.onOrOff(on));
    }

    private <T> ButtonWidget cycle(String key, T[] values, Supplier<T> get, Consumer<T> set,
            Function<T, Text> name) {
        return ButtonWidget.builder(cycleLabel(key, name.apply(get.get())), button -> {
            T current = get.get();
            int index = 0;
            for (int i = 0; i < values.length; i++) {
                if (values[i] == current) {
                    index = i;
                    break;
                }
            }
            T next = values[(index + 1) % values.length];
            set.accept(next);
            button.setMessage(cycleLabel(key, name.apply(next)));
            dirty = true;
            save();
        }).dimensions(0, 0, 150, CONTROL_HEIGHT).build();
    }

    private static Text cycleLabel(String key, Text value) {
        return option(key).copy().append(": ").append(value);
    }

    private ClickableWidget slider(String key, double min, double max, double step, double current,
            DoubleConsumer set, DoubleFunction<String> format) {
        return new ConfigSlider(option(key), min, max, step, current, set, format);
    }

    private final class ConfigSlider extends SliderWidget {
        private final Text label;
        private final double min;
        private final double max;
        private final double step;
        private final DoubleConsumer setter;
        private final DoubleFunction<String> format;

        ConfigSlider(Text label, double min, double max, double step, double current, DoubleConsumer setter,
                DoubleFunction<String> format) {
            super(0, 0, 150, CONTROL_HEIGHT, Text.empty(), (Math.max(min, Math.min(max, current)) - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.setter = setter;
            this.format = format;
            updateMessage();
        }

        private double real() {
            double result = min + value * (max - min);
            if (step > 0) {
                result = Math.round(result / step) * step;
            }
            return Math.max(min, Math.min(max, result));
        }

        @Override
        protected void updateMessage() {
            setMessage(label.copy().append(": " + format.apply(real())));
        }

        /** The arrow keys move the slider by one step, however fine the slider's own pixel step is. */
        @Override
        public boolean keyPressed(KeyInput input) {
            int code = InputUtil.fromKeyCode(input).getCode();
            if (active && (code == GLFW.GLFW_KEY_LEFT || code == GLFW.GLFW_KEY_RIGHT)) {
                double unit = step > 0 ? step : (max - min) / 100.0;
                double next = real() + (code == GLFW.GLFW_KEY_RIGHT ? unit : -unit);
                value = (Math.max(min, Math.min(max, next)) - min) / (max - min);
                applyValue();
                updateMessage();
                return true;
            }
            return super.keyPressed(input);
        }

        @Override
        protected void applyValue() {
            double actual = real();
            setter.accept(actual);
            // Snap the handle to the value that is shown.
            value = (actual - min) / (max - min);
            dirty = true;
        }
    }

    // ---------------------------------------------------------------- key binding

    private Text keyLabel() {
        Text value = capturingKey
                ? Text.literal("> ").append(Text.translatable("soundradar.press_key")).append(" <")
                        .formatted(Formatting.YELLOW)
                : SoundRadarClient.toggleKey().getBoundKeyLocalizedText();
        return option("key").copy().append(": ").append(value);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (capturingKey) {
            capturingKey = false;
            InputUtil.Key key = InputUtil.fromKeyCode(input);
            if (key.getCode() != GLFW.GLFW_KEY_ESCAPE) {
                SoundRadarClient.toggleKey().setBoundKey(key);
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            if (keyButton != null) {
                keyButton.setMessage(keyLabel());
            }
            return true;
        }
        int code = InputUtil.fromKeyCode(input).getCode();
        if (code == GLFW.GLFW_KEY_PAGE_DOWN) {
            scrollBy(visibleRows());
            return true;
        }
        if (code == GLFW.GLFW_KEY_PAGE_UP) {
            scrollBy(-visibleRows());
            return true;
        }
        return super.keyPressed(input);
    }

    // ---------------------------------------------------------------- scrolling

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0 && mouseX < panelX + panelWidth + 8) {
            scrollBy(verticalAmount > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void scrollBy(int rowsToMove) {
        scroll += rowsToMove;
        layoutRows();
    }

    // ---------------------------------------------------------------- actions

    private void onReset() {
        if (!resetArmed) {
            resetArmed = true;
            resetButton.setMessage(Text.translatable("soundradar.reset.confirm").formatted(Formatting.RED));
            return;
        }
        config.resetToDefaults();
        SoundRadarClient.engine().clear();
        SoundRadarClient.toggleKey().setBoundKey(SoundRadarClient.toggleKey().getDefaultKey());
        KeyBinding.updateKeysByCode();
        client.options.write();
        dirty = true;
        save();
        scroll = 0;
        rebuild();
    }

    private void save() {
        config.sanitize();
        SoundRadarClient.saveConfig();
        dirty = false;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        if (dirty) {
            save();
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.renderBackground(context, mouseX, mouseY, deltaTicks);
        if (!showPreview) {
            return;
        }
        int x0 = panelX + panelWidth + 18;
        int x1 = width - 10;
        int y0 = TOP - 4;
        int y1 = listBottom;
        context.fill(x0, y0, x1, y1, 0xB0101418);
        frame(context, x0, y0, x1, y1, 0xFF3A424C);

        int centerX = (x0 + x1) / 2;
        int centerY = (y0 + y1) / 2;
        float room = Math.min(x1 - x0, y1 - y0) / 2f - 10f;
        preview.draw(context, config, centerX, centerY, room);

        // A crosshair, so that it is clear what the radar surrounds.
        context.fill(centerX - 4, centerY, centerX + 5, centerY + 1, 0xCCFFFFFF);
        context.fill(centerX, centerY - 4, centerX + 1, centerY + 5, 0xCCFFFFFF);
    }

    private static void frame(DrawContext context, int x0, int y0, int x1, int y1, int color) {
        context.fill(x0, y0, x1, y0 + 1, color);
        context.fill(x0, y1 - 1, x1, y1, color);
        context.fill(x0, y0, x0 + 1, y1, color);
        context.fill(x1 - 1, y0, x1, y1, color);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        context.drawCenteredTextWithShadow(textRenderer, title, panelX + panelWidth / 2, 8, 0xFFFFFFFF);

        // Icons in front of the category toggles.
        for (int i = 0; i < categoryButtons.size(); i++) {
            ButtonWidget button = categoryButtons.get(i);
            if (!button.visible || button.getWidth() < 130) {
                continue;
            }
            SoundType type = categoryTypes.get(i);
            int rgb = config.isEnabled(type) ? config.rgb(type) : 0x777777;
            RadarRenderer.drawIcon(context, RadarRenderer.icon(type), button.getX() + 13, button.getY() + 10, 14f,
                    0xFF000000 | rgb);
        }

        // Scroll bar.
        int visible = visibleRows();
        if (rows.size() > visible) {
            int trackTop = TOP;
            int trackBottom = TOP + visible * ROW_HEIGHT - 4;
            int trackX = panelX + panelWidth + 3;
            int span = trackBottom - trackTop;
            int thumb = Math.max(12, span * visible / rows.size());
            int thumbTop = trackTop + (span - thumb) * scroll / Math.max(1, rows.size() - visible);
            context.fill(trackX, trackTop, trackX + 3, trackBottom, 0x55FFFFFF);
            context.fill(trackX, thumbTop, trackX + 3, thumbTop + thumb, 0xFFFFFFFF);
        }

        if (showPreview) {
            int x0 = panelX + panelWidth + 18;
            int x1 = width - 10;
            context.drawCenteredTextWithShadow(textRenderer, Text.translatable("soundradar.preview"),
                    (x0 + x1) / 2, TOP + 2, 0xFFE0E6EE);
            if (!config.enabled) {
                context.drawCenteredTextWithShadow(textRenderer, Text.translatable("soundradar.preview.off"),
                        (x0 + x1) / 2, listBottom - 14, 0xFFFFC857);
            } else {
                context.drawCenteredTextWithShadow(textRenderer, Text.translatable("soundradar.preview.note"),
                        (x0 + x1) / 2, listBottom - 14, 0xFF8892A0);
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
