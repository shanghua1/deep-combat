package dev.momo.fieldkit.ballistics;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Clean 5-zone ballistic hit regions (no micro-zones like eyes/jaws/ears):
 *  - HEAD          : protected by Helmet (Lv.1-6)
 *  - UPPER_CHEST   : protected by Soft Vest + Front/Back SAPI Plate (Lv.1-6)
 *  - LOWER_ABDOMEN : protected by full-coverage heavy vest soft liner (e.g. AS-IOTV)
 *  - ARMS          : lateral upper-body hits (0.75x limb multiplier, bypasses chest plate)
 *  - LEGS          : lower-body hits (0.85x limb multiplier, bypasses chest plate -> leg meta)
 */
public enum HitZone {
    HEAD(1.85f),
    UPPER_CHEST(1.00f),
    LOWER_ABDOMEN(0.95f),
    ARMS(0.75f),
    LEGS(0.85f);

    public final float fleshMultiplier;

    HitZone(float fleshMultiplier) {
        this.fleshMultiplier = fleshMultiplier;
    }

    public static HitZone resolve(LivingEntity target, Entity bullet, boolean taczHeadshot) {
        if (taczHeadshot) return HEAD;
        if (bullet == null) return UPPER_CHEST;

        double height = Math.max(0.5, target.getBbHeight());
        double relY = (bullet.getY() - target.getY()) / height;

        if (relY >= 0.78) return HEAD;
        if (relY < 0.38) return LEGS;

        // Lateral check relative to target's body facing to separate ARMS from torso center
        Vec3 offset = bullet.position().subtract(target.position());
        float yawRad = (float) Math.toRadians(target.yBodyRot);
        double rightX = Math.cos(yawRad);
        double rightZ = Math.sin(yawRad);
        double lateral = Math.abs(offset.x * rightX + offset.z * rightZ);
        double halfWidth = Math.max(0.25, target.getBbWidth() * 0.5);

        if (relY >= 0.44 && lateral > halfWidth * 0.68) {
            return ARMS;
        }
        return relY >= 0.52 ? UPPER_CHEST : LOWER_ABDOMEN;
    }
}
