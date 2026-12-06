package dev.momo.fieldkit.mixin.client;

import com.mojang.blaze3d.audio.Library;
import dev.momo.fieldkit.client.acoustics.DynamicAcousticEngine;
import java.nio.IntBuffer;
import javax.annotation.Nullable;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.ALCapabilities;
import org.lwjgl.openal.SOFTHRTF;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Probes OpenAL Soft capabilities (HRTF, EFX, AL_SOFT_source_spatialize) on device initialization
 * and exposes safe runtime HRTF toggling via alcResetDeviceSOFT without destroying active buffers.
 */
@Mixin(Library.class)
public abstract class LibraryHrtfMixin implements DynamicAcousticEngine.HrtfLibrary {
    @Shadow private long currentDevice;

    @Unique private boolean fieldkit$hrtfSupported;
    @Unique private boolean fieldkit$efxSupported;
    @Unique private boolean fieldkit$spatializeSupported;

    @Inject(method = "init", at = @At("TAIL"))
    private void fieldkit$probeCapabilities(@Nullable String deviceName, boolean initialHrtf, CallbackInfo ci) {
        this.fieldkit$hrtfSupported = false;
        this.fieldkit$efxSupported = false;
        this.fieldkit$spatializeSupported = false;
        if (this.currentDevice == 0L) return;

        try {
            ALCCapabilities alcCaps = ALC.getCapabilities();
            if (alcCaps != null) {
                int numHrtf = ALC10.alcGetInteger(this.currentDevice, SOFTHRTF.ALC_NUM_HRTF_SPECIFIERS_SOFT);
                this.fieldkit$hrtfSupported = alcCaps.ALC_SOFT_HRTF && numHrtf > 0;
                this.fieldkit$efxSupported = alcCaps.ALC_EXT_EFX;
            }
            ALCapabilities alCaps = AL.getCapabilities();
            if (alCaps != null) {
                this.fieldkit$spatializeSupported = alCaps.AL_SOFT_source_spatialize;
            }
        } catch (Throwable ignored) {
            // Gracefully fall back if a non-standard OpenAL driver is used
        }
        DynamicAcousticEngine.onLibraryCapabilities(
            this.fieldkit$efxSupported,
            this.fieldkit$spatializeSupported,
            this.fieldkit$hrtfSupported && initialHrtf
        );
    }

    @Override
    public boolean fieldkit$setHrtfEnabled(boolean enable) {
        if (!this.fieldkit$hrtfSupported || this.currentDevice == 0L) return false;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer attrs = stack.callocInt(5)
                .put(SOFTHRTF.ALC_HRTF_SOFT).put(enable ? ALC10.ALC_TRUE : ALC10.ALC_FALSE)
                .put(SOFTHRTF.ALC_HRTF_ID_SOFT).put(0)
                .put(0)
                .flip();
            return SOFTHRTF.alcResetDeviceSOFT(this.currentDevice, attrs);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override public boolean fieldkit$isHrtfSupported() { return fieldkit$hrtfSupported; }
    @Override public boolean fieldkit$isEfxSupported() { return fieldkit$efxSupported; }
    @Override public boolean fieldkit$isSourceSpatializeSupported() { return fieldkit$spatializeSupported; }
}
