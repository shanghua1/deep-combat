package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.CarryState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class SprintMixin {
    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void fieldkit$checkSprint(boolean sprinting, CallbackInfo callback) {
        if (sprinting && (Object)this instanceof Player player && CarryState.movementTier(player) != CarryState.Tier.GREEN) callback.cancel();
    }
}
