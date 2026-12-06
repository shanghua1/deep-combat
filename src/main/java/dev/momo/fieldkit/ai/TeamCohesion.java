package dev.momo.fieldkit.ai;

/**
 * Squad cohesion & teamwork discipline (clearly separates Duo Friends vs Random Matchmade Quads vs Military Squads):
 *  - SOLO           : lone wolf (Streamer / Rat / solo scav)
 *  - RANDOM_LOOSE   : matchmade randoms (loose spacing, 2.4s callout delay, ~42% assist willingness, 35% chance to abandon & run when an ally dies!)
 *  - FRIENDS_TIGHT  : premade friends (tight spacing, 0.35s callout, ~92% instant trade/cover assist, never abandons)
 *  - MILITARY_SQUAD : disciplined unit (FX / Sager / AS / Boss Guards: crisp shared LKP, coordinated flank & cover)
 */
public enum TeamCohesion {
    SOLO("solo", "独狼", 0.0f, 999, 0.0f, 0.0f),
    RANDOM_LOOSE("random_loose", "野队", 18.0f, 48, 0.42f, 0.35f),
    FRIENDS_TIGHT("friends_tight", "开黑", 8.5f, 7, 0.92f, 0.0f),
    MILITARY_SQUAD("military_squad", "编制", 9.5f, 5, 0.96f, 0.0f);

    public final String id;
    public final String zhLabel;
    public final float maxRegroupDist;      // distance before straying squadmates drift back together
    public final int calloutDelayTicks;     // delay before shared LKP reaches squadmates
    public final float assistChance;        // probability of immediately supporting an engaged teammate
    public final float abandonOnDeathChance;// random-queue teammates may ditch the fight & run when a squadmate drops!

    TeamCohesion(String id, String zhLabel, float maxRegroupDist, int calloutDelayTicks,
                 float assistChance, float abandonOnDeathChance) {
        this.id = id;
        this.zhLabel = zhLabel;
        this.maxRegroupDist = maxRegroupDist;
        this.calloutDelayTicks = calloutDelayTicks;
        this.assistChance = assistChance;
        this.abandonOnDeathChance = abandonOnDeathChance;
    }

    public static TeamCohesion byId(String id) {
        for (TeamCohesion c : values()) {
            if (c.id.equals(id)) return c;
        }
        return SOLO;
    }
}
