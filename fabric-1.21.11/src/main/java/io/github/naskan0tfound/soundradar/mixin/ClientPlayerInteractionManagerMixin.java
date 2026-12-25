package io.github.naskan0tfound.soundradar.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.naskan0tfound.soundradar.client.OwnActions;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Marks the stretch of code in which the local player acts. The game plays the sounds of the
 * player's own actions straight away, on the client, so everything heard inside one of these calls
 * is the player's own noise, which the radar keeps out of the way unless asked otherwise.
 */
@Mixin(ClientPlayerInteractionManager.class)
abstract class ClientPlayerInteractionManagerMixin {
    @WrapMethod(method = "interactBlock")
    private ActionResult soundradar$interactBlock(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
            Operation<ActionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, hand, hit);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "interactItem")
    private ActionResult soundradar$interactItem(PlayerEntity player, Hand hand, Operation<ActionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, hand);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "interactEntity")
    private ActionResult soundradar$interactEntity(PlayerEntity player, Entity entity, Hand hand,
            Operation<ActionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, entity, hand);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "interactEntityAtLocation")
    private ActionResult soundradar$interactEntityAtLocation(PlayerEntity player, Entity entity,
            EntityHitResult hit, Hand hand, Operation<ActionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, entity, hit, hand);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "attackEntity")
    private void soundradar$attackEntity(PlayerEntity player, Entity target, Operation<Void> original) {
        OwnActions.begin();
        try {
            original.call(player, target);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "attackBlock")
    private boolean soundradar$attackBlock(BlockPos pos, Direction direction, Operation<Boolean> original) {
        OwnActions.begin();
        try {
            return original.call(pos, direction);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "updateBlockBreakingProgress")
    private boolean soundradar$updateBlockBreakingProgress(BlockPos pos, Direction direction,
            Operation<Boolean> original) {
        OwnActions.begin();
        try {
            return original.call(pos, direction);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "breakBlock")
    private boolean soundradar$breakBlock(BlockPos pos, Operation<Boolean> original) {
        OwnActions.begin();
        try {
            return original.call(pos);
        } finally {
            OwnActions.end();
        }
    }
}
