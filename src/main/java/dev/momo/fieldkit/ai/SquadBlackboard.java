package dev.momo.fieldkit.ai;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;

/**
 * Shared per-squad tactical memory (ZERO wallhack).
 *
 * <p>Stores only Last Known Position (LKP) reports with cohesion-based callout latency,
 * recent ally-death signals (for matchmade random squad abandonment), and an atomic
 * single-flanker claim so squadmates coordinate suppression + flanking without everyone rushing simultaneously.
 */
public final class SquadBlackboard {
    public record LkpReport(UUID targetId, Vec3 pos, long reportedAtTick, UUID reporterId) {}

    private static final long LKP_EXPIRY_TICKS = 320L;    // 16 seconds without re-sighting
    private static final long BOARD_IDLE_TICKS = 2400L;   // 2 minutes idle -> auto-evict board

    private static final Map<String, SquadBlackboard> BOARDS = new ConcurrentHashMap<>();

    private final Map<UUID, LkpReport> knownTargets = new ConcurrentHashMap<>();
    private volatile long lastActivityTick = 0L;
    private volatile long lastAllyDeathTick = -10000L;
    private volatile Vec3 lastAllyDeathPos = null;
    private UUID activeFlanker = null;
    private long flankClaimExpiry = 0L;

    private SquadBlackboard() {}

    public static SquadBlackboard get(String teamId) {
        if (teamId == null || teamId.isEmpty()) return null;
        return BOARDS.computeIfAbsent(teamId, k -> new SquadBlackboard());
    }

    public static void remove(String teamId) {
        if (teamId != null && !teamId.isEmpty()) {
            BOARDS.remove(teamId);
        }
    }

    public static void clearAll() {
        BOARDS.clear();
    }

    /** Periodically evicts idle/empty squad boards so long 100-chunk raids never leak memory. */
    public static void pruneStale(long gameTick) {
        BOARDS.entrySet().removeIf(entry -> {
            SquadBlackboard board = entry.getValue();
            return board.knownTargets.isEmpty() && (gameTick - board.lastActivityTick) > BOARD_IDLE_TICKS;
        });
    }

    public void reportSighting(UUID reporterId, UUID targetId, Vec3 pos, long gameTick) {
        this.lastActivityTick = gameTick;
        knownTargets.put(targetId, new LkpReport(targetId, pos, gameTick, reporterId));
    }

    /** Returns the freshest LKP that has already propagated past the squad's cohesion callout delay. */
    public LkpReport freshestVisibleTo(UUID listenerId, int calloutDelayTicks, long gameTick) {
        LkpReport best = null;
        for (var it = knownTargets.entrySet().iterator(); it.hasNext(); ) {
            LkpReport r = it.next().getValue();
            long age = gameTick - r.reportedAtTick();
            if (age > LKP_EXPIRY_TICKS) {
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
        this.lastActivityTick = gameTick;
        this.lastAllyDeathPos = pos;
        this.lastAllyDeathTick = gameTick;
    }

    public boolean recentAllyDeath(long gameTick, int withinTicks) {
        return lastAllyDeathPos != null && (gameTick - lastAllyDeathTick) <= withinTicks;
    }

    public Vec3 lastAllyDeathPos() {
        return lastAllyDeathPos;
    }

    /** Ensures at most one squadmate claims a flank maneuver at a time while others hold/suppress the LKP. */
    public synchronized boolean tryClaimFlank(UUID npcId, long gameTick, int durationTicks) {
        this.lastActivityTick = gameTick;
        if (activeFlanker == null || activeFlanker.equals(npcId) || gameTick > flankClaimExpiry) {
            activeFlanker = npcId;
            flankClaimExpiry = gameTick + durationTicks;
            return true;
        }
        return false;
    }
}
