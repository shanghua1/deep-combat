package dev.momo.fieldkit.client;

import dev.momo.fieldkit.acoustics.AcousticProfile;
import dev.momo.fieldkit.armor.HeadsetItem;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;

/** Compatibility facade delegating to the new Tactical Acoustics Engine. */
public final class HeadsetAcoustics {
    private HeadsetAcoustics() {}

    @Nullable
    public static HeadsetItem equipped(@Nullable Player player) {
        return AcousticProfile.equippedHeadset(player);
    }
}
