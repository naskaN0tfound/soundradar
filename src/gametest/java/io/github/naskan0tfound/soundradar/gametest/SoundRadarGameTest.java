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
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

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
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            soundsInTheWorld(context);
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
        for (String tab : new String[] {"appearance", "colors", "sounds"}) {
            context.clickScreenButton("soundradar.tab." + tab);
            context.waitTicks(30);
            context.takeScreenshot("settings-" + tab);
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
