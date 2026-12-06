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
import org.lwjgl.openal.AL11;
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
 *  - Manages per-channel OpenAL EFX direct bandpass filter + cave/room EAXREVERB send filter
 *  - Applies real-time blast compressor ducking gain
 */
@Mixin(Channel.class)
public abstract class ChannelAcousticMixin implements DynamicAcousticEngine.AcousticChannel {
    @Shadow @Final private int source;
    @Shadow @Final private AtomicBoolean initialized;

    @Unique @Nullable private DynamicAcousticEngine.SoundPlan fieldkit$plan;
    @Unique private int fieldkit$directFilterId = 0;
    @Unique private int fieldkit$reverbFilterId = 0;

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
    private int fieldkit$ensureDirectFilter() {
        if (!DynamicAcousticEngine.isEfxAvailable()) return 0;
        if (this.fieldkit$directFilterId <= 0) {
            int id = EXTEfx.alGenFilters();
            if (AL10.alGetError() == AL10.AL_NO_ERROR && id > 0) {
                this.fieldkit$directFilterId = id;
            }
        }
        return this.fieldkit$directFilterId;
    }

    @Unique
    private int fieldkit$ensureReverbFilter() {
        if (!DynamicAcousticEngine.isEfxAvailable()) return 0;
        if (this.fieldkit$reverbFilterId <= 0) {
            int id = EXTEfx.alGenFilters();
            if (AL10.alGetError() == AL10.AL_NO_ERROR && id > 0) {
                this.fieldkit$reverbFilterId = id;
            }
        }
        return this.fieldkit$reverbFilterId;
    }

    @Override
    public void fieldkit$applySpatialAndFilter(float liveDuckFactor) {
        if (!this.initialized.get()) return;
        DynamicAcousticEngine.SoundPlan plan = this.fieldkit$plan;
        if (plan == null) {
            if (DynamicAcousticEngine.isEfxAvailable()) {
                if (this.fieldkit$directFilterId > 0) {
                    AL10.alSourcei(this.source, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
                }
                if (this.fieldkit$reverbFilterId > 0) {
                    AL11.alSource3i(this.source, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
                }
            }
            return;
        }
        int directFilter = plan.applyDirectFilter() ? fieldkit$ensureDirectFilter() : 0;
        int reverbFilter = plan.reverbSendGain() > 0.02f ? fieldkit$ensureReverbFilter() : 0;
        DynamicAcousticEngine.applyToOpenAlChannel(
            (Channel) (Object) this, this.source, directFilter, reverbFilter, plan, liveDuckFactor
        );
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
        if (DynamicAcousticEngine.isEfxAvailable()) {
            if (this.fieldkit$directFilterId > 0) {
                AL10.alSourcei(this.source, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
                EXTEfx.alDeleteFilters(this.fieldkit$directFilterId);
                AL10.alGetError();
            }
            if (this.fieldkit$reverbFilterId > 0) {
                AL11.alSource3i(this.source, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
                EXTEfx.alDeleteFilters(this.fieldkit$reverbFilterId);
                AL10.alGetError();
            }
        }
        this.fieldkit$directFilterId = 0;
        this.fieldkit$reverbFilterId = 0;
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
