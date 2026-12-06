package dev.momo.fieldkit.client.acoustics;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import com.tacz.guns.client.sound.GunSoundInstance;
import dev.momo.fieldkit.acoustics.AcousticProfile;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.EXTEfx;
import org.lwjgl.openal.SOFTSourceSpatialize;

/**
 * Core client-side tactical acoustics engine:
 *  - Tarkov-style metric hearing range + 150-degree frontal pickup cone + physical inverse-distance roll-off
 *  - Pure-Java 6-band Biquad EQ (applied in PCM before spatialization -> 100% HRTF intact)
 *  - Rainbow Six Siege voxel portal diffraction + material occlusion + vertical floor timbre
 *  - Real-time OpenAL EFX EAXREVERB cave/room echo (14-ray geometry probe, auto-yields to SPR)
 *  - Active hearing protection: true dB gunshot clipping + high-transient low-pass + Attack/Release ducking
 *  - Strong active ambient noise cancellation (water/lava/fire/rain/wind)
 */
public final class DynamicAcousticEngine {
    public enum SoundKind { TACTICAL, AMBIENT, BLAST, SELF_STEP, IGNORED }

    /** Immutable per-sound snapshot computed safely on the client main thread and applied on the audio thread. */
    public record SoundPlan(
        AcousticProfile profile,
        SoundKind kind,
        boolean applyEq,
        boolean applyDirectFilter,
        Vec3 virtualPos,
        float baseGain,          // Final target gain before live blast ducking
        float maxDistance,       // Effective max distance
        float filterGain,
        float filterGainLF,
        float filterGainHF,
        float reverbSendGain,    // 0.0 (outdoors/dry) .. 1.0 (cave/room echo send)
        float reverbSendHF,      // HF brightness of reverb tail
        boolean isPositioned,
        float rawDistance,
        float effectiveOcclusion,
        boolean portalDiffracted,
        boolean inFrontalCone
    ) {}

    public interface AcousticChannel {
        int fieldkit$sourceId();
        void fieldkit$setPlan(@Nullable SoundPlan plan);
        @Nullable SoundPlan fieldkit$plan();
        void fieldkit$applySpatialAndFilter(float liveDuckFactor);
        void fieldkit$updateLiveGain(float liveDuckFactor);
        void fieldkit$cleanupFilter();
    }

    public interface HrtfLibrary {
        boolean fieldkit$setHrtfEnabled(boolean enable);
        boolean fieldkit$isHrtfSupported();
        boolean fieldkit$isEfxSupported();
        boolean fieldkit$isSourceSpatializeSupported();
    }

    private static volatile boolean enabled = true;
    private static volatile boolean autoHrtf = true;
    private static volatile boolean enablePortalDiffraction = true;
    private static volatile boolean debugHud = false;
    @Nullable
    private static volatile AcousticProfile presetOverride = null;

    private static final boolean SPR_LOADED = ModList.get().isLoaded("sound_physics_remastered");

    // Capabilities probed on Library.init()
    private static volatile boolean efxAvailable = false;
    private static volatile boolean spatializeAvailable = false;
    private static volatile boolean hrtfActive = false;
    private static boolean lastDesiredHrtf = false;
    private static boolean hrtfInitialized = false;

    // Dual OpenAL EFX EAXREVERB slots (audio thread only):
    //  - roomSlotId: crisp room/cave reflections for footsteps, reloads, doors (never muddy)
    //  - blastSlotId: thunderous long-tail cavern/valley rolling echo with slapback for gunshots & explosions!
    private static int roomEffectId = 0;
    private static int roomSlotId = 0;
    private static int blastEffectId = 0;
    private static int blastSlotId = 0;
    private static volatile VoxelSpatialSolver.RoomAcoustics currentRoom = VoxelSpatialSolver.RoomAcoustics.OUTDOORS;
    private static volatile boolean reverbDirty = true;

    // Real-time blast compressor state (Attack/Release envelope)
    private static volatile float currentDuckFactor = 1.0f;
    private static long lastTickNanos = System.nanoTime();

    // Telemetry for /dc_audio status & debug actionbar
    private static volatile String lastTelemetry = "暂无近期声源";

    private DynamicAcousticEngine() {}

    public static void configure(boolean enableAcoustics, boolean enableAutoHrtf, boolean enableDiffraction) {
        enabled = enableAcoustics;
        autoHrtf = enableAutoHrtf;
        enablePortalDiffraction = enableDiffraction;
    }

    public static boolean isEnabled() { return enabled; }
    public static boolean isSprLoaded() { return SPR_LOADED; }
    public static boolean isEfxAvailable() { return efxAvailable; }
    public static boolean isHrtfActive() { return hrtfActive; }
    public static boolean isDebugHud() { return debugHud; }
    public static void setDebugHud(boolean on) { debugHud = on; }
    public static String lastTelemetry() { return lastTelemetry; }
    public static VoxelSpatialSolver.RoomAcoustics currentRoom() { return currentRoom; }

    public static void setPresetOverride(@Nullable AcousticProfile profile) {
        presetOverride = profile;
        currentDuckFactor = 1.0f;
        reverbDirty = true;
    }

    @Nullable
    public static AcousticProfile presetOverride() { return presetOverride; }

    public static AcousticProfile activeProfile() {
        AcousticProfile ov = presetOverride;
        if (ov != null) return ov;
        Minecraft mc = Minecraft.getInstance();
        return AcousticProfile.forPlayer(mc.player);
    }

    public static void onLibraryCapabilities(boolean efx, boolean spatialize, boolean initialHrtf) {
        efxAvailable = efx;
        spatializeAvailable = spatialize;
        hrtfActive = initialHrtf;
        hrtfInitialized = false;
        reverbDirty = true;
        roomEffectId = 0;
        roomSlotId = 0;
        blastEffectId = 0;
        blastSlotId = 0;
    }

    public static void onSoundEngineDestroy() {
        EqBufferCache.clearAll();
        currentDuckFactor = 1.0f;
        hrtfInitialized = false;
        roomEffectId = 0;
        roomSlotId = 0;
        blastEffectId = 0;
        blastSlotId = 0;
        reverbDirty = true;
    }

    /** Called on client main thread every ~5 ticks to refresh cave/room reverb geometry. */
    public static void updateRoomAcoustics() {
        if (!enabled || SPR_LOADED) {
            currentRoom = VoxelSpatialSolver.RoomAcoustics.OUTDOORS;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            currentRoom = VoxelSpatialSolver.RoomAcoustics.OUTDOORS;
            return;
        }
        VoxelSpatialSolver.RoomAcoustics next = VoxelSpatialSolver.solveRoomAcoustics(mc.level, mc.player.getEyePosition());
        VoxelSpatialSolver.RoomAcoustics prev = currentRoom;
        // Smooth transition so walking into a cave feels organic instead of abrupt
        float s = 0.42f;
        currentRoom = new VoxelSpatialSolver.RoomAcoustics(
            Mth.lerp(s, prev.enclosure(), next.enclosure()),
            Mth.lerp(s, prev.reflectivity(), next.reflectivity()),
            Mth.lerp(s, prev.meanRadius(), next.meanRadius()),
            Mth.lerp(s, prev.decayTime(), next.decayTime()),
            Mth.lerp(s, prev.decayHfRatio(), next.decayHfRatio()),
            Mth.lerp(s, prev.reflectionsGain(), next.reflectionsGain()),
            Mth.lerp(s, prev.lateReverbGain(), next.lateReverbGain()),
            Mth.lerp(s, prev.wetLevel(), next.wetLevel()),
            next.label()
        );
        reverbDirty = true;
    }

    private static int[] allocReverbPair() {
        AL10.alGetError();
        int eff = EXTEfx.alGenEffects();
        int slot = EXTEfx.alGenAuxiliaryEffectSlots();
        if (AL10.alGetError() != AL10.AL_NO_ERROR || eff <= 0 || slot <= 0) {
            if (eff > 0) EXTEfx.alDeleteEffects(eff);
            if (slot > 0) EXTEfx.alDeleteAuxiliaryEffectSlots(slot);
            AL10.alGetError();
            return new int[]{0, 0};
        }
        EXTEfx.alEffecti(eff, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_EAXREVERB);
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            EXTEfx.alEffecti(eff, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
        }
        EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, eff);
        AL10.alGetError();
        return new int[]{eff, slot};
    }

    /** Called strictly on the OpenAL audio thread to allocate/update the dual EAXREVERB slots. */
    public static int syncReverbSlotOnAudioThread(boolean forBlast) {
        if (!efxAvailable || SPR_LOADED || !enabled) return 0;
        if (roomEffectId <= 0 || roomSlotId <= 0) {
            int[] pair = allocReverbPair();
            roomEffectId = pair[0];
            roomSlotId = pair[1];
            reverbDirty = true;
        }
        if (blastEffectId <= 0 || blastSlotId <= 0) {
            int[] pair = allocReverbPair();
            blastEffectId = pair[0];
            blastSlotId = pair[1];
            reverbDirty = true;
        }
        if (roomSlotId <= 0) return 0;

        if (reverbDirty) {
            reverbDirty = false;
            VoxelSpatialSolver.RoomAcoustics r = currentRoom;
            AcousticProfile profile = activeProfile();
            boolean hasAnc = profile.ambientScale() < 0.55f;

            // 1) Room slot (footsteps, reloads, doors, voices): punchy, distinct cave/room bounce without mud
            float roomDecay = Mth.clamp(r.decayTime() * (hasAnc ? 0.78f : 1.0f), 0.20f, 3.0f);
            configureReverbEffect(
                roomEffectId, roomSlotId,
                Mth.clamp(0.55f + r.reflectivity() * 0.42f, 0.2f, 1.0f),
                Mth.clamp(0.65f + r.enclosure() * 0.32f, 0.2f, 1.0f),
                0.96f, // Full bus headroom — per-sound send filter controls exact wet mix (no double attenuation!)
                Mth.clamp(0.45f + r.reflectivity() * 0.48f, 0.25f, 0.94f),
                hasAnc ? 0.55f : 0.90f,
                roomDecay,
                Mth.clamp(r.decayHfRatio(), 0.30f, 1.25f),
                Mth.clamp(r.reflectionsGain(), 0.0f, 2.4f),
                Mth.clamp(r.meanRadius() * 0.0055f, 0.005f, 0.12f),
                Mth.clamp(r.lateReverbGain(), 0.0f, 3.2f),
                Mth.clamp(r.meanRadius() * 0.0085f, 0.012f, 0.095f),
                Mth.clamp(0.09f + r.meanRadius() * 0.007f, 0.075f, 0.24f),
                r.enclosure() > 0.55f ? Mth.clamp(r.reflectivity() * 0.38f, 0.0f, 0.45f) : 0.0f
            );

            // 2) Heavy Blast Tail slot (AWM, rifles, TNT, explosions):
            //    In stone caves -> massive 3.6-5.6s thunderous rolling echo + cavern slapback!
            //    Outdoors -> crisp 1.45s open valley gunshot tail so rifles still feel powerful!
            if (blastEffectId > 0 && blastSlotId > 0) {
                boolean enclosed = r.enclosure() >= 0.34f;
                float ancTailTrim = hasAnc ? 0.62f : 1.0f;
                float blastDecay = enclosed
                    ? Mth.clamp((1.95f + r.meanRadius() * 0.22f) * (0.65f + r.reflectivity() * 0.85f) * ancTailTrim, 1.2f, 5.8f)
                    : Mth.clamp(1.45f * ancTailTrim, 0.7f, 1.6f);
                float blastRefl = enclosed
                    ? Mth.clamp((1.45f + r.reflectivity() * 1.45f) * (hasAnc ? 0.72f : 1.0f), 0.4f, 3.05f)
                    : 0.45f;
                float blastLate = enclosed
                    ? Mth.clamp((2.20f + r.reflectivity() * 2.80f) * Mth.clamp(r.meanRadius() / 6.0f, 0.75f, 1.45f) * (hasAnc ? 0.60f : 1.0f), 0.8f, 6.2f)
                    : (hasAnc ? 0.45f : 0.95f);
                float echoTime = enclosed
                    ? Mth.clamp(0.115f + r.meanRadius() * 0.0085f, 0.09f, 0.245f)
                    : 0.19f;
                float echoDepth = enclosed
                    ? Mth.clamp(0.32f + r.reflectivity() * 0.46f * (hasAnc ? 0.65f : 1.0f), 0.0f, 0.82f)
                    : 0.16f;

                configureReverbEffect(
                    blastEffectId, blastSlotId,
                    enclosed ? 0.92f : 0.60f,
                    enclosed ? 0.82f : 0.75f,
                    1.00f,
                    enclosed ? Mth.clamp(0.58f + r.reflectivity() * 0.38f, 0.40f, 0.96f) : 0.55f,
                    hasAnc ? 0.52f : 1.00f, // Full chest-thumping bass resonance when bare-eared!
                    blastDecay,
                    enclosed ? Mth.clamp(0.65f + r.reflectivity() * 0.45f, 0.45f, 1.20f) : 0.42f,
                    blastRefl,
                    enclosed ? Mth.clamp(r.meanRadius() * 0.008f, 0.012f, 0.18f) : 0.06f,
                    blastLate,
                    enclosed ? Mth.clamp(0.025f + r.meanRadius() * 0.0045f, 0.02f, 0.095f) : 0.045f,
                    echoTime,
                    echoDepth
                );
            }
        }
        return (forBlast && blastSlotId > 0) ? blastSlotId : roomSlotId;
    }

    private static void configureReverbEffect(
        int eff, int slot,
        float density, float diffusion, float gain, float gainHf, float gainLf,
        float decay, float decayHfRatio, float reflGain, float reflDelay,
        float lateGain, float lateDelay, float echoTime, float echoDepth
    ) {
        int type = EXTEfx.alGetEffecti(eff, EXTEfx.AL_EFFECT_TYPE);
        if (type == EXTEfx.AL_EFFECT_EAXREVERB) {
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_DENSITY, density);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_DIFFUSION, diffusion);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_GAIN, gain);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_GAINHF, gainHf);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_GAINLF, gainLf);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_DECAY_TIME, decay);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_DECAY_HFRATIO, decayHfRatio);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_DECAY_LFRATIO, 1.12f);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_REFLECTIONS_GAIN, reflGain);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_REFLECTIONS_DELAY, reflDelay);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_LATE_REVERB_GAIN, lateGain);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_LATE_REVERB_DELAY, lateDelay);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_ECHO_TIME, echoTime);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_ECHO_DEPTH, echoDepth);
            EXTEfx.alEffectf(eff, EXTEfx.AL_EAXREVERB_AIR_ABSORPTION_GAINHF, 0.992f);
        } else {
            EXTEfx.alEffectf(eff, EXTEfx.AL_REVERB_GAIN, gain);
            EXTEfx.alEffectf(eff, EXTEfx.AL_REVERB_DECAY_TIME, decay);
            EXTEfx.alEffectf(eff, EXTEfx.AL_REVERB_DECAY_HFRATIO, decayHfRatio);
            EXTEfx.alEffectf(eff, EXTEfx.AL_REVERB_REFLECTIONS_GAIN, Math.min(reflGain, 3.16f));
            EXTEfx.alEffectf(eff, EXTEfx.AL_REVERB_LATE_REVERB_GAIN, Math.min(lateGain, 10.0f));
        }
        EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, eff);
        AL10.alGetError();
    }

    /** Called every client audio tick (~20 Hz) to recover the dynamic blast compressor and sync HRTF. */
    public static void tickCompressorAndHrtf(@Nullable Library library) {
        long now = System.nanoTime();
        float dt = Mth.clamp((now - lastTickNanos) / 1_000_000_000.0f, 0.005f, 0.25f);
        lastTickNanos = now;

        AcousticProfile profile = activeProfile();

        // Smooth exponential compressor recovery (Release)
        if (currentDuckFactor < 0.999f) {
            float release = Math.max(0.08f, profile.releaseSeconds());
            float alpha = 1.0f - (float) Math.exp(-dt * (3.2f / release));
            currentDuckFactor = Mth.lerp(alpha, currentDuckFactor, 1.0f);
            if (currentDuckFactor > 0.996f) currentDuckFactor = 1.0f;
        }

        // Auto-toggle OpenAL Soft HRTF when wearing a headset
        if (enabled && library instanceof HrtfLibrary hrtfLib && hrtfLib.fieldkit$isHrtfSupported()) {
            Minecraft mc = Minecraft.getInstance();
            boolean userWantsHrtf = mc.options.directionalAudio().get();
            boolean desired = userWantsHrtf || (autoHrtf && mc.player != null && (profile.forceHrtf() || profile != AcousticProfile.NAKED));
            if (!hrtfInitialized || desired != lastDesiredHrtf) {
                hrtfInitialized = true;
                lastDesiredHrtf = desired;
                if (hrtfLib.fieldkit$setHrtfEnabled(desired)) {
                    hrtfActive = desired;
                }
            }
        }
    }

    public static float liveDuckFactor() {
        return currentDuckFactor;
    }

    /**
     * Thread-safe main-thread planner called inside SoundEngine.play() before audio thread dispatch.
     */
    @Nullable
    public static SoundPlan planSound(SoundInstance sound, float vanillaVolume, float vanillaAttenuation) {
        if (!enabled || sound == null) return null;
        SoundSource src = sound.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.MUSIC || src == SoundSource.RECORDS || src == SoundSource.VOICE) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return null;

        AcousticProfile profile = activeProfile();
        String path = resolveSoundPath(sound);
        boolean isTaczGun = sound instanceof GunSoundInstance;
        boolean relative = sound.isRelative();
        boolean positioned = !relative && sound.getAttenuation() != SoundInstance.Attenuation.NONE;

        Vec3 eye = player.getEyePosition();
        Vec3 pos = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        double dist = positioned ? eye.distanceTo(pos) : (isTaczGun && !relative ? eye.distanceTo(pos) : 0.0);

        SoundKind kind = classify(sound, src, path, isTaczGun, positioned, dist);
        if (kind == SoundKind.IGNORED) return null;
        boolean isFoliage = isFoliageRustle(path);

        // 1) Dynamic Blast Compressor trigger (catches BOTH own TaCZ gunshots AND nearby explosions/shots!)
        if (kind == SoundKind.BLAST) {
            boolean loudEnough = !positioned || dist < 26.0 || vanillaVolume >= 0.85f;
            if (loudEnough && profile.releaseSeconds() > 0.01f) {
                float proximity = positioned ? Mth.clamp(1.0f - (float) (dist / 28.0), 0.30f, 1.0f) : 1.0f;
                float targetDuck = Mth.lerp(proximity, 1.0f, profile.duckFloor());
                currentDuckFactor = Math.min(currentDuckFactor, targetDuck);
            }
        }

        // 2) Spatial solver (R6 portal diffraction + material occlusion + vertical elevation)
        VoxelSpatialSolver.Result spatial;
        boolean runSpatial = positioned && !SPR_LOADED && kind != SoundKind.SELF_STEP && dist >= 1.25;
        if (runSpatial) {
            boolean allowDiffraction = enablePortalDiffraction && (kind == SoundKind.TACTICAL || kind == SoundKind.BLAST);
            spatial = VoxelSpatialSolver.solve(mc.level, eye, pos, allowDiffraction);
        } else {
            spatial = VoxelSpatialSolver.Result.clear(pos, (float) dist);
        }

        // 3) Tarkov-style 150° Frontal Cone + Real Physical Inverse-Distance Attenuation Curve
        float effectiveMaxDist = vanillaAttenuation;
        float distanceGain = 1.0f;
        boolean inFrontalCone = true;

        if (positioned) {
            Vec3 look = player.getLookAngle();
            Vec3 toVirtual = spatial.virtualPos().subtract(eye);
            double vLen = toVirtual.length();
            float angleDeg = 0.0f;
            if (vLen > 0.2) {
                double dot = Mth.clamp(look.dot(toVirtual.scale(1.0 / vLen)), -1.0, 1.0);
                angleDeg = (float) Math.toDegrees(Math.acos(dot));
            }
            inFrontalCone = angleDeg <= profile.coneHalfAngleDeg();

            float coneBlend = angleDeg <= profile.coneHalfAngleDeg()
                ? 0.0f
                : Mth.clamp((angleDeg - profile.coneHalfAngleDeg()) / Math.max(10.0f, 180.0f - profile.coneHalfAngleDeg()), 0.0f, 1.0f);
            float coneRange = Mth.lerp(coneBlend * coneBlend * (3.0f - 2.0f * coneBlend), profile.frontRange(), profile.rearRange());

            float falloffK = profile.distanceFalloff();
            if (kind == SoundKind.BLAST) {
                effectiveMaxDist = Math.max(vanillaAttenuation, coneRange * 1.45f);
                falloffK *= 0.65f;
            } else if (kind == SoundKind.TACTICAL) {
                effectiveMaxDist = Math.max(vanillaAttenuation, isFoliage ? coneRange * 1.08f : coneRange);
                if (isFoliage) falloffK *= 0.82f;
            } else if (kind == SoundKind.AMBIENT) {
                // Continuous cave water/lava/fire stays localized (~16m) instead of flooding the whole cavern!
                effectiveMaxDist = Math.min(Math.max(vanillaAttenuation, 16.0f), 22.0f);
                falloffK = 0.34f;
            }

            float acousticDist = spatial.acousticPathDist();
            if (acousticDist >= effectiveMaxDist) {
                distanceGain = 0.0f;
            } else {
                // True inverse-distance law: near sounds pop, mid sounds separate cleanly, far sounds whisper!
                float d = Math.max(0.0f, acousticDist - 2.0f);
                float inv = 1.0f / (1.0f + d * falloffK);
                // Smooth fade-out tail across the last 35% of maxDist -> ZERO sudden cutoff!
                float tailStart = effectiveMaxDist * 0.65f;
                float tail = acousticDist <= tailStart
                    ? 1.0f
                    : (float) Math.pow(Mth.clamp(1.0f - (acousticDist - tailStart) / Math.max(1.0f, effectiveMaxDist - tailStart), 0.0f, 1.0f), 1.65);
                distanceGain = inv * tail;
            }
        }

        // 4) Category gain + prominent Tarkov-style foliage/bush rustle boost + Active Hearing Protection / ANC
        float categoryScale = switch (kind) {
            case TACTICAL -> isFoliage ? profile.tacticalGain() * 2.45f : profile.tacticalGain();
            case AMBIENT -> profile.ambientScale();
            case SELF_STEP -> isFoliage ? Math.max(1.0f, profile.tacticalGain()) * 2.15f : profile.selfStepScale();
            case BLAST -> profile.blastCeiling();
            default -> 1.0f;
        };

        float baseGain = vanillaVolume * categoryScale * distanceGain;
        float filterGain = spatial.filterGain();
        float filterGainLF = spatial.filterGainLF();
        float filterGainHF = spatial.filterGainHF();
        boolean applyDirectFilter = runSpatial;
        // Skip footstep-boosting 6-band EQ on BLAST channels when ANC is clipping them,
        // so +4.2dB upper-mid footstep boost never fights active gunshot suppression!
        boolean applyEq = profile.hasEq() && !(kind == SoundKind.BLAST && profile.blastCeiling() < 0.85f);

        if (kind == SoundKind.BLAST) {
            baseGain = Math.min(baseGain, profile.blastCeiling());
            if (profile.blastCeiling() < 0.90f) {
                // Active hearing protection transient limiter: crushes harsh high-frequency gunshot crack
                // into a tight, controlled electronic pop!
                float clipStrength = Mth.clamp((0.90f - profile.blastCeiling()) / 0.65f, 0.0f, 1.0f);
                filterGainHF *= Mth.lerp(clipStrength, 1.0f, 0.36f);
                filterGainLF *= Mth.lerp(clipStrength, 1.0f, 0.78f);
                applyDirectFilter = true;
            }
        } else if (kind == SoundKind.AMBIENT && profile.ambientScale() < 0.65f) {
            // Active Noise Cancellation on water/lava/wind/rain: dampens low rumble + high hiss cleanly!
            float anc = Mth.clamp((0.65f - profile.ambientScale()) / 0.50f, 0.0f, 1.0f);
            filterGainLF *= Mth.lerp(anc, 1.0f, 0.42f);
            filterGainHF *= Mth.lerp(anc, 1.0f, 0.55f);
            applyDirectFilter = true;
        } else {
            baseGain = Mth.clamp(baseGain, 0.0f, isFoliage ? 1.55f : 1.35f);
        }

        if (applyDirectFilter && !efxAvailable) {
            baseGain *= filterGain;
        }

        // 5) Cave / Room EAX Reverb Send (dual-slot: BLAST gets massive cavern tail + outdoor valley tail!)
        float reverbSend = 0.0f;
        float reverbHF = 0.88f;
        if (!SPR_LOADED && efxAvailable) {
            VoxelSpatialSolver.RoomAcoustics room = currentRoom;
            if (kind == SoundKind.BLAST) {
                // Bare ears in a cave -> FULL 100% booming cavern tail; ANC headset -> tighter controlled tail!
                float ancScale = profile.blastCeiling() < 0.90f
                    ? Mth.lerp(Mth.clamp((0.90f - profile.blastCeiling()) / 0.65f, 0.0f, 1.0f), 1.0f, 0.68f)
                    : 1.0f;
                if (room.enclosure() >= 0.34f) {
                    reverbSend = Mth.clamp((0.58f + room.wetLevel() * 0.55f) * ancScale, 0.30f, 1.0f);
                    reverbHF = Mth.clamp(0.55f + room.reflectivity() * 0.42f, 0.40f, 0.98f);
                } else {
                    // Subtle realistic outdoor valley crack tail for rifles & explosions
                    reverbSend = Mth.clamp(0.32f * ancScale, 0.14f, 0.35f);
                    reverbHF = 0.58f;
                }
            } else if (room.wetLevel() > 0.04f) {
                float kindSend = switch (kind) {
                    case TACTICAL -> 0.56f;  // Crisp spatial reflections on footsteps & reloads
                    case SELF_STEP -> 0.36f; // Audible natural cave boot echo
                    case AMBIENT -> 0.24f;   // Gentle cave ambience body
                    default -> 0.0f;
                };
                float distBoost = positioned ? Mth.clamp(0.85f + (float) (dist / 24.0), 0.85f, 1.35f) : 1.0f;
                reverbSend = Mth.clamp(room.wetLevel() * kindSend * distBoost, 0.0f, 0.88f);
                reverbHF = Mth.clamp(filterGainHF * 0.85f + 0.15f, 0.22f, 0.95f);
            }
        }

        // Update optional debug telemetry
        if ((kind == SoundKind.TACTICAL || kind == SoundKind.BLAST || kind == SoundKind.AMBIENT) && (dist >= 1.5 || isTaczGun)) {
            String dirTag = positioned ? (inFrontalCone ? "前向" : "侧后") : "自身";
            String diffTag = SPR_LOADED ? "SPR" : (spatial.portalDiffracted() ? "门洞绕射" : (spatial.effectiveOcclusion() > 0.15f ? "穿墙" : "直达"));
            lastTelemetry = String.format(
                Locale.ROOT,
                "[%s/%s] %s | %.1fm (%s) 音量%.0f%% | %s 遮挡%.0f%% | 回音%.0f%%(%s)",
                profile.id(), kind.name(), shortName(path), dist, dirTag,
                baseGain * 100f, diffTag, spatial.effectiveOcclusion() * 100f,
                reverbSend * 100f, currentRoom.label()
            );
            if (debugHud) {
                player.displayClientMessage(Component.literal("§b[声学] §f" + lastTelemetry), true);
            }
        }

        return new SoundPlan(
            profile,
            kind,
            applyEq,
            applyDirectFilter,
            spatial.virtualPos(),
            baseGain,
            effectiveMaxDist,
            filterGain,
            filterGainLF,
            filterGainHF,
            reverbSend,
            reverbHF,
            positioned,
            (float) dist,
            spatial.effectiveOcclusion(),
            spatial.portalDiffracted(),
            inFrontalCone
        );
    }

    /** Applies OpenAL virtual position, attenuation, spatialization, direct filter, and cave reverb send on audio thread. */
    public static void applyToOpenAlChannel(
        Channel channel, int sourceId, int directFilterId, int reverbFilterId, SoundPlan plan, float liveDuck
    ) {
        if (sourceId <= 0 || plan == null) return;

        // 1) Force 3D spatialization even for stereo sound files
        if (plan.isPositioned() && spatializeAvailable) {
            AL10.alSourcei(sourceId, SOFTSourceSpatialize.AL_SOURCE_SPATIALIZE_SOFT, AL10.AL_TRUE);
        }

        // 2) Virtual position (bent to doorway/corridor corner when R6 portal diffraction triggers)
        if (plan.isPositioned()) {
            Vec3 vp = plan.virtualPos();
            AL10.alSource3f(sourceId, AL10.AL_POSITION, (float) vp.x, (float) vp.y, (float) vp.z);
            AL10.alSourcef(sourceId, AL10.AL_ROLLOFF_FACTOR, 0.0f);
            AL10.alSourcef(sourceId, AL10.AL_MAX_DISTANCE, Math.max(256.0f, plan.maxDistance() * 2.0f));
            AL10.alSourcef(sourceId, AL10.AL_REFERENCE_DISTANCE, 1.0f);
        }

        // 3) Live volume with active compressor ducking
        float finalGain = computeDuckedGain(plan, liveDuck);
        AL10.alSourcef(sourceId, AL10.AL_GAIN, finalGain);

        // 4) Hardware OpenAL EFX Direct Bandpass Filter (preserves 100% 3D HRTF)
        if (efxAvailable) {
            if (plan.applyDirectFilter() && directFilterId > 0) {
                EXTEfx.alFilteri(directFilterId, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_BANDPASS);
                EXTEfx.alFilterf(directFilterId, EXTEfx.AL_BANDPASS_GAIN, Mth.clamp(plan.filterGain(), 0.05f, 1.0f));
                EXTEfx.alFilterf(directFilterId, EXTEfx.AL_BANDPASS_GAINLF, Mth.clamp(plan.filterGainLF(), 0.05f, 1.0f));
                EXTEfx.alFilterf(directFilterId, EXTEfx.AL_BANDPASS_GAINHF, Mth.clamp(plan.filterGainHF(), 0.03f, 1.0f));
                AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, directFilterId);
            } else {
                AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
            }

            // 5) Hardware OpenAL EFX Cave/Room EAXREVERB Auxiliary Send (dual-slot: BLAST uses heavy cavern tail!)
            boolean isBlast = plan.kind() == SoundKind.BLAST;
            int slotId = plan.reverbSendGain() > 0.02f ? syncReverbSlotOnAudioThread(isBlast) : 0;
            if (slotId > 0 && reverbFilterId > 0) {
                EXTEfx.alFilteri(reverbFilterId, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
                EXTEfx.alFilterf(reverbFilterId, EXTEfx.AL_LOWPASS_GAIN, Mth.clamp(plan.reverbSendGain(), 0.0f, 1.0f));
                EXTEfx.alFilterf(reverbFilterId, EXTEfx.AL_LOWPASS_GAINHF, Mth.clamp(plan.reverbSendHF(), 0.08f, 1.0f));
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, slotId, 0, reverbFilterId);
            } else {
                AL11.alSource3i(sourceId, EXTEfx.AL_AUXILIARY_SEND_FILTER, EXTEfx.AL_EFFECTSLOT_NULL, 0, EXTEfx.AL_FILTER_NULL);
            }
        }
        AL10.alGetError();
    }

    public static float computeDuckedGain(SoundPlan plan, float liveDuck) {
        if (plan.kind() == SoundKind.BLAST) {
            return Mth.clamp(plan.baseGain(), 0.0f, 1.5f);
        }
        return Mth.clamp(plan.baseGain() * liveDuck, 0.0f, 1.55f);
    }

    private static boolean isFoliageRustle(String path) {
        return path.contains("brush_through")
            || path.contains("leaves_through")
            || path.contains("grass_wander")
            || path.contains("sweet_berry_bush")
            || path.contains("azalea_leaves")
            || path.contains("cherry_leaves")
            || path.contains("mangrove_roots")
            || path.contains("block.vine.")
            || path.contains("block.grass.step")
            || path.contains("block.tall_grass");
    }

    private static String resolveSoundPath(SoundInstance sound) {
        StringBuilder sb = new StringBuilder();
        ResourceLocation loc = sound.getLocation();
        if (loc != null) sb.append(loc.getNamespace()).append(':').append(loc.getPath());
        if (sound instanceof GunSoundInstance gun && gun.getRegistryName() != null) {
            sb.append('|').append(gun.getRegistryName().getPath());
        }
        if (sound.getSound() != null && sound.getSound().getLocation() != null) {
            sb.append('|').append(sound.getSound().getLocation().getPath());
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static String shortName(String combined) {
        int bar = combined.lastIndexOf('|');
        String s = bar >= 0 ? combined.substring(bar + 1) : combined;
        int slash = s.lastIndexOf('/');
        return slash >= 0 ? s.substring(slash + 1) : s;
    }

    private static SoundKind classify(SoundInstance sound, SoundSource src, String path, boolean isTaczGun, boolean positioned, double dist) {
        if (path.contains("ui.") || path.contains("ui/") || path.contains("toast")) return SoundKind.IGNORED;

        // 1) Weapon handling & TaCZ guns (works across ALL TaCZ 3rd-party gunpacks!)
        boolean isSilenced = path.contains("silence") || path.contains("suppress");
        boolean isGunMechanical = path.contains("reload") || path.contains("bolt") || path.contains("draw")
            || path.contains("put_away") || path.contains("inspect") || path.contains("dry_fire")
            || path.contains("fire_select") || path.contains("install") || path.contains("uninstall")
            || path.contains("unload") || path.contains("melee") || path.contains("head_hit")
            || path.contains("flesh_hit") || path.contains("kill");
        if (isGunMechanical) return SoundKind.TACTICAL;

        boolean isBlast = (isTaczGun && !isSilenced)
            || path.contains("shoot") || path.contains("explode") || path.contains("explosion")
            || path.contains("tnt") || path.contains("thunder") || path.contains("firework")
            || path.contains("blast") || path.contains("cannon") || path.contains("sonic_boom");
        if (isBlast) return SoundKind.BLAST;

        // 2) Continuous environmental background clutter (water flow, lava, fire, rain, wind, cave ambience)
        // NOTE: block.water.ambient uses SoundSource.BLOCKS in vanilla MC, so match path explicitly!
        if (src == SoundSource.WEATHER || src == SoundSource.AMBIENT
                || path.contains(".ambient") || path.contains("ambient.")
                || path.contains("water.ambient") || path.contains("lava.ambient") || path.contains("lava.pop")
                || path.contains("fire.ambient") || path.contains("campfire.crackle")
                || path.contains("portal.ambient") || path.contains("bubble_column")
                || path.contains("weather.rain") || path.contains("wind")) {
            return SoundKind.AMBIENT;
        }

        // 3) Player's own footsteps / foliage rustle / gear movement right at feet
        boolean isPfSound = path.startsWith("presencefootsteps:") || path.startsWith("presencefootstepsmono:");
        if (positioned && dist < 1.35 && (isPfSound || path.contains("step") || path.contains("swim") || path.contains("fall"))) {
            return SoundKind.SELF_STEP;
        }

        // 4) Tactical sounds: Presence Footsteps material steps & foliage, mobs, players, doors, chests, blocks
        return SoundKind.TACTICAL;
    }
}
