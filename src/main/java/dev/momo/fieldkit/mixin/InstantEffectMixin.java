package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.skill.Training;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.world.effect.HealOrHarmMobEffect")
abstract class InstantEffectMixin {
    @Inject(method="applyInstantenousEffect", at=@At("TAIL"))
    private void fieldkit$instantHarm(Entity source, Entity owner, LivingEntity target, int amplifier, double potency, CallbackInfo ci) {
        if ((Object)this == MobEffects.HARM.value() && target instanceof ServerPlayer p && !p.isInvertedHealAndHarm() && potency > 0)
            Training.exposure(p, MobEffects.HARM.unwrapKey().orElseThrow().location());
    }
}
