package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.audio.Library;
import dev.momo.fieldkit.client.acoustics.DynamicAcousticEngine;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Main-thread acoustic coordinator inside Minecraft's SoundEngine:
 *  - Plans voxel spatial acoustics (thread-safe on main thread) right as each sound enters a ChannelHandle
 *  - Drives live blast compressor recovery + moving/looping sound updates in tickNonPaused()
 *  - Flushes cached EQ OpenAL buffers on destroy/reload
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineAcousticMixin {
    @Shadow @Final private Library library;
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow private int tickCount;

    @Shadow protected abstract float calculateVolume(SoundInstance sound);

    @Unique private float fieldkit$lastAppliedDuck = 1.0f;

    @Inject(
        method = "play",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
            ordinal = 1,
            shift = At.Shift.AFTER
        )
    )
    private void fieldkit$attachAcousticPlan(SoundInstance sound, CallbackInfo ci) {
        ChannelAccess.ChannelHandle handle = this.instanceToChannel.get(sound);
        if (handle == null) return;

        float vol = this.calculateVolume(sound);
        float atten = sound.getSound() != null
            ? Math.max(sound.getVolume(), 1.0f) * (float) sound.getSound().getAttenuationDistance()
            : 16.0f;
        DynamicAcousticEngine.SoundPlan plan = DynamicAcousticEngine.planSound(sound, vol, atten);
        float duck = DynamicAcousticEngine.liveDuckFactor();
        handle.execute(ch -> {
            if (ch instanceof DynamicAcousticEngine.AcousticChannel ac) {
                ac.fieldkit$setPlan(plan);
                if (plan != null) {
                    ac.fieldkit$applySpatialAndFilter(duck);
                }
            }
        });
    }

    @Inject(method = "tickNonPaused", at = @At("TAIL"))
    private void fieldkit$tickAcoustics(CallbackInfo ci) {
        DynamicAcousticEngine.tickCompressorAndHrtf(this.library);
        if ((this.tickCount % 5) == 0) {
            DynamicAcousticEngine.updateRoomAcoustics();
        }
        if (!DynamicAcousticEngine.isEnabled() || this.instanceToChannel.isEmpty()) return;

        float duck = DynamicAcousticEngine.liveDuckFactor();
        boolean duckChanged = Math.abs(duck - this.fieldkit$lastAppliedDuck) > 0.004f;
        this.fieldkit$lastAppliedDuck = duck;
        boolean reevaluateLoops = (this.tickCount & 3) == 0; // Every 4 ticks (~5 Hz) for looping/moving sounds

        boolean hasTicking = !this.instanceToChannel.isEmpty();
        if (!duckChanged && !reevaluateLoops && !hasTicking) return;

        for (Map.Entry<SoundInstance, ChannelAccess.ChannelHandle> entry : this.instanceToChannel.entrySet()) {
            SoundInstance sound = entry.getKey();
            ChannelAccess.ChannelHandle handle = entry.getValue();
            if (handle == null || handle.isStopped()) continue;

            boolean isTickable = sound instanceof net.minecraft.client.resources.sounds.TickableSoundInstance;
            if (reevaluateLoops && (sound.isLooping() || isTickable)) {
                float vol = this.calculateVolume(sound);
                float atten = sound.getSound() != null
                    ? Math.max(sound.getVolume(), 1.0f) * (float) sound.getSound().getAttenuationDistance()
                    : 16.0f;
                DynamicAcousticEngine.SoundPlan updated = DynamicAcousticEngine.planSound(sound, vol, atten);
                handle.execute(ch -> {
                    if (ch instanceof DynamicAcousticEngine.AcousticChannel ac) {
                        ac.fieldkit$setPlan(updated);
                        if (updated != null) {
                            ac.fieldkit$applySpatialAndFilter(duck);
                        }
                    }
                });
            } else if (isTickable) {
                // Re-apply cached spatial plan every tick so vanilla tickNonPaused doesn't overwrite virtualPos/gain
                handle.execute(ch -> {
                    if (ch instanceof DynamicAcousticEngine.AcousticChannel ac && ac.fieldkit$plan() != null) {
                        ac.fieldkit$applySpatialAndFilter(duck);
                    }
                });
            } else if (duckChanged) {
                handle.execute(ch -> {
                    if (ch instanceof DynamicAcousticEngine.AcousticChannel ac) {
                        ac.fieldkit$updateLiveGain(duck);
                    }
                });
            }
        }
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void fieldkit$onDestroy(CallbackInfo ci) {
        DynamicAcousticEngine.onSoundEngineDestroy();
    }
}
