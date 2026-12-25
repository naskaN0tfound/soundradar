package io.github.naskan0tfound.soundradar.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The camera position is where the game puts the listener, so it is where the radar listens. */
@Mixin(Camera.class)
public interface CameraAccessor {
    @Accessor("position")
    Vec3 soundradar$getPos();
}
