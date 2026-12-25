package io.github.naskan0tfound.soundradar.gametest;

import io.github.naskan0tfound.soundradar.client.RadarClock;
import io.github.naskan0tfound.soundradar.client.SoundCapture;
import io.github.naskan0tfound.soundradar.client.SoundRadarClient;
import io.github.naskan0tfound.soundradar.client.screen.PositionScreen;
import io.github.naskan0tfound.soundradar.client.screen.SettingsScreen;
import io.github.naskan0tfound.soundradar.core.Placement;
import io.github.naskan0tfound.soundradar.core.RadarConfig;
import io.github.naskan0tfound.soundradar.core.RadarEngine;
import io.github.naskan0tfound.soundradar.core.SoundType;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

/**
 * Starts the real game with the mod and checks the parts a unit test cannot reach: the sound
 * system hook, the camera-relative direction, audibility rules, and the screens and HUD, which are
 * also screenshotted so that they can be looked at.
 */
public final class SoundRadarGameTest implements FabricClientGameTest {
    private static final float BEARING_TOLERANCE = 12f;

    @Override
    public void runTest(ClientGameTestContext context) {
        // Software rendering shares the processor with the integrated server, so keep the game light.
        context.runOnClient(client -> {
            client.options.getMaxFps().setValue(30);
            client.options.getViewDistance().setValue(2);
            client.options.getSimulationDistance().setValue(5);
        });
        menuSoundsHaveNoDirection(context);
        settingsScreens(context);
        accessibilityMenuLeadsToSettings(context);
        // The game and its server advance in lock step with the frames. The loading screen's background
        // blur is by far the costliest thing to draw in software, so it is off while the world loads.
        int blur = context.computeOnClient(client -> client.options.getMenuBackgroundBlurriness().getValue());
        context.runOnClient(client -> client.options.getMenuBackgroundBlurriness().setValue(0));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.runOnClient(client -> client.options.getMenuBackgroundBlurriness().setValue(blur));
            world.getClientWorld().waitForChunksRender();
            soundsInTheWorld(context);
            customResourcePackSounds(context);
            ownSoundsAreKeptApart(context);
            manySoundsAtOnce(context);
            keyAndCommandOpenTheMod(context);
            positionScreen(context);
        }
    }

    // ---------------------------------------------------------------- title screen

    private static void menuSoundsHaveNoDirection(ClientGameTestContext context) {
        context.runOnClient(client -> {
            SoundInstance click = PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.0f);
            check(click.isRelative(), "a menu click should be relative to the listener");
            check(click.getAttenuationType().ordinal() == SoundCapture.ATTENUATION_NONE,
                    "a menu click should have no attenuation (ATTENUATION_NONE is out of date)");
            check(SoundRadarClient.config() != null, "the config should be loaded");
            check(SoundRadarClient.toggleKey() != null, "the toggle key should be registered");
        });
    }

    private static void settingsScreens(ClientGameTestContext context) {
        context.setScreen(() -> new SettingsScreen(null));
        context.waitForScreen(SettingsScreen.class);
        context.waitTicks(40);
        context.takeScreenshot("settings-general");
        slidersMoveWithTheArrowKeys(context, 3);
        for (String tab : new String[] {"appearance", "colors", "sounds"}) {
            context.clickScreenButton("soundradar.tab." + tab);
            context.waitTicks(30);
            context.takeScreenshot("settings-" + tab);
            if (tab.equals("appearance")) {
                slidersMoveWithTheArrowKeys(context, 6);
            }
        }
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    // ---------------------------------------------------------------- in a world

    private static void soundsInTheWorld(ClientGameTestContext context) {
        context.runOnClient(client -> {
            RadarConfig config = SoundRadarClient.config();
            config.resetToDefaults();
            config.enabled = true;
            SoundRadarClient.engine().clear();
            // Face +Z (south), level.
            client.player.setYaw(0f);
            client.player.setPitch(0f);
        });
        context.waitTicks(5);

        // Five sounds around the player, in categories that are easy to tell apart.
        play(context, SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 0, 0, 6);   // ahead
        play(context, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, -5, 0, 0);        // to the right
        play(context, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.NEUTRAL, 6, 0, 0);      // to the left
        play(context, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 0, 0, -10); // behind
        play(context, SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0, 8, 2);      // above
        context.waitTicks(3);

        context.runOnClient(client -> {
            check(lookup(client, SoundType.HOSTILE) != null, "the zombie should be on the radar");
            near(lookup(client, SoundType.HOSTILE), 0f, "zombie ahead");
            near(lookup(client, SoundType.CHEST), 90f, "chest to the right");
            near(lookup(client, SoundType.PROJECTILE), -90f, "arrow to the left");
            Placement behind = lookup(client, SoundType.EXPLOSION);
            check(behind != null && Math.abs(behind.bearing) > 180f - BEARING_TOLERANCE,
                    "explosion should be behind, was " + (behind == null ? "missing" : behind.bearing));
        });
        context.takeScreenshot("hud-sounds-around");

        // Turning the camera must move the indicators with it.
        context.runOnClient(client -> client.player.setYaw(90f));
        context.waitTicks(3);
        context.runOnClient(client -> {
            // Facing west now (-X): the chest at -5 X is straight ahead, the zombie at +6 Z is to the left.
            near(lookup(client, SoundType.CHEST), 0f, "chest after turning to face it");
            near(lookup(client, SoundType.HOSTILE), -90f, "zombie after turning");
        });
        context.takeScreenshot("hud-after-turn");
        context.runOnClient(client -> client.player.setYaw(0f));
        context.waitTicks(2);

        // Out of earshot, and in a category that is switched off: neither may show up.
        context.runOnClient(client -> {
            SoundRadarClient.engine().clear();
            SoundRadarClient.config().setEnabled(SoundType.DOOR, false);
        });
        context.waitTicks(2);
        play(context, SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 0, 0, 300);
        play(context, SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 2, 0, 2);
        context.waitTicks(3);
        context.runOnClient(client -> {
            check(lookup(client, SoundType.HOSTILE) == null, "a sound 300 blocks away must not be shown");
            check(lookup(client, SoundType.DOOR) == null, "a switched-off category must not be shown");
            SoundRadarClient.config().setEnabled(SoundType.DOOR, true);
        });

        // A menu click has no place in the world: it must never reach the radar.
        context.runOnClient(client -> {
            SoundRadarClient.engine().clear();
            client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        context.waitTicks(3);
        context.runOnClient(client -> check(SoundRadarClient.engine().activeCount() == 0,
                "a menu click has no direction and must not be shown"));

        // With the radar off nothing is collected.
        context.runOnClient(client -> {
            SoundRadarClient.engine().clear();
            SoundRadarClient.config().enabled = false;
        });
        play(context, SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 0, 0, 4);
        context.waitTicks(3);
        context.runOnClient(client -> {
            check(lookup(client, SoundType.HOSTILE) == null, "nothing may be shown while the radar is off");
            SoundRadarClient.config().enabled = true;
        });
        context.runOnClient(client -> SoundRadarClient.engine().clear());
    }

    private static void accessibilityMenuLeadsToSettings(ClientGameTestContext context) {
        context.setScreen(() -> new AccessibilityOptionsScreen(null, MinecraftClient.getInstance().options));
        context.waitTicks(10);
        // The button is the last entry of a scrolling list: scroll down so that it can be looked at.
        context.getInput().setCursorPos(427, 200);
        context.getInput().scroll(-30);
        context.waitTicks(5);
        context.takeScreenshot("accessibility-menu");
        // The test framework does not look inside scrolling lists, so find the button and press it.
        context.runOnClient(client -> {
            String label = Text.translatable("soundradar.options.button").getString();
            ButtonWidget button = findButton(client.currentScreen, label);
            check(button != null, "the accessibility screen should have a SoundRadar button");
            button.onPress(new MouseInput(0, 0));
        });
        context.waitForScreen(SettingsScreen.class);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** Every slider on the open page must respond to the left and right arrow keys. */
    private static void slidersMoveWithTheArrowKeys(ClientGameTestContext context, int expected) {
        context.runOnClient(client -> {
            java.util.List<SliderWidget> sliders = new java.util.ArrayList<>();
            collectSliders(client.currentScreen, sliders);
            check(sliders.size() == expected, "expected " + expected + " sliders on this page, found " + sliders.size());
            for (SliderWidget slider : sliders) {
                String before = slider.getMessage().getString();
                slider.keyPressed(new KeyInput(GLFW.GLFW_KEY_RIGHT, 0, 0));
                if (before.equals(slider.getMessage().getString())) {
                    slider.keyPressed(new KeyInput(GLFW.GLFW_KEY_LEFT, 0, 0)); // it was at its maximum
                }
                check(!before.equals(slider.getMessage().getString()),
                        "the arrow keys should move the slider '" + before + "'");
            }
            SoundRadarClient.config().resetToDefaults();
        });
    }

    private static void collectSliders(Element element, java.util.List<SliderWidget> into) {
        if (element instanceof SliderWidget slider) {
            into.add(slider);
        }
        if (element instanceof ParentElement parent) {
            for (Element child : parent.children()) {
                collectSliders(child, into);
            }
        }
    }

    private static ButtonWidget findButton(Element element, String label) {
        if (element instanceof ButtonWidget button && label.equals(button.getMessage().getString())) {
            return button;
        }
        if (element instanceof ParentElement parent) {
            for (Element child : parent.children()) {
                ButtonWidget found = findButton(child, label);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** A pack's own sound is shown, in the category the pack asks for or, failing that, a guessed one. */
    private static void customResourcePackSounds(ClientGameTestContext context) {
        context.runOnClient(client -> {
            SoundRadarClient.config().resetToDefaults();
            SoundRadarClient.engine().clear();
        });
        context.waitTicks(2);
        playCustom(context, "gadget.hum", -4, 0, 0); // facing south, -X is on the right
        context.waitTicks(3);
        context.runOnClient(client -> near(lookup(client, SoundType.MECHANISM), 90f,
                "a pack sound that the pack files under 'mechanism'"));

        context.runOnClient(client -> SoundRadarClient.engine().clear());
        playCustom(context, "boss.roar", 0, 0, -5);
        context.waitTicks(3);
        context.runOnClient(client -> {
            RadarEngine engine = SoundRadarClient.engine();
            RadarEngine.Listener listener = new RadarEngine.Listener();
            SoundCapture.aim(client, listener);
            check(engine.layout(SoundRadarClient.config(), listener, RadarClock.now(client)) > 0,
                    "a pack sound with no rule must still be shown");
            SoundRadarClient.engine().clear();
        });
    }

    /** The player's own noises stay off the radar unless asked for, and then they get their own slot. */
    private static void ownSoundsAreKeptApart(ClientGameTestContext context) {
        context.runOnClient(client -> {
            SoundRadarClient.config().resetToDefaults();
            SoundRadarClient.config().showOwnSounds = false;
            SoundRadarClient.engine().clear();
            BlockPos target = client.player.getBlockPos().add(2, -1, 0);
            client.interactionManager.breakBlock(target);
        });
        context.waitTicks(3);
        context.runOnClient(client -> check(lookup(client, SoundType.BLOCK_BREAK) == null,
                "breaking a block yourself must not show while own sounds are off"));

        context.runOnClient(client -> {
            SoundRadarClient.config().showOwnSounds = true;
            SoundRadarClient.engine().clear();
            BlockPos target = client.player.getBlockPos().add(-2, -1, 0);
            client.interactionManager.breakBlock(target);
        });
        context.waitTicks(3);
        context.runOnClient(client -> {
            Placement placement = lookup(client, SoundType.BLOCK_BREAK);
            check(placement != null, "breaking a block yourself should show when own sounds are on");
            check(placement.indicator.self(), "the player's own sound should be marked as their own");
            SoundRadarClient.config().resetToDefaults();
            SoundRadarClient.engine().clear();
        });
    }

    /** A burst of hundreds of sounds in one tick must not overflow, lag or crash. */
    private static void manySoundsAtOnce(ClientGameTestContext context) {
        SoundEvent[] events = {
                SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundEvents.ENTITY_SKELETON_AMBIENT,
                SoundEvents.ENTITY_COW_AMBIENT, SoundEvents.BLOCK_CHEST_OPEN, SoundEvents.BLOCK_WOODEN_DOOR_OPEN,
                SoundEvents.ENTITY_ARROW_SHOOT, SoundEvents.BLOCK_WATER_AMBIENT, SoundEvents.BLOCK_LAVA_POP,
                SoundEvents.ENTITY_ITEM_PICKUP, SoundEvents.ENTITY_GENERIC_EAT.value(),
                SoundEvents.BLOCK_STONE_BREAK, SoundEvents.BLOCK_GRASS_STEP,
        };
        context.runOnClient(client -> {
            SoundRadarClient.config().resetToDefaults();
            SoundRadarClient.engine().clear();
            java.util.Random random = new java.util.Random(42);
            long start = System.nanoTime();
            for (int i = 0; i < 400; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = 2 + random.nextDouble() * 20;
                double height = (random.nextDouble() - 0.5) * 14;
                client.world.playSound(client.player, client.player.getX() + Math.cos(angle) * distance,
                        client.player.getY() + height, client.player.getZ() + Math.sin(angle) * distance,
                        events[i % events.length], SoundCategory.NEUTRAL, 1.0f, 1.0f, i);
            }
            double millis = (System.nanoTime() - start) / 1.0e6;
            SoundRadarClient.LOGGER.info("[soundradar-test] 400 sounds in one tick took {} ms", millis);
        });
        context.waitTicks(2);
        context.runOnClient(client -> {
            RadarEngine engine = SoundRadarClient.engine();
            RadarEngine.Listener listener = new RadarEngine.Listener();
            SoundCapture.aim(client, listener);
            int shown = engine.layout(SoundRadarClient.config(), listener, RadarClock.now(client));
            SoundRadarClient.LOGGER.info("[soundradar-test] {} indicators shown, {} tracked", shown,
                    engine.activeCount());
            check(shown > 0 && shown <= SoundRadarClient.config().maxIndicators + 4,
                    "the visible indicators should be capped, was " + shown);
        });
        context.takeScreenshot("hud-many-sounds");
        context.runOnClient(client -> SoundRadarClient.engine().clear());
    }

    private static void keyAndCommandOpenTheMod(ClientGameTestContext context) {
        context.runOnClient(client -> SoundRadarClient.config().enabled = true);
        context.getInput().pressKey(SoundRadarClient.toggleKey());
        context.waitTicks(3);
        context.runOnClient(client -> check(!SoundRadarClient.config().enabled, "the toggle key should turn the radar off"));
        context.getInput().pressKey(SoundRadarClient.toggleKey());
        context.waitTicks(3);
        context.runOnClient(client -> check(SoundRadarClient.config().enabled, "the toggle key should turn the radar on again"));

        context.runOnClient(client -> client.player.networkHandler.sendChatCommand("soundradar"));
        context.waitForScreen(SettingsScreen.class);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static void positionScreen(ClientGameTestContext context) {
        context.runOnClient(client -> SoundRadarClient.config().offsetY = -60);
        context.setScreen(() -> new PositionScreen(null));
        context.waitForScreen(PositionScreen.class);
        context.waitTicks(40);
        context.takeScreenshot("position-screen");
        context.setScreen(() -> null);
        context.runOnClient(client -> SoundRadarClient.config().offsetY = 0);
        context.waitTicks(2);
    }

    // ---------------------------------------------------------------- helpers

    /** Plays a sound at an offset from the player, through the same client world call the game uses. */
    private static void play(ClientGameTestContext context, SoundEvent sound, SoundCategory category, double dx,
            double dy, double dz) {
        // The client world plays a sound locally when the player is named as its source.
        context.runOnClient(client -> client.world.playSound(client.player, client.player.getX() + dx,
                client.player.getY() + dy, client.player.getZ() + dz, sound, category, 1.0f, 1.0f, 1L));
    }

    private static void playCustom(ClientGameTestContext context, String path, double dx, double dy, double dz) {
        play(context, SoundEvent.of(Identifier.of("custompack", path)), SoundCategory.BLOCKS, dx, dy, dz);
    }

    private static Placement lookup(MinecraftClient client, SoundType type) {
        RadarEngine engine = SoundRadarClient.engine();
        RadarEngine.Listener listener = new RadarEngine.Listener();
        SoundCapture.aim(client, listener);
        int count = engine.layout(SoundRadarClient.config(), listener, RadarClock.now(client));
        for (int i = 0; i < count; i++) {
            Placement placement = engine.placement(i);
            if (placement.indicator.type() == type) {
                return placement;
            }
        }
        return null;
    }

    private static void near(Placement placement, float expected, String what) {
        check(placement != null, what + ": missing from the radar");
        float difference = Math.abs(((placement.bearing - expected + 540f) % 360f) - 180f);
        check(difference <= BEARING_TOLERANCE, what + ": expected " + expected + " degrees, was " + placement.bearing);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
