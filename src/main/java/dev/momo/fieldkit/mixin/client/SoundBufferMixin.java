package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.audio.SoundBuffer;
import dev.momo.fieldkit.client.acoustics.EqBufferCache;
import java.nio.ByteBuffer;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioFormat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Retains a compact copy of static sound PCM bytes (<= 2 MB) before vanilla discards them on upload,
 * allowing zero-latency 6-band Biquad EQ OpenAL buffer caching per headset profile.
 */
@Mixin(SoundBuffer.class)
public abstract class SoundBufferMixin implements EqBufferCache.RawPcmHolder {
    private static final int MAX_RETAIN_BYTES = 2 * 1024 * 1024;

    @Shadow @Final private AudioFormat format;
    @Unique @Nullable private byte[] fieldkit$pcm;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void fieldkit$captureRawPcm(ByteBuffer data, AudioFormat format, CallbackInfo ci) {
        if (data == null || format == null || format.getSampleSizeInBits() != 16) return;
        int len = data.remaining();
        if (len <= 0 || len > MAX_RETAIN_BYTES) return;
        byte[] copy = new byte[len];
        ByteBuffer dup = data.duplicate();
        dup.get(copy);
        this.fieldkit$pcm = copy;
    }

    @Inject(method = "discardAlBuffer", at = @At("HEAD"))
    private void fieldkit$evictCachedEqBuffers(CallbackInfo ci) {
        EqBufferCache.invalidateBuffer((SoundBuffer) (Object) this);
    }

    @Override
    @Nullable
    public byte[] fieldkit$rawPcm() {
        return fieldkit$pcm;
    }

    @Override
    @Nullable
    public AudioFormat fieldkit$rawFormat() {
        return format;
    }
}
