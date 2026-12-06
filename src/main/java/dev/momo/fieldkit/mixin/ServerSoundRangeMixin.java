package dev.momo.fieldkit.mixin;

import dev.momo.fieldkit.acoustics.AcousticProfile;
import javax.annotation.Nullable;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Expands Minecraft's hardcoded 16-block server sound broadcast radius to realistic metric distances
 * (~36m bare ears, up to 88m when any nearby player wears a tactical headset) so distant footsteps,
 * reloads, doors, and foliage actually reach the client audio engine.
 */
@Mixin(ServerLevel.class)
public abstract class ServerSoundRangeMixin {

    @Redirect(
        method = "playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V"
        )
    )
    private void fieldkit$expandPosSoundBroadcast(
        PlayerList playerList,
        @Nullable Player except,
        double x,
        double y,
        double z,
        double radius,
        ResourceKey<Level> dimension,
        Packet<?> packet
    ) {
        double expanded = fieldkit$computeExpandedRadius((ServerLevel) (Object) this, x, y, z, radius, packet);
        playerList.broadcast(except, x, y, z, expanded, dimension, packet);
    }

    @Redirect(
        method = "playSeededSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V"
        )
    )
    private void fieldkit$expandEntitySoundBroadcast(
        PlayerList playerList,
        @Nullable Player except,
        double x,
        double y,
        double z,
        double radius,
        ResourceKey<Level> dimension,
        Packet<?> packet
    ) {
        double expanded = fieldkit$computeExpandedRadius((ServerLevel) (Object) this, x, y, z, radius, packet);
        playerList.broadcast(except, x, y, z, expanded, dimension, packet);
    }

    @Unique
    private static double fieldkit$computeExpandedRadius(
        ServerLevel level, double x, double y, double z, double originalRadius, Packet<?> packet
    ) {
        SoundSource source = SoundSource.NEUTRAL;
        if (packet instanceof ClientboundSoundPacket p) source = p.getSource();
        else if (packet instanceof ClientboundSoundEntityPacket e) source = e.getSource();

        if (source == SoundSource.MUSIC || source == SoundSource.RECORDS || source == SoundSource.VOICE || source == SoundSource.MASTER) {
            return originalRadius;
        }
        if (originalRadius >= 92.0) return originalRadius;

        double target = Math.max(originalRadius, AcousticProfile.NAKED.frontRange() + 6.0);
        double maxHeadsetCap = AcousticProfile.maxBroadcastRange() + 6.0;
        double capSq = maxHeadsetCap * maxHeadsetCap;

        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= capSq && AcousticProfile.equippedHeadset(player) != null) {
                target = Math.max(target, maxHeadsetCap);
                break;
            }
        }
        return Math.min(96.0, target);
    }
}
