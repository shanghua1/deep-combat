package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.CarryState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class JumpMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void fieldkit$checkJump(CallbackInfo callback) {
        if (CarryState.movementTier((Player)(Object)this) == CarryState.Tier.RED) callback.cancel();
    }
}
