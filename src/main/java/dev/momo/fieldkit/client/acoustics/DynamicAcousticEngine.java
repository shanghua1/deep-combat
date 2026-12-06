package dev.momo.fieldkit.client.acoustics;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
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
import org.lwjgl.openal.EXTEfx;
import org.lwjgl.openal.SOFTSourceSpatialize;

/**
 * Core client-side tactical acoustics engine:
 *  - Tarkov-style metric hearing range + 150-degree frontal pickup cone + natural smooth roll-off
 *  - Pure-Java 6-band Biquad EQ (applied in PCM before spatialization -> 100% HRTF intact)
 *  - Rainbow Six Siege voxel portal diffraction + material occlusion + vertical floor timbre
 *  - Real-time dynamic blast compressor / active hearing protection (Attack/Release envelope)
 *  - Automatic OpenAL Soft HRTF management + zero-conflict Sound Physics Remastered compatibility
 */
public final class DynamicAcousticEngine {
    public enum SoundKind { TACTICAL, AMBIENT, BLAST, SELF_STEP, IGNORED }

    /** Immutable per-sound snapshot computed safely on the client main thread and applied on the audio thread. */
    public record SoundPlan(
        AcousticProfile profile,
        SoundKind kind,
        boolean applyEq,
        boolean applySpatial,
        Vec3 virtualPos,
        float baseGain,          // Final target gain before live blast ducking
        float maxDistance,       // OpenAL / effective max distance
        float filterGain,
        float filterGainLF,
        float filterGainHF,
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

    public static void setPresetOverride(@Nullable AcousticProfile profile) {
        presetOverride = profile;
        currentDuckFactor = 1.0f;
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
    }

    public static void onSoundEngineDestroy() {
        EqBufferCache.clearAll();
        currentDuckFactor = 1.0f;
        hrtfInitialized = false;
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

        // Auto-toggle OpenAL Soft HRTF when wearing a headset (or autoHrtf is active in-world)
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
     * Returns null for UI/Music/Voice sounds that must remain completely untouched.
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
        boolean relative = sound.isRelative();
        boolean positioned = !relative && sound.getAttenuation() != SoundInstance.Attenuation.NONE;

        Vec3 eye = player.getEyePosition();
        Vec3 pos = new Vec3(sound.getX(), sound.getY(), sound.getZ());
        double dist = positioned ? eye.distanceTo(pos) : 0.0;

        SoundKind kind = classify(src, path, positioned, dist, vanillaVolume);
        if (kind == SoundKind.IGNORED) return null;

        // 1) Dynamic Blast Compressor trigger (catches BOTH own TaCZ gunshots AND nearby blasts!)
        if (kind == SoundKind.BLAST) {
            boolean loudEnough = !positioned || dist < 24.0 || vanillaVolume >= 1.2f;
            if (loudEnough && profile.releaseSeconds() > 0.01f) {
                float proximity = positioned ? Mth.clamp(1.0f - (float) (dist / 28.0), 0.25f, 1.0f) : 1.0f;
                float targetDuck = Mth.lerp(proximity, 1.0f, profile.duckFloor());
                currentDuckFactor = Math.min(currentDuckFactor, targetDuck);
            }
        }

        // 2) Spatial solver (R6 portal diffraction + material occlusion + vertical elevation)
        // Automatically yields wall occlusion to Sound Physics Remastered if SPR is installed!
        VoxelSpatialSolver.Result spatial;
        boolean runSpatial = positioned && !SPR_LOADED && kind != SoundKind.SELF_STEP && dist >= 1.25;
        if (runSpatial) {
            boolean allowDiffraction = enablePortalDiffraction && (kind == SoundKind.TACTICAL || kind == SoundKind.BLAST);
            spatial = VoxelSpatialSolver.solve(mc.level, eye, pos, allowDiffraction);
        } else {
            spatial = VoxelSpatialSolver.Result.clear(pos, (float) dist);
        }

        // 3) Tarkov-style 150° Frontal Cone + Natural Metric Distance Attenuation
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

            // Smooth cone transition from frontRange (0..coneHalfAngle) down to rearRange (180 deg)
            float coneBlend = angleDeg <= profile.coneHalfAngleDeg()
                ? 0.0f
                : Mth.clamp((angleDeg - profile.coneHalfAngleDeg()) / Math.max(10.0f, 180.0f - profile.coneHalfAngleDeg()), 0.0f, 1.0f);
            float coneRange = Mth.lerp(coneBlend * coneBlend * (3.0f - 2.0f * coneBlend), profile.frontRange(), profile.rearRange());

            if (kind == SoundKind.BLAST) {
                effectiveMaxDist = Math.max(vanillaAttenuation, coneRange * 1.45f);
            } else if (kind == SoundKind.TACTICAL) {
                effectiveMaxDist = Math.max(vanillaAttenuation, coneRange);
            } else if (kind == SoundKind.AMBIENT) {
                effectiveMaxDist = Math.max(vanillaAttenuation, 32.0f);
            }

            // Natural metric roll-off curve: audible & readable at 20-70m instead of vanilla's 16m brick wall
            float acousticDist = spatial.acousticPathDist();
            if (acousticDist >= effectiveMaxDist) {
                distanceGain = 0.0f;
            } else if (acousticDist > 1.5f) {
                float norm = Mth.clamp((acousticDist - 1.5f) / Math.max(1.0f, effectiveMaxDist - 1.5f), 0.0f, 1.0f);
                // Smooth perceptual power curve: clear mid-range, natural fade near max range
                distanceGain = (float) Math.pow(1.0f - norm, profile.rolloffPower());
            }
        }

        // 4) Category gain + active hearing protection ceiling
        float categoryScale = switch (kind) {
            case TACTICAL -> profile.tacticalGain();
            case AMBIENT -> profile.ambientScale();
            case SELF_STEP -> profile.selfStepScale();
            case BLAST -> profile.blastCeiling();
            default -> 1.0f;
        };

        float baseGain = vanillaVolume * categoryScale * distanceGain;
        if (kind == SoundKind.BLAST) {
            // Hard active-hearing-protection ceiling (e.g. 82 dB clipping on ComTac VIII)
            baseGain = Math.min(baseGain, profile.blastCeiling());
        } else {
            baseGain = Mth.clamp(baseGain, 0.0f, 1.55f);
        }

        // Apply spatial occlusion broadband attenuation here only if EFX direct filter is unavailable;
        // when EFX is available, AL_FILTER_BANDPASS handles filterGain + LF/HF smoothly in hardware!
        if (runSpatial && !efxAvailable) {
            baseGain *= spatial.filterGain();
        }

        // Update optional debug telemetry for tactical/blast sounds
        if (positioned && (kind == SoundKind.TACTICAL || kind == SoundKind.BLAST) && dist >= 1.5) {
            String dirTag = inFrontalCone ? "前向扇区" : "侧后回落";
            String diffTag = SPR_LOADED ? "SPR接管" : (spatial.portalDiffracted() ? "彩六门洞绕射!" : (spatial.effectiveOcclusion() > 0.15f ? "穿墙衰减" : "直达无遮挡"));
            lastTelemetry = String.format(
                Locale.ROOT,
                "[%s] %s | %.1fm/%dm (%s) | 遮挡 %.0f%% (%s) | 压限 %.0f%%",
                profile.id(), shortName(path), dist, Math.round(effectiveMaxDist), dirTag,
                spatial.effectiveOcclusion() * 100f, diffTag, (1.0f - currentDuckFactor) * 100f
            );
            if (debugHud) {
                player.displayClientMessage(Component.literal("§b[声学] §f" + lastTelemetry), true);
            }
        }

        return new SoundPlan(
            profile,
            kind,
            profile.hasEq(),
            runSpatial,
            spatial.virtualPos(),
            baseGain,
            effectiveMaxDist,
            spatial.filterGain(),
            spatial.filterGainLF(),
            spatial.filterGainHF(),
            positioned,
            (float) dist,
            spatial.effectiveOcclusion(),
            spatial.portalDiffracted(),
            inFrontalCone
        );
    }

    /** Applies OpenAL virtual position, attenuation override, spatialization, and EFX bandpass filter on audio thread. */
    public static void applyToOpenAlChannel(Channel channel, int sourceId, int filterId, SoundPlan plan, float liveDuck) {
        if (sourceId <= 0 || plan == null) return;

        // 1) Force 3D spatialization even for stereo sound files (e.g. TaCZ stereo gunshots/reloads)
        if (plan.isPositioned() && spatializeAvailable) {
            AL10.alSourcei(sourceId, SOFTSourceSpatialize.AL_SOURCE_SPATIALIZE_SOFT, AL10.AL_TRUE);
        }

        // 2) Virtual position (bent to doorway/corridor corner when R6 portal diffraction triggers!)
        if (plan.isPositioned()) {
            Vec3 vp = plan.virtualPos();
            AL10.alSource3f(sourceId, AL10.AL_POSITION, (float) vp.x, (float) vp.y, (float) vp.z);
            // Disable vanilla's 16m linear cliff via zero rolloff while keeping 100% 3D HRTF directionality;
            // smooth Tarkov metric + frontal-cone attenuation is already baked into baseGain!
            AL10.alSourcef(sourceId, AL10.AL_ROLLOFF_FACTOR, 0.0f);
            AL10.alSourcef(sourceId, AL10.AL_MAX_DISTANCE, Math.max(256.0f, plan.maxDistance() * 2.0f));
            AL10.alSourcef(sourceId, AL10.AL_REFERENCE_DISTANCE, 1.0f);
        }

        // 3) Live volume with active compressor ducking
        float finalGain = computeDuckedGain(plan, liveDuck);
        AL10.alSourcef(sourceId, AL10.AL_GAIN, finalGain);

        // 4) Hardware OpenAL EFX Direct Bandpass Filter (100% preserves 3D HRTF!)
        if (efxAvailable && filterId > 0) {
            if (plan.applySpatial()) {
                EXTEfx.alFilteri(filterId, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_BANDPASS);
                EXTEfx.alFilterf(filterId, EXTEfx.AL_BANDPASS_GAIN, Mth.clamp(plan.filterGain(), 0.05f, 1.0f));
                EXTEfx.alFilterf(filterId, EXTEfx.AL_BANDPASS_GAINLF, Mth.clamp(plan.filterGainLF(), 0.05f, 1.0f));
                EXTEfx.alFilterf(filterId, EXTEfx.AL_BANDPASS_GAINHF, Mth.clamp(plan.filterGainHF(), 0.03f, 1.0f));
                AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, filterId);
            } else {
                AL10.alSourcei(sourceId, EXTEfx.AL_DIRECT_FILTER, EXTEfx.AL_FILTER_NULL);
            }
        }
        AL10.alGetError(); // Clear any benign OpenAL state flag
    }

    public static float computeDuckedGain(SoundPlan plan, float liveDuck) {
        if (plan.kind() == SoundKind.BLAST) {
            return Mth.clamp(plan.baseGain(), 0.0f, 1.5f);
        }
        return Mth.clamp(plan.baseGain() * liveDuck, 0.0f, 1.55f);
    }

    private static String resolveSoundPath(SoundInstance sound) {
        StringBuilder sb = new StringBuilder();
        ResourceLocation loc = sound.getLocation();
        if (loc != null) sb.append(loc.getNamespace()).append(':').append(loc.getPath());
        if (sound.getSound() != null && sound.getSound().getLocation() != null) {
            sb.append('|').append(sound.getSound().getLocation().getPath());
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static String shortName(String combined) {
        int bar = combined.indexOf('|');
        String s = bar >= 0 ? combined.substring(bar + 1) : combined;
        int slash = s.lastIndexOf('/');
        return slash >= 0 ? s.substring(slash + 1) : s;
    }

    private static SoundKind classify(SoundSource src, String path, boolean positioned, double dist, float volume) {
        // Ignore pure GUI clicks
        if (path.contains("ui.") || path.contains("ui/") || path.contains("toast")) return SoundKind.IGNORED;

        // Blasts & gunshots (including player's own TaCZ weapons!)
        boolean isSilenced = path.contains("silence") || path.contains("suppress");
        boolean isGunMechanical = path.contains("reload") || path.contains("bolt") || path.contains("draw")
            || path.contains("put_away") || path.contains("inspect") || path.contains("dry_fire")
            || path.contains("fire_select") || path.contains("install") || path.contains("uninstall")
            || path.contains("unload");
        if (isGunMechanical) return SoundKind.TACTICAL;

        boolean isBlast = path.contains("shoot") || path.contains("explode") || path.contains("explosion")
            || path.contains("tnt") || path.contains("thunder") || path.contains("firework")
            || path.contains("blast") || path.contains("cannon") || path.contains("sonic_boom")
            || (path.contains("tacz:") && !isSilenced && !path.contains("hit") && !path.contains("kill") && !path.contains("melee"));
        if (isBlast) return SoundKind.BLAST;

        // Ambient & weather
        if (src == SoundSource.WEATHER || src == SoundSource.AMBIENT || path.contains("weather.rain") || path.contains("ambient.")) {
            return SoundKind.AMBIENT;
        }

        // Player's own footsteps / foliage rustle / gear movement right at feet (including Presence Footsteps!)
        boolean isPfSound = path.startsWith("presencefootsteps:") || path.startsWith("presencefootstepsmono:");
        if (positioned && dist < 1.35 && (isPfSound || path.contains("step") || path.contains("swim") || path.contains("fall"))) {
            return SoundKind.SELF_STEP;
        }

        // Tactical sounds: Presence Footsteps material steps & foliage, doors, chests, eating, mobs, players, suppressed shots
        if (isPfSound || isSilenced || src == SoundSource.HOSTILE || src == SoundSource.PLAYERS || src == SoundSource.NEUTRAL
                || src == SoundSource.BLOCKS
                || path.contains("step") || path.contains("chest") || path.contains("door")
                || path.contains("gate") || path.contains("trapdoor") || path.contains("lever")
                || path.contains("button") || path.contains("eat") || path.contains("drink")
                || path.contains("swim") || path.contains("splash") || path.contains("hurt")
                || path.contains("bow") || path.contains("crossbow") || path.contains("anvil")
                || path.contains("equip") || path.contains("creeper") || path.contains("fuse")
                || path.contains("break") || path.contains("place") || path.contains("hit")) {
            return SoundKind.TACTICAL;
        }
        return SoundKind.TACTICAL;
    }
}
