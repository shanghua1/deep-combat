package dev.momo.fieldkit.ai;

/**
 * Human-like tactical temperament controlling how an AI reacts to gunshots, combat, and ambushes:
 *  - HUNTER   : hears gunshots -> actively sprints/flanks toward gunfire to third-party & hunt (Streamers / aggressive elites)
 *  - TACTICAL : hears gunshots -> moves cautiously using cover, holds angles & advances methodically (FX / Sager / AS / Duo Friends)
 *  - RAT      : hears gunshots -> immediately reroutes AWAY or hides quietly in dark/covered ambush corners; only shoots backstabs or when cornered!
 *  - PANIC    : disorganized locals -> scatters erratically or sprays wildly under fire (Refugees)
 */
public enum AiPlayStyle {
    HUNTER("hunter", "追声猛攻"),
    TACTICAL("tactical", "稳健推进"),
    RAT("rat", "听声避战"),
    PANIC("panic", "慌乱散兵");

    public final String id;
    public final String zhLabel;

    AiPlayStyle(String id, String zhLabel) {
        this.id = id;
        this.zhLabel = zhLabel;
    }

    public static AiPlayStyle byId(String id) {
        for (AiPlayStyle s : values()) {
            if (s.id.equals(id)) return s;
        }
        return TACTICAL;
    }
}
