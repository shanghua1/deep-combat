package dev.momo.fieldkit.ai;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;

/**
 * Shared per-squad tactical memory (ZERO wallhack — stores only Last Known Position reports with cohesion-based latency).
 */
public final class SquadBlackboard {
    public record LkpReport(UUID targetId, Vec3 pos, long reportedAtTick, UUID reporterId) {}

    private static final Map<String, SquadBlackboard> BOARDS = new ConcurrentHashMap<>();

    private final Map<UUID, LkpReport> knownTargets = new ConcurrentHashMap<>();
    private volatile long lastAllyDeathTick = -10000L;
    private volatile Vec3 lastAllyDeathPos = null;
    private volatile UUID activeFlanker = null;
    private volatile long flankClaimExpiry = 0L;

    private SquadBlackboard() {}

    public static SquadBlackboard get(String teamId) {
        if (teamId == null || teamId.isEmpty()) return null;
        return BOARDS.computeIfAbsent(teamId, k -> new SquadBlackboard());
    }

    public static void clearAll() {
        BOARDS.clear();
    }

    public void reportSighting(UUID reporterId, UUID targetId, Vec3 pos, long gameTick) {
        knownTargets.put(targetId, new LkpReport(targetId, pos, gameTick, reporterId));
    }

    /** Returns the freshest LKP that has already propagated past the team's cohesion callout delay. */
    public LkpReport freshestVisibleTo(UUID listenerId, int calloutDelayTicks, long gameTick) {
        LkpReport best = null;
        for (var it = knownTargets.entrySet().iterator(); it.hasNext(); ) {
            LkpReport r = it.next().getValue();
            long age = gameTick - r.reportedAtTick();
            if (age > 320) { // expire after 16 seconds of no re-sighting
                it.remove();
                continue;
            }
            if (!r.reporterId().equals(listenerId) && age < calloutDelayTicks) continue;
            if (best == null || r.reportedAtTick() > best.reportedAtTick()) {
                best = r;
            }
        }
        return best;
    }

    public void recordAllyDeath(Vec3 pos, long gameTick) {
        this.lastAllyDeathPos = pos;
        this.lastAllyDeathTick = gameTick;
    }

    public boolean recentAllyDeath(long gameTick, int withinTicks) {
        return lastAllyDeathPos != null && (gameTick - lastAllyDeathTick) <= withinTicks;
    }

    public Vec3 lastAllyDeathPos() {
        return lastAllyDeathPos;
    }

    /** Ensures at most one squadmate flanks at a time while others hold/suppress the LKP. */
    public boolean tryClaimFlank(UUID npcId, long gameTick, int durationTicks) {
        if (activeFlanker == null || activeFlanker.equals(npcId) || gameTick > flankClaimExpiry) {
            activeFlanker = npcId;
            flankClaimExpiry = gameTick + durationTicks;
            return true;
        }
        return false;
    }
}
