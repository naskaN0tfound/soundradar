package io.github.naskan0tfound.soundradar.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.naskan0tfound.soundradar.client.hud.RadarHud;
import io.github.naskan0tfound.soundradar.client.screen.SettingsScreen;
import io.github.naskan0tfound.soundradar.core.ConfigIO;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import io.github.naskan0tfound.soundradar.core.SoundRules;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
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

    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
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

    public static KeyMapping toggleKey() {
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

        KeyMapping.Category category = KeyMapping.Category.register(id("general"));
        toggleKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.soundradar.toggle", InputConstants.KEY_H, category));
        // Unbound by default: the accessibility menu and /soundradar both reach the settings.
        settingsKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.soundradar.settings", InputConstants.UNKNOWN.getValue(), category));

        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, id("radar"), new RadarHud());
        ClientTickEvents.END_CLIENT_TICK.register(SoundRadarClient::tick);
        ResourceLoader.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(id("sound_categories"), new PackRulesLoader(RULES));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommands.literal("soundradar")
                        .executes(context -> {
                            Minecraft client = context.getSource().getClient();
                            // Deferred so that closing the chat screen does not close ours.
                            client.schedule(() -> Compat.setScreen(client, new SettingsScreen(null)));
                            return 1;
                        })
                        .then(ClientCommands.literal("toggle").executes(context -> {
                            toggle(context.getSource().getClient());
                            return 1;
                        }))));

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // The button is a convenience: if another mod's change keeps the mixin from applying, the
            // screen is simply left alone (the key and /soundradar still open the settings).
            if (screen instanceof AccessibilityOptionsScreen && screen instanceof OptionsBodyAccess access) {
                Button button = Button.builder(Component.translatable("soundradar.options.button"),
                                pressed -> Compat.setScreen(client, new SettingsScreen(screen)))
                        .width(150)
                        .build();
                access.soundradar$addToBody(List.<AbstractWidget>of(button));
            }
        });
    }

    private static void tick(Minecraft client) {
        OwnActions.reset();
        while (toggleKey.consumeClick()) {
            toggle(client);
        }
        while (settingsKey.consumeClick()) {
            if (Compat.screen(client) == null) {
                Compat.setScreen(client, new SettingsScreen(null));
            }
        }
        SoundCapture.tick(client);
    }

    private static void toggle(Minecraft client) {
        config.enabled = !config.enabled;
        if (!config.enabled) {
            ENGINE.clear();
        }
        saveConfig();
        Compat.overlayMessage(client,
                Component.translatable(config.enabled ? "soundradar.toggled.on" : "soundradar.toggled.off"), false);
    }
}
