package dev.momo.fieldkit.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows all foods (vanilla, modded, and Deep Combat field rations) to be eaten at any time,
 * even when hunger is already full (100/100).
 */
@Mixin(Player.class)
abstract class AlwaysEatMixin {
    @Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
    private void fieldkit$alwaysAllowEating(boolean canAlwaysEat, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
