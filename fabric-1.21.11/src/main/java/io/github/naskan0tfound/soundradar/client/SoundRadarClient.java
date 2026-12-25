package io.github.naskan0tfound.soundradar.client;

import io.github.naskan0tfound.soundradar.client.hud.RadarHud;
import io.github.naskan0tfound.soundradar.client.screen.SettingsScreen;
import io.github.naskan0tfound.soundradar.core.ConfigIO;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import io.github.naskan0tfound.soundradar.core.SoundRules;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Entry point: owns the config and engine and registers the mod with the game. */
public final class SoundRadarClient implements ClientModInitializer {
    public static final String MOD_ID = "soundradar";
    public static final Logger LOGGER = LoggerFactory.getLogger("SoundRadar");

    private static final RadarEngine ENGINE = new RadarEngine();
    private static final SoundRules RULES = new SoundRules();
    private static RadarConfig config = new RadarConfig();
    private static Path configFile;

    private static KeyBinding toggleKey;
    private static KeyBinding settingsKey;

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    public static RadarConfig config() {
        return config;
    }

    public static RadarEngine engine() {
        return ENGINE;
    }

    public static SoundRules rules() {
        return RULES;
    }

    public static KeyBinding toggleKey() {
        return toggleKey;
    }

    public static void saveConfig() {
        if (configFile != null) {
            ConfigIO.save(configFile, config, LOGGER::warn);
        }
    }

    @Override
    public void onInitializeClient() {
        configFile = FabricLoader.getInstance().getConfigDir().resolve("soundradar.json");
        config = ConfigIO.load(configFile, LOGGER::warn);
        RULES.setUserOverrides(config.soundOverrides);

        KeyBinding.Category category = KeyBinding.Category.create(id("general"));
        toggleKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.soundradar.toggle", GLFW.GLFW_KEY_H, category));
        // Unbound by default: the accessibility menu and /soundradar both reach the settings.
        settingsKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.soundradar.settings", GLFW.GLFW_KEY_UNKNOWN, category));

        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, id("radar"), new RadarHud());
        ClientTickEvents.END_CLIENT_TICK.register(SoundRadarClient::tick);
        ResourceLoader.get(ResourceType.CLIENT_RESOURCES)
                .registerReloader(id("sound_categories"), new PackRulesLoader(RULES));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal("soundradar")
                        .executes(context -> {
                            MinecraftClient client = context.getSource().getClient();
                            // Deferred so that closing the chat screen does not close ours.
                            client.send(() -> client.setScreen(new SettingsScreen(null)));
                            return 1;
                        })
                        .then(ClientCommandManager.literal("toggle").executes(context -> {
                            toggle(context.getSource().getClient());
                            return 1;
                        }))));

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // The button is a convenience: if another mod's change keeps the mixin from applying, the
            // screen is simply left alone (the key and /soundradar still open the settings).
            if (screen instanceof AccessibilityOptionsScreen && screen instanceof OptionsBodyAccess access) {
                ButtonWidget button = ButtonWidget.builder(Text.translatable("soundradar.options.button"),
                                pressed -> client.setScreen(new SettingsScreen(screen)))
                        .width(150)
                        .build();
                access.soundradar$addToBody(List.<ClickableWidget>of(button));
            }
        });
    }

    private static void tick(MinecraftClient client) {
        OwnActions.reset();
        while (toggleKey.wasPressed()) {
            toggle(client);
        }
        while (settingsKey.wasPressed()) {
            if (client.currentScreen == null) {
                client.setScreen(new SettingsScreen(null));
            }
        }
        SoundCapture.tick(client);
    }

    private static void toggle(MinecraftClient client) {
        config.enabled = !config.enabled;
        if (!config.enabled) {
            ENGINE.clear();
        }
        saveConfig();
        client.inGameHud.setOverlayMessage(
                Text.translatable(config.enabled ? "soundradar.toggled.on" : "soundradar.toggled.off"), false);
    }
}
