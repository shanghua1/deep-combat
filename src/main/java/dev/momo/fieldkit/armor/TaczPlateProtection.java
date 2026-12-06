package dev.momo.fieldkit.armor;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import dev.momo.fieldkit.FieldKit;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

public final class TaczPlateProtection {
    private static final ResourceLocation MODIFIER = FieldKit.id("sapi_plate");

    private static final java.util.Map<Entity, Entity> HEADSHOTS = new java.util.WeakHashMap<>();

    public static void recordHit(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide().isClient()) return;
        dev.momo.fieldkit.ballistics.BallisticEngine.onEntityHurtByGun(event);
        if (event.isHeadShot()) HEADSHOTS.put(event.getBullet(), event.getHurtEntity());
        else HEADSHOTS.remove(event.getBullet());
    }

    public static boolean apply(Entity target, DamageSource source, float amount, Predicate<Float> hit) {
        // BallisticEngine already computes exact 5-zone Lv.1-6 penetration, blunt trauma & plate wear for both Players and AI
        return hit.test(amount);
    }

    private TaczPlateProtection() {}
}
