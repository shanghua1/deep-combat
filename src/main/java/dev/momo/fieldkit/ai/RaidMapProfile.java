package dev.momo.fieldkit.ai;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.RandomSource;

/**
 * Extensible per-map external equipment distribution profile.
 *
 * <p>Currently ships with only the clean base {@link #DEFAULT} preset until raid maps are designed.
 * Future map modules simply register their own {@link RaidMapProfile} via {@link #reg(RaidMapProfile)}
 * (including optional Tarkov-style novice map variants with {@code noviceMaxLevel > 0}, while always
 * keeping a non-zero low-tier floor so cheap gear is never completely gated out).
 */
public record RaidMapProfile(
    String id,
    String zhName,
    float[] externalWeights,     // [White, Green, Blue, Purple, Gold], always keeps non-zero low-tier floor
    int noviceMaxLevel,          // <= 0 for normal maps; > 0 for beginner-only variant that cancels above that level
    String graduateMapId         // target normal map ID once player exceeds noviceMaxLevel (nullable)
) {
    public static final int TIER_WHITE = 0;
    public static final int TIER_GREEN = 1;
    public static final int TIER_BLUE = 2;
    public static final int TIER_PURPLE = 3;
    public static final int TIER_GOLD = 4;

    private static final Map<String, RaidMapProfile> REGISTRY = new LinkedHashMap<>();

    /** Base default distribution: natural diminishing curve (higher tier = rarer, never excludes low-tier gear). */
    public static final RaidMapProfile DEFAULT = reg(new RaidMapProfile(
        "default", "基础预设",
        new float[] { 0.24f, 0.30f, 0.26f, 0.15f, 0.05f },
        0, null
    ));

    private static volatile RaidMapProfile activeMap = DEFAULT;

    public static RaidMapProfile reg(RaidMapProfile profile) {
        REGISTRY.put(profile.id, profile);
        return profile;
    }

    public static RaidMapProfile active() { return activeMap; }
    public static void setActive(RaidMapProfile map) { if (map != null) activeMap = map; }

    public static RaidMapProfile byId(String id) {
        return id == null ? null : REGISTRY.get(id.toLowerCase(java.util.Locale.ROOT));
    }

    public static List<String> allIds() { return List.copyOf(REGISTRY.keySet()); }

    /** Resolves optional novice-map graduation once a player surpasses {@code noviceMaxLevel}. */
    public RaidMapProfile resolveForLevel(int playerLevel) {
        if (noviceMaxLevel > 0 && playerLevel > noviceMaxLevel && graduateMapId != null) {
            RaidMapProfile grad = byId(graduateMapId);
            if (grad != null) return grad;
        }
        return this;
    }

    /**
     * Computes a normalized 5-tier probability curve shifted by {@code curveShift}:
     * negative tilts toward cheaper gear (e.g. Rat armor); positive tilts toward better/bigger gear (e.g. Rat backpack).
     * Always preserves a non-zero low-tier floor so cheap gear is never completely gated out.
     */
    public float[] shiftedWeights(float curveShift) {
        float[] out = new float[5];
        float sum = 0.0f;
        for (int i = 0; i < 5; i++) {
            float factor = (float) Math.exp(curveShift * (i - 2) * 0.48);
            out[i] = Math.max(0.005f, externalWeights[i] * factor);
            sum += out[i];
        }
        for (int i = 0; i < 5; i++) out[i] /= sum;
        return out;
    }

    /** Samples a gear tier index in [0..4] (White..Gold) from this map's shifted external curve. */
    public int sampleTier(RandomSource rng, float curveShift) {
        float[] w = shiftedWeights(curveShift);
        float roll = rng.nextFloat();
        float acc = 0.0f;
        for (int i = 0; i < 5; i++) {
            acc += w[i];
            if (roll <= acc) return i;
        }
        return TIER_GOLD;
    }

    public String formatCurve() {
        String base = String.format("白%.0f%% / 绿%.0f%% / 蓝%.0f%% / 紫%.0f%% / 金%.0f%%",
            externalWeights[0] * 100f, externalWeights[1] * 100f, externalWeights[2] * 100f,
            externalWeights[3] * 100f, externalWeights[4] * 100f);
        return noviceMaxLevel > 0 ? base + "（Lv." + noviceMaxLevel + "以上取消新手区）" : base;
    }
}
