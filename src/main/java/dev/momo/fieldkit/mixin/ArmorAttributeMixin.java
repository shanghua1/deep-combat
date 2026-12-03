package dev.momo.fieldkit.mixin;

import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(Attributes.class)
public abstract class ArmorAttributeMixin {
    @ModifyConstant(method = "<clinit>", constant = @Constant(doubleValue = 30.0))
    private static double fieldkit$armorLimit(double original) {
        return 64.0;
    }
}
