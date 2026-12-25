package io.github.naskan0tfound.soundradar.mixin;

import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Tells whose sound a tracking sound is (the player's own, or someone else's). */
@Mixin(EntityBoundSoundInstance.class)
public interface EntityTrackingSoundInstanceAccessor {
    @Accessor("entity")
    Entity soundradar$getEntity();
}
