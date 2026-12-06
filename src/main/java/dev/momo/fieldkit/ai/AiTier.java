package dev.momo.fieldkit.ai;

/**
 * Pure strength-based AI tiers (Lv.1-Lv.6, NO combat role bloat!).
 * Differentiates combat capability through realistic perception, reaction time, aim settling,
 * cover discipline, repositioning, and medical timing — NEVER X-ray wallhack or instant aimbot headshots.
 */
public enum AiTier {
    T1_REFUGEE(
        "t1_refugee", "Lv.1", 100.0,
        28.0f, 0.85f, 18, 34, 8.2f, 4.6f, 1, 3, 14, 0.25f, 0.08f, 0.28f, 0.03f, 0.27
    ),
    T2_MILITIA(
        "t2_militia", "Lv.2", 100.0,
        38.0f, 1.00f, 13, 26, 6.0f, 3.0f, 2, 4, 11, 0.50f, 0.22f, 0.40f, 0.06f, 0.29
    ),
    T3_REGULAR(
        "t3_regular", "Lv.3", 100.0,
        48.0f, 1.12f, 9, 20, 4.4f, 1.9f, 2, 5, 9, 0.72f, 0.42f, 0.48f, 0.09f, 0.31
    ),
    T4_ELITE(
        "t4_elite", "Lv.4", 100.0,
        58.0f, 1.25f, 6, 15, 3.2f, 1.25f, 3, 6, 7, 0.88f, 0.65f, 0.55f, 0.13f, 0.33
    ),
    T5_BOSS_GUARD(
        "t5_boss_guard", "Lv.5", 115.0,
        56.0f, 1.22f, 6, 15, 3.1f, 1.20f, 3, 6, 7, 0.85f, 0.60f, 0.52f, 0.12f, 0.32
    ),
    T6_BOSS(
        "t6_boss", "Lv.6", 145.0,
        64.0f, 1.32f, 5, 13, 2.7f, 1.00f, 4, 7, 6, 0.92f, 0.72f, 0.58f, 0.15f, 0.34
    ),
    T6_ELITE_BOSS(
        "t6_elite_boss", "Lv.6+", 180.0,
        68.0f, 1.40f, 4, 11, 2.4f, 0.85f, 4, 8, 5, 0.96f, 0.82f, 0.62f, 0.17f, 0.36
    );

    public final String id;
    public final String badge;
    public final double maxHealth;
    public final float sightRange;
    public final float baseHearingMult;
    public final int reactionTicks;      // readable first-shot acquisition delay (20 ticks = 1.0s)
    public final int aimSettleTicks;     // ticks of continuous LOS to tighten from baseSpread -> settledSpread
    public final float baseSpreadDeg;    // initial acquisition inaccuracy (prevents instant snap-kill!)
    public final float settledSpreadDeg; // sustained LOS inaccuracy (punishes standing still in the open)
    public final int burstMin;
    public final int burstMax;
    public final int burstCooldownTicks;
    public final float coverSkill;       // 0..1 likelihood of seeking & hugging solid block cover
    public final float flankChance;      // 0..1 likelihood of repositioning around LKP rather than staring at one angle
    public final float healHpRatio;      // HP ratio below which AI retreats to cover & heals
    public final float headshotCap;      // strict upper bound on intentional headshot aim (never 100% aimbot!)
    public final double moveSpeed;

    AiTier(String id, String badge, double maxHealth, float sightRange, float baseHearingMult,
           int reactionTicks, int aimSettleTicks, float baseSpreadDeg, float settledSpreadDeg,
           int burstMin, int burstMax, int burstCooldownTicks, float coverSkill,
           float flankChance, float healHpRatio, float headshotCap, double moveSpeed) {
        this.id = id;
        this.badge = badge;
        this.maxHealth = maxHealth;
        this.sightRange = sightRange;
        this.baseHearingMult = baseHearingMult;
        this.reactionTicks = reactionTicks;
        this.aimSettleTicks = aimSettleTicks;
        this.baseSpreadDeg = baseSpreadDeg;
        this.settledSpreadDeg = settledSpreadDeg;
        this.burstMin = burstMin;
        this.burstMax = burstMax;
        this.burstCooldownTicks = burstCooldownTicks;
        this.coverSkill = coverSkill;
        this.flankChance = flankChance;
        this.healHpRatio = healHpRatio;
        this.headshotCap = headshotCap;
        this.moveSpeed = moveSpeed;
    }

    public static AiTier byId(String id) {
        for (AiTier t : values()) {
            if (t.id.equals(id)) return t;
        }
        return T1_REFUGEE;
    }
}
