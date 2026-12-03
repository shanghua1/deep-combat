package dev.momo.fieldkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.momo.fieldkit.armor.TaczPlateProtection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityKineticBullet.class)
public abstract class TaczPlateDamageMixin {
    // TaCZ applies the non-piercing portion first, then applies the piercing portion independently.
    @WrapOperation(method = "tacAttackEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", ordinal = 0),
        remap = false)
    private boolean fieldkit$armorPlate(Entity target, DamageSource source, float amount, Operation<Boolean> hit) {
        return TaczPlateProtection.apply(target, source, amount, damage -> hit.call(target, source, damage));
    }
}
