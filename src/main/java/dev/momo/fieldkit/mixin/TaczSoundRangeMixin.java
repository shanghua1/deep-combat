package dev.momo.fieldkit.mixin;

import com.tacz.guns.sound.SoundManager;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Expands TaCZ tactical mechanical sounds (reloads, bolt cycles, draws, fire-select, suppressed shots)
 * to cover headset metric hearing ranges; client-side DynamicAcousticEngine enforces exact per-headset
 * frontal-cone & spatial attenuation.
 */
@Mixin(value = SoundManager.class, remap = false)
public abstract class TaczSoundRangeMixin {

    @ModifyVariable(method = "sendSoundToNearby", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static int fieldkit$expandTaczHearingDistance(int distance) {
        if (distance >= 88) return distance;
        int cap = Math.min(96, (int) Math.ceil(AcousticProfile.maxBroadcastRange() + 6.0));
        return Math.max(distance, cap);
    }
}
