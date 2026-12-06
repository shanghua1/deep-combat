package dev.momo.fieldkit.mixin.client;

import dev.momo.fieldkit.client.acoustics.DynamicAcousticEngine;
import eu.ha3.presencefootsteps.sound.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Unlocks Presence Footsteps' hardcoded 16-block entity scan radius (16.0 / 256.0)
 * to match Deep Combat's active tactical headset metric pickup range (30m bare ears -> 72m ComTac VIII -> 82m Delta Open).
 */
@Mixin(value = SoundEngine.class, remap = false)
public abstract class PresenceFootstepsRangeMixin {

    @ModifyConstant(method = "getTargets", constant = @Constant(doubleValue = 16.0))
    private double fieldkit$expandPfScanRadius(double original) {
        if (!DynamicAcousticEngine.isEnabled()) return original;
        return Math.max(original, DynamicAcousticEngine.activeProfile().frontRange());
    }

    @ModifyConstant(method = "lambda$getTargets$1", constant = @Constant(doubleValue = 256.0))
    private double fieldkit$expandPfScanRadiusSq(double original) {
        if (!DynamicAcousticEngine.isEnabled()) return original;
        double range = Math.max(16.0, DynamicAcousticEngine.activeProfile().frontRange());
        return range * range;
    }
}
