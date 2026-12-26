package io.github.naskan0tfound.soundradar.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.naskan0tfound.soundradar.client.Compat;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Starts the real game with the mod and checks the parts a unit test cannot reach: the sound
 * system hook, the camera-relative direction, audibility rules, and the screens and HUD, which are
 * also screenshotted so that they can be looked at.
 */
public final class SoundRadarGameTest implements FabricClientGameTest {
    private static final float BEARING_TOLERANCE = 12f;

    /**
     * Set by the CI leg that runs 26.1 with Sodium: there, Sodium 0.9.x throws an IllegalStateException
     * ("Global terrain uniforms have not been updated") from its own terrain code when the test framework
     * forces an extra world render for a screenshot. Nothing of this mod is in that stack. That leg runs
     * every other check, and the pictures come from the other legs.
     */
    private static final boolean NO_SCREENSHOTS = System.getenv("SOUNDRADAR_NO_SCREENSHOTS") != null;

    private static void shot(ClientGameTestContext context, String name) {
        if (NO_SCREENSHOTS) {
            SoundRadarClient.LOGGER.info("[soundradar-test] screenshot '{}' skipped on this leg", name);
            return;
        }
        context.takeScreenshot(name);
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        // Software rendering shares the processor with the integrated server, so keep the game light.
        context.runOnClient(client -> {
            client.options.framerateLimit().set(30);
            client.options.renderDistance().set(2);
            client.options.simulationDistance().set(5);
        });
        menuSoundsHaveNoDirection(context);
        settingsScreens(context);
        accessibilityMenuLeadsToSettings(context);
        // The game and its server advance in lock step with the frames. The loading screen's background
        // blur is by far the costliest thing to draw in software, so it is off while the world loads.
        int blur = context.computeOnClient(client -> client.options.menuBackgroundBlurriness().get());
        context.runOnClient(client -> client.options.menuBackgroundBlurriness().set(0));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.runOnClient(client -> client.options.menuBackgroundBlurriness().set(blur));
            TestCompat.waitForChunksRender(world);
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
            SoundInstance click = TestCompat.uiClick();
            check(click.isRelative(), "a menu click should be relative to the listener");
            check(click.getAttenuation().ordinal() == SoundCapture.ATTENUATION_NONE,
                    "a menu click should have no attenuation (ATTENUATION_NONE is out of date)");
            check(SoundRadarClient.config() != null, "the config should be loaded");
            check(SoundRadarClient.toggleKey() != null, "the toggle key should be registered");
        });
    }

    private static void settingsScreens(ClientGameTestContext context) {
        context.setScreen(() -> new SettingsScreen(null));
        context.waitForScreen(SettingsScreen.class);
        context.waitTicks(40);
        shot(context, "settings-general");
        slidersMoveWithTheArrowKeys(context, 3);
        for (String tab : new String[] {"appearance", "colors", "sounds"}) {
            context.clickScreenButton("soundradar.tab." + tab);
            context.waitTicks(30);
            shot(context, "settings-" + tab);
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
            client.player.setYRot(0f);
            client.player.setXRot(0f);
        });
        context.waitTicks(5);

        // Five sounds around the player, in categories that are easy to tell apart.
        play(context, SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 0, 0, 6);   // ahead
        play(context, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, -5, 0, 0);        // to the right
        play(context, SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL, 6, 0, 0);      // to the left
        play(context, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0, 0, -10); // behind
        play(context, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0, 8, 2);      // above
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
        shot(context, "hud-sounds-around");

        // Turning the camera must move the indicators with it.
        context.runOnClient(client -> client.player.setYRot(90f));
        context.waitTicks(3);
        context.runOnClient(client -> {
            // Facing west now (-X): the chest at -5 X is straight ahead, the zombie at +6 Z is to the left.
            near(lookup(client, SoundType.CHEST), 0f, "chest after turning to face it");
            near(lookup(client, SoundType.HOSTILE), -90f, "zombie after turning");
        });
        shot(context, "hud-after-turn");
        context.runOnClient(client -> client.player.setYRot(0f));
        context.waitTicks(2);

        // Out of earshot, and in a category that is switched off: neither may show up.
        context.runOnClient(client -> {
            SoundRadarClient.engine().clear();
            SoundRadarClient.config().setEnabled(SoundType.DOOR, false);
        });
        context.waitTicks(2);
        play(context, SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 0, 0, 300);
        play(context, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 2, 0, 2);
        context.waitTicks(3);
        context.runOnClient(client -> {
            check(lookup(client, SoundType.HOSTILE) == null, "a sound 300 blocks away must not be shown");
            check(lookup(client, SoundType.DOOR) == null, "a switched-off category must not be shown");
            SoundRadarClient.config().setEnabled(SoundType.DOOR, true);
        });

        // A menu click has no place in the world: it must never reach the radar.
        context.runOnClient(client -> {
            SoundRadarClient.engine().clear();
            client.getSoundManager().play(TestCompat.uiClick());
        });
        context.waitTicks(3);
        context.runOnClient(client -> check(SoundRadarClient.engine().activeCount() == 0,
                "a menu click has no direction and must not be shown"));

        // With the radar off nothing is collected.
        context.runOnClient(client -> {
            SoundRadarClient.engine().clear();
            SoundRadarClient.config().enabled = false;
        });
        play(context, SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE, 0, 0, 4);
        context.waitTicks(3);
        context.runOnClient(client -> {
            check(lookup(client, SoundType.HOSTILE) == null, "nothing may be shown while the radar is off");
            SoundRadarClient.config().enabled = true;
        });
        context.runOnClient(client -> SoundRadarClient.engine().clear());
    }

    private static void accessibilityMenuLeadsToSettings(ClientGameTestContext context) {
        context.setScreen(() -> new AccessibilityOptionsScreen(null, Minecraft.getInstance().options));
        context.waitTicks(10);
        // The button is the last entry of a scrolling list: scroll down so that it can be looked at.
        context.getInput().setCursorPos(427, 200);
        context.getInput().scroll(-30);
        context.waitTicks(5);
        shot(context, "accessibility-menu");
        // The test framework does not look inside scrolling lists, so find the button and press it.
        context.runOnClient(client -> {
            String label = Component.translatable("soundradar.options.button").getString();
            Button button = findButton(Compat.screen(client), label);
            check(button != null, "the accessibility screen should have a SoundRadar button");
            button.onPress(new MouseButtonInfo(0, 0));
        });
        context.waitForScreen(SettingsScreen.class);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** Every slider on the open page must respond to the left and right arrow keys. */
    private static void slidersMoveWithTheArrowKeys(ClientGameTestContext context, int expected) {
        context.runOnClient(client -> {
            java.util.List<AbstractSliderButton> sliders = new java.util.ArrayList<>();
            collectSliders(Compat.screen(client), sliders);
            check(sliders.size() == expected, "expected " + expected + " sliders on this page, found " + sliders.size());
            for (AbstractSliderButton slider : sliders) {
                String before = slider.getMessage().getString();
                slider.keyPressed(TestCompat.key(InputConstants.KEY_RIGHT));
                if (before.equals(slider.getMessage().getString())) {
                    slider.keyPressed(TestCompat.key(InputConstants.KEY_LEFT)); // it was at its maximum
                }
                check(!before.equals(slider.getMessage().getString()),
                        "the arrow keys should move the slider '" + before + "'");
            }
            SoundRadarClient.config().resetToDefaults();
        });
    }

    private static void collectSliders(GuiEventListener element, java.util.List<AbstractSliderButton> into) {
        if (element instanceof AbstractSliderButton slider) {
            into.add(slider);
        }
        if (element instanceof ContainerEventHandler parent) {
            for (GuiEventListener child : parent.children()) {
                collectSliders(child, into);
            }
        }
    }

    private static Button findButton(GuiEventListener element, String label) {
        if (element instanceof Button button && label.equals(button.getMessage().getString())) {
            return button;
        }
        if (element instanceof ContainerEventHandler parent) {
            for (GuiEventListener child : parent.children()) {
                Button found = findButton(child, label);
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
            BlockPos target = client.player.blockPosition().offset(2, -1, 0);
            client.gameMode.destroyBlock(target);
        });
        context.waitTicks(3);
        context.runOnClient(client -> check(lookup(client, SoundType.BLOCK_BREAK) == null,
                "breaking a block yourself must not show while own sounds are off"));

        context.runOnClient(client -> {
            SoundRadarClient.config().showOwnSounds = true;
            SoundRadarClient.engine().clear();
            BlockPos target = client.player.blockPosition().offset(-2, -1, 0);
            client.gameMode.destroyBlock(target);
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
                SoundEvents.ZOMBIE_AMBIENT, SoundEvents.SKELETON_AMBIENT,
                SoundEvents.SHEEP_AMBIENT, SoundEvents.CHEST_OPEN, SoundEvents.WOODEN_DOOR_OPEN,
                SoundEvents.ARROW_SHOOT, SoundEvents.WATER_AMBIENT, SoundEvents.LAVA_POP,
                SoundEvents.ITEM_PICKUP, SoundEvents.GENERIC_EAT.value(),
                SoundEvents.ENDERMAN_TELEPORT, SoundEvents.ANVIL_LAND,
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
                client.level.playSeededSound(client.player, client.player.getX() + Math.cos(angle) * distance,
                        client.player.getY() + height, client.player.getZ() + Math.sin(angle) * distance,
                        events[i % events.length], SoundSource.NEUTRAL, 1.0f, 1.0f, i);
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
        shot(context, "hud-many-sounds");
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

        context.runOnClient(client -> client.player.connection.sendCommand("soundradar"));
        context.waitForScreen(SettingsScreen.class);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static void positionScreen(ClientGameTestContext context) {
        context.runOnClient(client -> SoundRadarClient.config().offsetY = -60);
        context.setScreen(() -> new PositionScreen(null));
        context.waitForScreen(PositionScreen.class);
        context.waitTicks(40);
        shot(context, "position-screen");
        context.setScreen(() -> null);
        context.runOnClient(client -> SoundRadarClient.config().offsetY = 0);
        context.waitTicks(2);
    }

    // ---------------------------------------------------------------- helpers

    /** Plays a sound at an offset from the player, through the same client world call the game uses. */
    private static void play(ClientGameTestContext context, SoundEvent sound, SoundSource category, double dx,
            double dy, double dz) {
        // The client world plays a sound locally when the player is named as its source.
        context.runOnClient(client -> client.level.playSeededSound(client.player, client.player.getX() + dx,
                client.player.getY() + dy, client.player.getZ() + dz, sound, category, 1.0f, 1.0f, 1L));
    }

    private static void playCustom(ClientGameTestContext context, String path, double dx, double dy, double dz) {
        play(context, SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("custompack", path)), SoundSource.BLOCKS, dx, dy, dz);
    }

    private static Placement lookup(Minecraft client, SoundType type) {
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
