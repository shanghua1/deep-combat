package dev.momo.fieldkit.acoustics;

import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.HeadsetItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Data-driven tactical headset acoustic profile.
 * Acoustic range and signature are driven by brand/hardware design rather than strictly tied to rarity tier.
 */
public record AcousticProfile(
    String id,
    String displayName,
    float frontRange,        // Max hearing range (meters/blocks) inside frontal pickup cone
    float rearRange,         // Max hearing range (meters/blocks) outside frontal cone (rear/sides)
    float coneHalfAngleDeg,  // Half-angle of Tarkov-style frontal pickup cone (e.g. 75 deg = 150 deg cone)
    float distanceFalloff,   // Inverse-distance decay factor k in 1/(1 + k*max(0, d-2)): lower = clearer at distance
    float tacticalGain,      // Multiplier for footsteps, reloads, doors, foliage, mobs, equipment
    float ambientScale,      // Multiplier for water, lava, fire, wind, rain, weather, ambient noise
    float selfStepScale,     // Multiplier for wearer's own footsteps & nearby body movement
    float blastCeiling,      // Active hearing protection gain ceiling for gunshots/explosions (0.26 = -11.7dB clip)
    float duckFloor,         // Min multiplier on surrounding audio during transient blast ducking
    float releaseSeconds,    // Smooth compressor release time after a blast (seconds)
    float spatialClarity,    // 0.0..1.0 fidelity of directional/diffraction cues
    boolean forceHrtf,       // Whether wearing this profile automatically enables OpenAL Soft HRTF
    List<Band> eqBands       // 6-band studio parametric Biquad EQ curve
) {
    public enum FilterType { LOW_SHELF, PEAKING, HIGH_SHELF, HIGH_PASS, LOW_PASS }

    public record Band(FilterType type, float freqHz, float gainDb, float q) {}

    public boolean hasEq() {
        for (Band b : eqBands) {
            if (b.type == FilterType.HIGH_PASS || b.type == FilterType.LOW_PASS || Math.abs(b.gainDb) > 0.05f) {
                return true;
            }
        }
        return false;
    }

    public int noiseReductionPercent() {
        return Math.max(0, Math.min(99, Math.round((1.0f - ambientScale) * 100.0f)));
    }

    /** Bare-ear baseline: realistic ~30m open-air hearing with natural inverse-distance decay and unclipped blasts. */
    public static final AcousticProfile NAKED = new AcousticProfile(
        "naked", "裸耳基准",
        30.0f, 26.0f, 80.0f, 0.26f,
        1.00f, 1.00f, 1.00f,
        1.00f, 1.00f, 0.0f,
        0.92f, false,
        List.of()
    );

    /**
     * 3M Peltor ComTac VIII (Gold flagship, active ANC):
     * Strong 82% ambient noise suppression (water/lava/wind/rain), aggressive sub-100Hz wind cut,
     * surgical 2.8-5.5kHz footstep presence, real -11.7dB 82dB-class active gunshot clipping,
     * ultra-fast 0.18s recovery so flanking footsteps stay audible mid-firefight.
     */
    public static final AcousticProfile COMTAC_VIII = new AcousticProfile(
        "comtac8", "3M Peltor ComTac VIII (旗舰主动降噪)",
        72.0f, 46.0f, 75.0f, 0.13f,
        1.22f, 0.18f, 0.72f,
        0.26f, 0.62f, 0.18f,
        1.00f, true,
        List.of(
            new Band(FilterType.LOW_SHELF,   95.0f,  -9.5f, 0.71f),
            new Band(FilterType.PEAKING,    260.0f,  -2.5f, 1.10f),
            new Band(FilterType.PEAKING,   1050.0f,  +1.5f, 1.00f),
            new Band(FilterType.PEAKING,   3100.0f,  +4.2f, 1.25f),
            new Band(FilterType.PEAKING,   5200.0f,  +2.2f, 1.40f),
            new Band(FilterType.HIGH_SHELF, 10000.0f, -3.2f, 0.71f)
        )
    );

    /**
     * Delta-style Open Long-Range Recon Listener (farthest hearing, transparent & natural):
     * Longest 82m pickup with natural open environment clarity (minimal ambient suppression) and gentle mild clipping.
     */
    public static final AcousticProfile DELTA_OPEN = new AcousticProfile(
        "delta_open", "广域通透拾音 (远距无压抑)",
        82.0f, 56.0f, 80.0f, 0.105f,
        1.28f, 0.88f, 1.02f,
        0.62f, 0.54f, 0.34f,
        0.96f, true,
        List.of(
            new Band(FilterType.LOW_SHELF,   80.0f,  -3.0f, 0.71f),
            new Band(FilterType.PEAKING,    300.0f,  -0.8f, 1.00f),
            new Band(FilterType.PEAKING,   1100.0f,  +1.2f, 0.95f),
            new Band(FilterType.PEAKING,   3000.0f,  +3.2f, 1.10f),
            new Band(FilterType.PEAKING,   5600.0f,  +2.8f, 1.25f),
            new Band(FilterType.HIGH_SHELF, 10500.0f, +1.0f, 0.71f)
        )
    );

    /**
     * MSA Sordin Supreme PRO-X style (Warm, bass-rich, fatigue-free):
     * Smooth rolled-off highs, warm body, solid -9.4dB blast protection.
     */
    public static final AcousticProfile SORDIN_WARM = new AcousticProfile(
        "sordin_warm", "Sordin 风格 (暖厚低音护耳)",
        58.0f, 40.0f, 75.0f, 0.16f,
        1.15f, 0.40f, 0.82f,
        0.34f, 0.56f, 0.26f,
        0.95f, true,
        List.of(
            new Band(FilterType.LOW_SHELF,  110.0f,  +1.8f, 0.71f),
            new Band(FilterType.PEAKING,    420.0f,  +1.5f, 1.00f),
            new Band(FilterType.PEAKING,   1200.0f,  +0.6f, 1.00f),
            new Band(FilterType.PEAKING,   2800.0f,  +2.0f, 1.15f),
            new Band(FilterType.PEAKING,   5000.0f,  -1.2f, 1.20f),
            new Band(FilterType.HIGH_SHELF, 7800.0f, -4.5f, 0.71f)
        )
    );

    /**
     * Walker's Razor / XCEL style (Balanced all-rounder):
     * Clean wind/water suppression, crisp footsteps, solid -8.9dB blast protection.
     */
    public static final AcousticProfile RAZOR_BALANCED = new AcousticProfile(
        "razor_balanced", "Razor/XCEL 风格 (均衡全能)",
        64.0f, 43.0f, 75.0f, 0.145f,
        1.18f, 0.32f, 0.84f,
        0.36f, 0.54f, 0.24f,
        0.97f, true,
        List.of(
            new Band(FilterType.LOW_SHELF,  100.0f,  -7.0f, 0.71f),
            new Band(FilterType.PEAKING,    280.0f,  -1.5f, 1.00f),
            new Band(FilterType.PEAKING,   1100.0f,  +0.8f, 1.00f),
            new Band(FilterType.PEAKING,   3200.0f,  +3.2f, 1.20f),
            new Band(FilterType.PEAKING,   5200.0f,  +1.8f, 1.30f),
            new Band(FilterType.HIGH_SHELF, 9500.0f, -2.5f, 0.71f)
        )
    );

    /**
     * GSSh-01 style ("Full Pickup / Fear Amplifier" — punchy & hyper-alert without ear damage):
     * Zero ambient noise cancellation (water/rain/wind/self footsteps all heightened), minimal blast clipping, slower recovery.
     */
    public static final AcousticProfile GSSH_RAW = new AcousticProfile(
        "gssh_raw", "GSSh-01 风格 (全拾音无降噪)",
        56.0f, 41.0f, 78.0f, 0.15f,
        1.28f, 1.18f, 1.18f,
        0.80f, 0.42f, 0.46f,
        0.88f, true,
        List.of(
            new Band(FilterType.LOW_SHELF,  125.0f,  -6.5f, 0.71f),
            new Band(FilterType.PEAKING,    320.0f,  -2.2f, 1.10f),
            new Band(FilterType.PEAKING,   1600.0f,  +2.2f, 1.00f),
            new Band(FilterType.PEAKING,   3800.0f,  +4.6f, 1.25f),
            new Band(FilterType.PEAKING,   5800.0f,  +3.4f, 1.35f),
            new Band(FilterType.HIGH_SHELF, 9500.0f, +0.5f, 0.71f)
        )
    );

    /**
     * Enclosed heavy riot helmet (AS-RSH4): blocks external headsets, applies -10% hearing attenuation
     * and gentle high-frequency muffling through full-ear shell coverage.
     */
    public static final AcousticProfile HELMET_MUFFLED = new AcousticProfile(
        "helmet_muffled", "重型防暴盔 (-10% 听力衰减)",
        27.0f, 23.4f, 76.0f, 0.28f,
        0.90f, 0.85f, 0.92f,
        0.88f, 0.88f, 0.08f,
        0.84f, false,
        List.of(
            new Band(FilterType.LOW_SHELF,   120.0f,  +0.8f, 0.71f),
            new Band(FilterType.PEAKING,     450.0f,  +0.5f, 1.00f),
            new Band(FilterType.PEAKING,    1200.0f,  -0.6f, 1.00f),
            new Band(FilterType.PEAKING,    2800.0f,  -1.8f, 1.10f),
            new Band(FilterType.PEAKING,    4800.0f,  -2.6f, 1.15f),
            new Band(FilterType.HIGH_SHELF, 6500.0f,  -3.5f, 0.71f)
        )
    );

    /**
     * Enclosed powered exoskeleton helmet (AS-EXO5): blocks external headsets, built-in active acoustic
     * sensor array grants +10% hearing enhancement and moderate impulse blast attenuation.
     */
    public static final AcousticProfile HELMET_EXO_ACTIVE = new AcousticProfile(
        "helmet_exo_active", "外骨骼传感阵列 (+10% 听力增强)",
        33.0f, 28.6f, 80.0f, 0.23f,
        1.10f, 0.82f, 0.94f,
        0.65f, 0.76f, 0.20f,
        0.95f, false,
        List.of(
            new Band(FilterType.LOW_SHELF,   100.0f,  -2.5f, 0.71f),
            new Band(FilterType.PEAKING,     320.0f,  -0.8f, 1.00f),
            new Band(FilterType.PEAKING,    1100.0f,  +0.6f, 1.00f),
            new Band(FilterType.PEAKING,    3200.0f,  +1.8f, 1.20f),
            new Band(FilterType.PEAKING,    5400.0f,  +1.0f, 1.25f),
            new Band(FilterType.HIGH_SHELF, 9500.0f,  -1.2f, 0.71f)
        )
    );

    private static final Map<String, AcousticProfile> REGISTRY = new LinkedHashMap<>();
    static {
        register(NAKED);
        register(HELMET_MUFFLED);
        register(HELMET_EXO_ACTIVE);
        register(COMTAC_VIII);
        register(DELTA_OPEN);
        register(SORDIN_WARM);
        register(RAZOR_BALANCED);
        register(GSSH_RAW);
    }

    public static void register(AcousticProfile profile) {
        REGISTRY.put(profile.id(), profile);
    }

    @Nullable
    public static AcousticProfile byId(String id) {
        return REGISTRY.get(id);
    }

    public static List<String> allIds() {
        return List.copyOf(REGISTRY.keySet());
    }

    /** Resolves the equipped headset on either the head slot or a helmet's ARC headset rail. */
    @Nullable
    public static HeadsetItem equippedHeadset(@Nullable Player player) {
        if (player == null || player.isSpectator()) return null;
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof HeadsetItem direct) return direct;
        ItemStack mounted = ArmorRefit.part(head, ArmorRefit.Slot.HEADSET);
        return mounted.getItem() instanceof HeadsetItem attached ? attached : null;
    }

    /** Returns the player's active acoustic profile (external headset -> built-in helmet acoustics -> NAKED). */
    public static AcousticProfile forPlayer(@Nullable Player player) {
        HeadsetItem headset = equippedHeadset(player);
        if (headset != null) return headset.profile();
        if (player != null && !player.isSpectator()) {
            ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
            if (head.getItem() instanceof dev.momo.fieldkit.armor.TacticalArmor armor && armor.builtInAcoustics() != null) {
                return armor.builtInAcoustics();
            }
        }
        return NAKED;
    }

    /** Highest possible hearing range across all registered profiles (used for safe server broadcast caps). */
    public static float maxBroadcastRange() {
        float max = NAKED.frontRange();
        for (AcousticProfile p : REGISTRY.values()) {
            if (p.frontRange() > max) max = p.frontRange();
        }
        return max;
    }
}
