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
        if (event.isHeadShot()) HEADSHOTS.put(event.getBullet(), event.getHurtEntity());
        else HEADSHOTS.remove(event.getBullet());
    }

    public static boolean apply(Entity target, DamageSource source, float amount, Predicate<Float> hit) {
        if (!(target instanceof ServerPlayer player) || amount <= 0 || source.is(DamageTypeTags.BYPASSES_ARMOR)
            || HEADSHOTS.get(source.getDirectEntity()) == player) return hit.test(amount);
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (ArmorRefit.slots(chest).isEmpty()) return hit.test(amount);
        var incoming = source.getDirectEntity() == null ? Vec3.ZERO : source.getDirectEntity().getDeltaMovement().scale(-1);
        if (incoming.horizontalDistanceSqr() < 1e-6 && source.getSourcePosition() != null)
            incoming = source.getSourcePosition().subtract(player.position());
        if (incoming.horizontalDistanceSqr() < 1e-6) return hit.test(amount);
        var facing = Vec3.directionFromRotation(0, player.getYRot());
        var slot = incoming.dot(facing) >= 0 ? ArmorRefit.Slot.FRONT : ArmorRefit.Slot.BACK;
        if (!ArmorRefit.slots(chest).contains(slot)) return hit.test(amount);
        var plate = ArmorRefit.part(chest, slot);
        if (!(plate.getItem() instanceof PlateItem profile) || plate.getDamageValue() >= plate.getMaxDamage())
            return hit.test(amount);

        var armor = player.getAttribute(Attributes.ARMOR);
        var toughness = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (armor == null || toughness == null || armor.getModifier(MODIFIER) != null) return hit.test(amount);
        boolean applied;
        armor.addTransientModifier(new AttributeModifier(MODIFIER, profile.armor, AttributeModifier.Operation.ADD_VALUE));
        toughness.addTransientModifier(new AttributeModifier(MODIFIER, profile.toughness, AttributeModifier.Operation.ADD_VALUE));
        try {
            applied = hit.test(amount);
        } finally {
            armor.removeModifier(MODIFIER);
            toughness.removeModifier(MODIFIER);
        }

        if (applied && !player.hasInfiniteMaterials() && player.getItemBySlot(EquipmentSlot.CHEST) == chest && !chest.isEmpty()) {
            int wear = Math.max(1, (int)Math.ceil(amount / 8));
            plate.setDamageValue(Math.min(plate.getMaxDamage(), plate.getDamageValue() + wear));
            ArmorRefit.setPart(chest, slot, plate);
        }
        return applied;
    }

    private TaczPlateProtection() {}
}
