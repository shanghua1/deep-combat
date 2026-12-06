package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import dev.momo.fieldkit.client.acoustics.BiquadEqFilter;
import dev.momo.fieldkit.client.acoustics.DynamicAcousticEngine;
import dev.momo.fieldkit.client.acoustics.EqBufferCache;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.EXTEfx;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks OpenAL Channel lifecycle on the audio thread:
 *  - Swaps static SoundBuffers with 6-band Biquad EQ cached buffers (100% preserving 3D HRTF)
 *  - Wraps streaming AudioStreams in live 6-band Biquad EQ streams
 *  - Manages per-channel OpenAL EFX bandpass direct filter + R6 diffracted virtual position
 *  - Applies real-time blast compressor ducking gain
 */
@Mixin(Channel.class)
public abstract class ChannelAcousticMixin implements DynamicAcousticEngine.AcousticChannel {
    @Shadow @Final private int source;
    @Shadow @Final private AtomicBoolean initialized;

    @Unique @Nullable private DynamicAcousticEngine.SoundPlan fieldkit$plan;
    @Unique private int fieldkit$filterId = 0;

    @Override
    public int fieldkit$sourceId() {
        return this.source;
    }

    @Override
    public void fieldkit$setPlan(@Nullable DynamicAcousticEngine.SoundPlan plan) {
        this.fieldkit$plan = plan;
    }

    @Override
    @Nullable
    public DynamicAcousticEngine.SoundPlan fieldkit$plan() {
        return this.fieldkit$plan;
    }

    @Unique
    private int fieldkit$ensureFilter() {
        if (!DynamicAcousticEngine.isEfxAvailable()) return 0;
        if (this.fieldkit$filterId <= 0) {
            int id = EXTEfx.alGenFilters();
            if (AL10.alGetError() == AL10.AL_NO_ERROR && id > 0) {
                this.fieldkit$filterId = id;
            }
        }
        return this.fieldkit$filterId;
    }

    @Override
    public void fieldkit$applySpatialAndFilter(float liveDuckFactor) {
        if (!this.initialized.get()) return;
        DynamicAcousticEngine.SoundPlan plan = this.fieldkit$plan;
        if (plan == null) {
            if (DynamicAcousticEngine.isEfxAvailable() && this.fieldkit$filterId > 0) {
                AL10.alSourcei(this.source, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
            }
            return;
        }
        int filter = plan.applySpatial() ? fieldkit$ensureFilter() : 0;
        DynamicAcousticEngine.applyToOpenAlChannel((Channel) (Object) this, this.source, filter, plan, liveDuckFactor);
    }

    @Override
    public void fieldkit$updateLiveGain(float liveDuckFactor) {
        if (!this.initialized.get()) return;
        DynamicAcousticEngine.SoundPlan plan = this.fieldkit$plan;
        if (plan == null) return;
        AL10.alSourcef(this.source, AL10.AL_GAIN, DynamicAcousticEngine.computeDuckedGain(plan, liveDuckFactor));
    }

    @Override
    public void fieldkit$cleanupFilter() {
        if (this.fieldkit$filterId > 0) {
            if (DynamicAcousticEngine.isEfxAvailable()) {
                AL10.alSourcei(this.source, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
                EXTEfx.alDeleteFilters(this.fieldkit$filterId);
                AL10.alGetError();
            }
            this.fieldkit$filterId = 0;
        }
        this.fieldkit$plan = null;
    }

    @Inject(method = "attachStaticBuffer", at = @At("HEAD"), cancellable = true)
    private void fieldkit$attachEqBuffer(SoundBuffer buffer, CallbackInfo ci) {
        DynamicAcousticEngine.SoundPlan plan = this.fieldkit$plan;
        if (plan != null && plan.applyEq() && this.initialized.get()) {
            int eqAlBuf = EqBufferCache.getOrCreate(plan.profile(), buffer);
            if (eqAlBuf > 0) {
                AL10.alSourcei(this.source, AL10.AL_BUFFER, eqAlBuf);
                ci.cancel();
            }
        }
    }

    @ModifyVariable(method = "attachBufferStream", at = @At("HEAD"), argsOnly = true)
    private AudioStream fieldkit$wrapEqStream(AudioStream stream) {
        DynamicAcousticEngine.SoundPlan plan = this.fieldkit$plan;
        if (plan != null && plan.applyEq() && stream != null) {
            return new BiquadEqFilter.EqAudioStream(stream, plan.profile().eqBands());
        }
        return stream;
    }

    @Inject(method = "play", at = @At("HEAD"))
    private void fieldkit$applyBeforePlay(CallbackInfo ci) {
        fieldkit$applySpatialAndFilter(DynamicAcousticEngine.liveDuckFactor());
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void fieldkit$onDestroy(CallbackInfo ci) {
        fieldkit$cleanupFilter();
    }
}
