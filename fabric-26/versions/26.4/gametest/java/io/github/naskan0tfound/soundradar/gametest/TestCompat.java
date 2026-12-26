package io.github.naskan0tfound.soundradar.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Test helpers for the calls that differ between Minecraft versions (the file for 26.4). */
final class TestCompat {
    private TestCompat() {
    }

    /** The sound of clicking a button in a menu. */
    static SimpleSoundInstance uiClick() {
        return SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK);
    }

    /** A key press event with no modifiers. */
    static KeyEvent key(int key) {
        return new KeyEvent(key, 0, 0, false);
    }

    /** Waits until the chunks around the player are drawn. */
    static void waitForChunksRender(TestSingleplayerContext world) {
        world.getConnection().waitForChunksRender();
    }
}
