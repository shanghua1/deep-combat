package dev.momo.fieldkit.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobEffectInstance.class)
public interface EffectTimeAccess {
    @Accessor("duration") void fieldkit$duration(int ticks);
    @Accessor("hiddenEffect") MobEffectInstance fieldkit$hidden();
    @Accessor("hiddenEffect") void fieldkit$hidden(MobEffectInstance effect);
}
