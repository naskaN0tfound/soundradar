package io.github.naskan0tfound.soundradar.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.naskan0tfound.soundradar.client.Compat;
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
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The settings menu: a scrolling column of controls on the left, a live radar on the right.
 *
 * <p>Controls are laid out in rows of one or two widgets. Only whole rows are shown, and the
 * mouse wheel moves a row at a time, so there is no clipping to get wrong.
 */
public final class SettingsScreen extends RadarScreen {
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

        Component title() {
            return Component.translatable("soundradar.tab." + id);
        }
    }

    private record Row(AbstractWidget left, AbstractWidget right) {
    }

    private final Screen parent;
    private final RadarConfig config = SoundRadarClient.config();
    private final PreviewRadar preview = new PreviewRadar();
    private final List<Row> rows = new ArrayList<>();
    private final List<Button> categoryButtons = new ArrayList<>();
    private final List<SoundType> categoryTypes = new ArrayList<>();
    private final List<Button> tabButtons = new ArrayList<>();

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
    private Button keyButton;
    private Button presetButton;
    private Button resetButton;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("soundradar.settings.title"));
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
        clearWidgets();
        rows.clear();
        categoryButtons.clear();
        categoryTypes.clear();
        tabButtons.clear();
        resetArmed = false;
        capturingKey = false;

        int tabWidth = (panelWidth - GAP * (Page.values().length - 1)) / Page.values().length;
        int x = panelX;
        for (Page each : Page.values()) {
            Button tab = Button.builder(each.title(), button -> {
                page = each;
                lastPage = each;
                scroll = 0;
                rebuild();
            }).bounds(x, 24, tabWidth, CONTROL_HEIGHT).build();
            tab.active = each != page;
            tabButtons.add(tab);
            addRenderableWidget(tab);
            x += tabWidth + GAP;
        }

        resetButton = Button.builder(Component.translatable("soundradar.reset"), button -> onReset())
                .bounds(width / 2 - 155, height - 28, 150, CONTROL_HEIGHT).build();
        addRenderableWidget(resetButton);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 + 5, height - 28, 150, CONTROL_HEIGHT).build());

        switch (page) {
            case GENERAL -> buildGeneral();
            case APPEARANCE -> buildAppearance();
            case COLORS -> buildColors();
            case SOUNDS -> buildSounds();
        }
        for (Row row : rows) {
            addRenderableWidget(row.left);
            if (row.right != null) {
                addRenderableWidget(row.right);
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

    private static void place(AbstractWidget widget, int x, int y, int width, boolean shown) {
        widget.setX(x);
        widget.setY(y);
        widget.setWidth(width);
        Compat.setVisible(widget, shown);
    }

    private void addRow(AbstractWidget left, AbstractWidget right) {
        rows.add(new Row(left, right));
    }

    private void addRow(AbstractWidget only) {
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
                mode -> Component.translatable("soundradar.volume." + mode.name().toLowerCase(Locale.ROOT))));
        addRow(slider("sensitivity", 0.0, 1.0, 0.01, config.sensitivity, value -> config.sensitivity = (float) value,
                value -> Math.round(value * 100) + "%"));
        addRow(slider("duration", RadarConfig.MIN_DURATION, RadarConfig.MAX_DURATION, 0.1, config.duration,
                value -> config.duration = (float) value, value -> String.format("%.1f s", value)));
        addRow(slider("max_indicators", 1, RadarConfig.MAX_INDICATORS, 1, config.maxIndicators,
                value -> config.maxIndicators = (int) Math.round(value), value -> Long.toString(Math.round(value))));
        addRow(toggle("vertical", () -> config.showVertical, value -> config.showVertical = value),
                toggle("ring", () -> config.showRing, value -> config.showRing = value));
        addRow(toggle("own_sounds", () -> config.showOwnSounds, value -> config.showOwnSounds = value));
        keyButton = Button.builder(keyLabel(), button -> {
            capturingKey = true;
            button.setMessage(keyLabel());
        }).bounds(0, 0, 150, CONTROL_HEIGHT).build();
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
        addRow(Button.builder(Component.translatable("soundradar.move"), button -> {
                    save();
                    Compat.setScreen(minecraft, new PositionScreen(this));
                }).bounds(0, 0, 150, CONTROL_HEIGHT).build(),
                Button.builder(Component.translatable("soundradar.center"), button -> {
                    config.offsetX = 0;
                    config.offsetY = 0;
                    dirty = true;
                    rebuild();
                }).bounds(0, 0, 150, CONTROL_HEIGHT).build());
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
        }, type -> Component.translatable("soundradar.category." + type.id())));
        int rgb = config.rgb(colorTarget);
        addRow(channel("red", 16, rgb));
        addRow(channel("green", 8, rgb));
        addRow(channel("blue", 0, rgb));
    }

    private AbstractWidget channel(String key, int shift, int rgb) {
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
        addRow(Button.builder(Component.translatable("soundradar.all_on"), button -> setAll(true))
                        .bounds(0, 0, 150, CONTROL_HEIGHT).build(),
                Button.builder(Component.translatable("soundradar.all_off"), button -> setAll(false))
                        .bounds(0, 0, 150, CONTROL_HEIGHT).build());
        SoundType[] types = SoundType.values();
        for (int i = 0; i < types.length; i += 2) {
            Button left = categoryToggle(types[i]);
            Button right = i + 1 < types.length ? categoryToggle(types[i + 1]) : null;
            if (right == null) {
                addRow(left);
            } else {
                addRow(left, right);
            }
        }
    }

    private Button categoryToggle(SoundType type) {
        Button button = Button.builder(categoryLabel(type), pressed -> {
            config.setEnabled(type, !config.isEnabled(type));
            pressed.setMessage(categoryLabel(type));
            dirty = true;
            save();
        }).bounds(0, 0, 150, CONTROL_HEIGHT).build();
        categoryButtons.add(button);
        categoryTypes.add(type);
        return button;
    }

    private Component categoryLabel(SoundType type) {
        return Component.translatable("soundradar.category." + type.id()).append(": ")
                .append(CommonComponents.optionStatus(config.isEnabled(type)));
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

    private static Component presetName(ColorPreset preset) {
        return Component.translatable("soundradar.preset." + preset.name().toLowerCase(Locale.ROOT));
    }

    private static Component option(String key) {
        return Component.translatable("soundradar.option." + key);
    }

    private Button toggle(String key, BooleanSupplier get, Consumer<Boolean> set) {
        return Button.builder(toggleLabel(key, get.getAsBoolean()), button -> {
            boolean next = !get.getAsBoolean();
            set.accept(next);
            button.setMessage(toggleLabel(key, next));
            dirty = true;
            save();
        }).bounds(0, 0, 150, CONTROL_HEIGHT).build();
    }

    private static Component toggleLabel(String key, boolean on) {
        return option(key).copy().append(": ").append(CommonComponents.optionStatus(on));
    }

    private <T> Button cycle(String key, T[] values, Supplier<T> get, Consumer<T> set,
            Function<T, Component> name) {
        return Button.builder(cycleLabel(key, name.apply(get.get())), button -> {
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
        }).bounds(0, 0, 150, CONTROL_HEIGHT).build();
    }

    private static Component cycleLabel(String key, Component value) {
        return option(key).copy().append(": ").append(value);
    }

    private AbstractWidget slider(String key, double min, double max, double step, double current,
            DoubleConsumer set, DoubleFunction<String> format) {
        return new ConfigSlider(option(key), min, max, step, current, set, format);
    }

    private final class ConfigSlider extends AbstractSliderButton {
        private final Component label;
        private final double min;
        private final double max;
        private final double step;
        private final DoubleConsumer setter;
        private final DoubleFunction<String> format;

        ConfigSlider(Component label, double min, double max, double step, double current, DoubleConsumer setter,
                DoubleFunction<String> format) {
            super(0, 0, 150, CONTROL_HEIGHT, Component.empty(), (Math.max(min, Math.min(max, current)) - min) / (max - min));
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
        public boolean keyPressed(KeyEvent input) {
            int code = InputConstants.getKey(input).getValue();
            if (active && (code == InputConstants.KEY_LEFT || code == InputConstants.KEY_RIGHT)) {
                double unit = step > 0 ? step : (max - min) / 100.0;
                double next = real() + (code == InputConstants.KEY_RIGHT ? unit : -unit);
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

    private Component keyLabel() {
        Component value = capturingKey
                ? Component.literal("> ").append(Component.translatable("soundradar.press_key")).append(" <")
                        .withStyle(ChatFormatting.YELLOW)
                : SoundRadarClient.toggleKey().getTranslatedKeyMessage();
        return option("key").copy().append(": ").append(value);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (capturingKey) {
            capturingKey = false;
            InputConstants.Key key = InputConstants.getKey(input);
            if (key.getValue() != InputConstants.KEY_ESCAPE) {
                SoundRadarClient.toggleKey().setKey(key);
                KeyMapping.resetMapping();
                minecraft.options.save();
            }
            if (keyButton != null) {
                keyButton.setMessage(keyLabel());
            }
            return true;
        }
        int code = InputConstants.getKey(input).getValue();
        if (code == InputConstants.KEY_PAGEDOWN) {
            scrollBy(visibleRows());
            return true;
        }
        if (code == InputConstants.KEY_PAGEUP) {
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
            resetButton.setMessage(Component.translatable("soundradar.reset.confirm").withStyle(ChatFormatting.RED));
            return;
        }
        config.resetToDefaults();
        SoundRadarClient.engine().clear();
        SoundRadarClient.toggleKey().setKey(SoundRadarClient.toggleKey().getDefaultKey());
        KeyMapping.resetMapping();
        minecraft.options.save();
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
    public void onClose() {
        Compat.setScreen(minecraft, parent);
    }

    @Override
    public void removed() {
        if (dirty) {
            save();
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void background(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.background(context, mouseX, mouseY, deltaTicks);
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

    private static void frame(GuiGraphicsExtractor context, int x0, int y0, int x1, int y1, int color) {
        context.fill(x0, y0, x1, y0 + 1, color);
        context.fill(x0, y1 - 1, x1, y1, color);
        context.fill(x0, y0, x0 + 1, y1, color);
        context.fill(x1 - 1, y0, x1, y1, color);
    }

    @Override
    protected void content(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
        super.content(context, mouseX, mouseY, deltaTicks);
        context.centeredText(font, title, panelX + panelWidth / 2, 8, 0xFFFFFFFF);

        // Icons in front of the category toggles.
        for (int i = 0; i < categoryButtons.size(); i++) {
            Button button = categoryButtons.get(i);
            if (!Compat.isVisible(button) || button.getWidth() < 130) {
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
            context.centeredText(font, Component.translatable("soundradar.preview"),
                    (x0 + x1) / 2, TOP + 2, 0xFFE0E6EE);
            if (!config.enabled) {
                context.centeredText(font, Component.translatable("soundradar.preview.off"),
                        (x0 + x1) / 2, listBottom - 14, 0xFFFFC857);
            } else {
                context.centeredText(font, Component.translatable("soundradar.preview.note"),
                        (x0 + x1) / 2, listBottom - 14, 0xFF8892A0);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
