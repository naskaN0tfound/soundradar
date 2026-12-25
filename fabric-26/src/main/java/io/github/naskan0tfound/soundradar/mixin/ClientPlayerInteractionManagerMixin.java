package io.github.naskan0tfound.soundradar.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.naskan0tfound.soundradar.client.OwnActions;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Marks the stretch of code in which the local player acts. The game plays the sounds of the
 * player's own actions straight away, on the client, so everything heard inside one of these calls
 * is the player's own noise, which the radar keeps out of the way unless asked otherwise.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class ClientPlayerInteractionManagerMixin {
    @WrapMethod(method = "useItemOn")
    private InteractionResult soundradar$interactBlock(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
            Operation<InteractionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, hand, hit);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "useItem")
    private InteractionResult soundradar$interactItem(Player player, InteractionHand hand, Operation<InteractionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, hand);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "interact")
    private InteractionResult soundradar$interactEntity(Player player, Entity entity, InteractionHand hand,
            Operation<InteractionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, entity, hand);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "interactAt")
    private InteractionResult soundradar$interactEntityAtLocation(Player player, Entity entity,
            EntityHitResult hit, InteractionHand hand, Operation<InteractionResult> original) {
        OwnActions.begin();
        try {
            return original.call(player, entity, hit, hand);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "attack")
    private void soundradar$attackEntity(Player player, Entity target, Operation<Void> original) {
        OwnActions.begin();
        try {
            original.call(player, target);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "startDestroyBlock")
    private boolean soundradar$attackBlock(BlockPos pos, Direction direction, Operation<Boolean> original) {
        OwnActions.begin();
        try {
            return original.call(pos, direction);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "continueDestroyBlock")
    private boolean soundradar$updateBlockBreakingProgress(BlockPos pos, Direction direction,
            Operation<Boolean> original) {
        OwnActions.begin();
        try {
            return original.call(pos, direction);
        } finally {
            OwnActions.end();
        }
    }

    @WrapMethod(method = "destroyBlock")
    private boolean soundradar$breakBlock(BlockPos pos, Operation<Boolean> original) {
        OwnActions.begin();
        try {
            return original.call(pos);
        } finally {
            OwnActions.end();
        }
    }
}
