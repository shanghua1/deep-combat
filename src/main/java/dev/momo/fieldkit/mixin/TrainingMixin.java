package dev.momo.fieldkit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.momo.fieldkit.skill.Skill;
import dev.momo.fieldkit.skill.Training;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class TrainingMixin {
    @WrapOperation(method="heal", at=@At(value="INVOKE", target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void fieldkit$healing(LivingEntity entity, float value, Operation<Void> original) {
        float before = entity.getHealth();
        original.call(entity, value);
        if (entity instanceof ServerPlayer p) Training.healed(p, p.getHealth() - before);
    }
    @ModifyVariable(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at=@At("HEAD"), argsOnly=true)
    private MobEffectInstance fieldkit$metabolism(MobEffectInstance effect) {
        if (!((Object)this instanceof ServerPlayer p) || !Training.harmful(effect) || effect.getEffect().value().isInstantenous()) return effect;
        int level = Training.level(p, Skill.METABOLISM);
        return level == 0 ? effect : fieldkit$shorten(effect, level);
    }
    @Unique private static MobEffectInstance fieldkit$shorten(MobEffectInstance effect, int level) {
        var copy = new MobEffectInstance(effect);
        var access = (EffectTimeAccess)(Object)copy;
        if (!effect.isInfiniteDuration() && effect.getDuration() > 0)
            access.fieldkit$duration(Math.max(1, (int)Math.round(effect.getDuration() * (1 - level * .005))));
        var hidden = ((EffectTimeAccess)(Object)effect).fieldkit$hidden();
        if (hidden != null) access.fieldkit$hidden(fieldkit$shorten(hidden, level));
        return copy;
    }
    @Inject(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at=@At("RETURN"))
    private void fieldkit$recordEffect(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && (Object)this instanceof ServerPlayer p && Training.harmful(effect))
            Training.exposure(p, effect.getEffect().unwrapKey().orElseThrow().location());
    }
}
