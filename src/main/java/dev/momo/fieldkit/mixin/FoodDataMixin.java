package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.PlayerVitals;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Expands player hunger capacity to 100 and disables vanilla food/saturation auto-regeneration
 * so combat healing relies strictly on tactical medical supplies.
 */
@Mixin(FoodData.class)
abstract class FoodDataMixin {
    @Shadow private int foodLevel;
    @Shadow private float saturationLevel;
    @Shadow private float exhaustionLevel;
    @Shadow private int tickTimer;
    @Shadow private int lastFoodLevel;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void fieldkit$initFoodScale(CallbackInfo ci) {
        this.foodLevel = PlayerVitals.MAX_FOOD;
        this.lastFoodLevel = PlayerVitals.MAX_FOOD;
        this.saturationLevel = 0.0F;
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void fieldkit$addFoodUpTo100(int food, float saturation, CallbackInfo ci) {
        this.foodLevel = Mth.clamp(food + this.foodLevel, 0, PlayerVitals.MAX_FOOD);
        // Zero saturation for rations (saturation never heals here either, capped at foodLevel)
        this.saturationLevel = Mth.clamp(this.saturationLevel + saturation, 0.0F, (float) this.foodLevel);
        ci.cancel();
    }

    @Inject(method = "needsFood", at = @At("HEAD"), cancellable = true)
    private void fieldkit$needsFoodUpTo100(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(this.foodLevel < PlayerVitals.MAX_FOOD);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void fieldkit$tickNoFoodHealing(Player player, CallbackInfo ci) {
        Difficulty difficulty = player.level().getDifficulty();
        this.lastFoodLevel = this.foodLevel;
        if (this.exhaustionLevel > 4.0F) {
            this.exhaustionLevel -= 4.0F;
            if (this.saturationLevel > 0.0F) {
                this.saturationLevel = Math.max(this.saturationLevel - 1.0F, 0.0F);
            } else if (difficulty != Difficulty.PEACEFUL) {
                this.foodLevel = Math.max(this.foodLevel - 1, 0);
            }
        }

        // Vanilla food / saturation natural regeneration intentionally disabled:
        // health recovery must come from medical items (bandages, injectors, painkillers, etc.).
        if (difficulty == Difficulty.PEACEFUL && this.foodLevel < PlayerVitals.MAX_FOOD && player.tickCount % 20 == 0) {
            this.foodLevel = Math.min(this.foodLevel + 1, PlayerVitals.MAX_FOOD);
        }

        if (this.foodLevel <= 0) {
            this.tickTimer++;
            if (this.tickTimer >= 80) {
                if (player.getHealth() > 10.0F || difficulty == Difficulty.HARD || (player.getHealth() > 1.0F && difficulty == Difficulty.NORMAL)) {
                    player.hurt(player.damageSources().starve(), 4.0F);
                }
                this.tickTimer = 0;
            }
        } else {
            this.tickTimer = 0;
        }
        ci.cancel();
    }
}
