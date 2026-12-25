package io.github.naskan0tfound.soundradar.mixin;

import io.github.naskan0tfound.soundradar.client.SoundCapture;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The one place every sound passes through on its way to the speakers. The hook runs after the game
 * has handled the request and never changes what is played.
 *
 * <p>It fires on every return, including when the game decides not to start a sound. That is
 * deliberate: a player may run the game without audio, and the radar then still has to work. What
 * is audible is decided from the sound's own volume and attenuation instead.
 */
@Mixin(SoundEngine.class)
abstract class SoundSystemMixin {
    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At("RETURN"))
    private void soundradar$onPlay(SoundInstance sound, CallbackInfoReturnable<?> cir) {
        SoundCapture.onSoundPlayedSafely(sound);
    }
}
