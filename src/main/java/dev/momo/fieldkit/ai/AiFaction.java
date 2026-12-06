package dev.momo.fieldkit.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Zone factions for Deep Combat tactical AI:
 *  - REFUGEE     : 难民 (most numerous unorganized scavengers)
 *  - MILITIA     : 自卫队 (scattered local armed defenders / small pairs)
 *  - FX_SQUAD    : Codex / FX 特勤小队 (organized squad tier)
 *  - SAGER_ARMED : 赛格武装 (organized squad tier, rival faction)
 *  - AS_DEFENSE  : AS 阿吉斯防务 (elite heavy squad tier)
 *  - AI_PLAYER   : AI 玩家 (each solo/duo/trio/quad has an independent teamId -> fights everyone else!)
 *  - BOSS        : 独立 Boss 及亲卫势力
 */
public enum AiFaction {
    REFUGEE("refugee", "难民", 0x9aa29a),
    MILITIA("militia", "自卫队", 0x89b86c),
    FX_SQUAD("fx_squad", "FX 特勤", 0x5ca6e6),
    SAGER_ARMED("sager_armed", "赛格武装", 0xd99b52),
    AS_DEFENSE("as_defense", "AS 防务", 0xe6c86e),
    AI_PLAYER("ai_player", "战区干员", 0xc47de8),
    BOSS("boss", "战区首领", 0xe65c5c);

    public final String id;
    public final String zhName;
    public final int badgeColor;

    AiFaction(String id, String zhName, int badgeColor) {
        this.id = id;
        this.zhName = zhName;
        this.badgeColor = badgeColor;
    }

    public static AiFaction byId(String id) {
        for (AiFaction f : values()) {
            if (f.id.equals(id)) return f;
        }
        return REFUGEE;
    }

    /** Clean friend-or-foe diplomacy (zero hardcoded spawn counts; supports 3-way AI vs AI firefights!). */
    public static boolean isHostile(AiFaction selfFaction, String selfTeamId, LivingEntity other) {
        if (other == null || !other.isAlive() || other.isSpectator()) return false;
        if (other instanceof Player p) {
            return !p.isCreative() && !p.isSpectator();
        }
        if (other instanceof TacticalNpcEntity npc) {
            // Same team ID is always friendly (e.g. Duo Friends, Random Quad, Boss + Boss Guards)
            if (!selfTeamId.isEmpty() && selfTeamId.equals(npc.teamId())) return false;
            // Independent AI Player teams & Boss teams are hostile to all other teams
            if (selfFaction == AI_PLAYER || npc.faction() == AI_PLAYER) return true;
            if (selfFaction == BOSS || npc.faction() == BOSS) return true;
            // Refugees & Militia tolerate their own kind (and refugees do not fight militia unless provoked)
            if (selfFaction == npc.faction()) return false;
            if ((selfFaction == REFUGEE && npc.faction() == MILITIA)
                || (selfFaction == MILITIA && npc.faction() == REFUGEE)) {
                return false;
            }
            // Organized factions (FX vs Sager vs AS vs Locals) are hostile in contested zones
            return true;
        }
        return false;
    }
}
