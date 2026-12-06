package dev.momo.fieldkit.ai;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side acoustic stimulus bus (ZERO wallhack — purely realistic sound propagation).
 * Broadcasts gunshots, footsteps, bush rustling, reloads, and medical actions to nearby TacticalNpcEntity instances
 * whose actual worn headset hearing multiplier determines whether they detect the sound.
 */
public final class AcousticStimulusBus {
    public enum Kind {
        GUNSHOT_LOUD(82.0f, true),
        GUNSHOT_SUPPRESSED(32.0f, true),
        SPRINT_STEP(20.0f, false),
        BUSH_RUSTLE(24.0f, false),
        TACTICAL_ACTION(15.0f, false); // reload / heal / unzip

        public final float baseRadius;
        public final boolean isGunshot;

        Kind(float baseRadius, boolean isGunshot) {
            this.baseRadius = baseRadius;
            this.isGunshot = isGunshot;
        }
    }

    private AcousticStimulusBus() {}

    public static void emit(ServerLevel level, LivingEntity source, Vec3 pos, Kind kind) {
        if (level == null || source == null || !source.isAlive() || source.isSpectator()) return;
        // Upper bound search box accounts for ComTac VIII ~1.95x hearing multiplier
        double maxSearch = Math.min(128.0, kind.baseRadius * 2.0);
        AABB box = new AABB(pos, pos).inflate(maxSearch, Math.min(36.0, maxSearch * 0.5), maxSearch);
        var listeners = level.getEntitiesOfClass(TacticalNpcEntity.class, box, npc -> npc != source && npc.isAlive());
        for (TacticalNpcEntity npc : listeners) {
            double dist = npc.position().distanceTo(pos);
            double effectiveRadius = kind.baseRadius * npc.hearingMultiplier();
            if (dist <= effectiveRadius) {
                npc.onHearSound(source, pos, kind, dist);
            }
        }
    }

    /**
     * Hooked directly into TaCZ {@link GunFireEvent} so every player/mod gunshot alerts Hunters, Rats, and Squads.
     * Automatically distinguishes suppressed vs unsuppressed fire via TaCZ's {@link GunProperties#SILENCE} cache.
     */
    public static void onGunFire(GunFireEvent event) {
        if (event.getLogicalSide().isClient()) return;
        LivingEntity shooter = event.getShooter();
        if (shooter == null || !(shooter.level() instanceof ServerLevel level)) return;
        boolean suppressed = false;
        IGunOperator op = IGunOperator.fromLivingEntity(shooter);
        if (op != null) {
            AttachmentCacheProperty cache = op.getCacheProperty();
            if (cache != null) {
                Pair<Integer, Boolean> silence = cache.getCache(GunProperties.SILENCE);
                suppressed = silence != null && Boolean.TRUE.equals(silence.right());
            }
        }
        emit(level, shooter, shooter.getEyePosition(), suppressed ? Kind.GUNSHOT_SUPPRESSED : Kind.GUNSHOT_LOUD);
    }

    /** Lightweight periodic movement sound check for players (sprinting & foliage rustling). */
    public static void tickPlayerNoise(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) return;
        if ((player.tickCount & 7) != 0) return; // check every 8 ticks (2.5 Hz) for ultra-low overhead
        if (player.getDeltaMovement().horizontalDistanceSqr() < 0.0025) return;

        ServerLevel level = player.serverLevel();
        BlockState feet = level.getBlockState(player.blockPosition());
        if (feet.is(BlockTags.LEAVES) || feet.is(BlockTags.REPLACEABLE_BY_TREES)
            || feet.getBlock().getDescriptionId().contains("bush")
            || feet.getBlock().getDescriptionId().contains("tall_grass")
            || feet.getBlock().getDescriptionId().contains("fern")) {
            emit(level, player, player.position(), Kind.BUSH_RUSTLE);
            return;
        }
        if (player.isSprinting() && player.onGround()) {
            emit(level, player, player.position(), Kind.SPRINT_STEP);
        }
    }
}
