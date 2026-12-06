package dev.momo.fieldkit.ballistics;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.GunDamageSourcePart;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.momo.fieldkit.armor.ArmorRefit;
import dev.momo.fieldkit.armor.TacticalArmor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Unified 5-zone Lv.1-Lv.6 ballistic penetration engine (open-source Tarkov curve) shared by Players and AI.
 *  - Effective armor resistance decays with durability percentage: R_eff = (10 * Class) * (0.45 + 0.55 * durPct)
 *  - Sigmoid penetration roll: P = 1 / (1 + exp(-0.32 * (Pen - R_eff)))
 *  - Penetrated hits suffer 0%-32% mitigation; stopped hits deal 12%-24% blunt trauma and abrade armor durability
 *  - 0-durability preservation: plates/helmets/vests drop to 0 durability without vanishing (anvil-repairable)
 */
public final class BallisticEngine {
    private BallisticEngine() {}

    public static void onEntityHurtByGun(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide().isClient()) return;
        Entity rawTarget = event.getHurtEntity();
        if (!(rawTarget instanceof LivingEntity target)) return;

        Entity rawBullet = event.getBullet();
        EntityKineticBullet bullet = rawBullet instanceof EntityKineticBullet kb ? kb : null;

        HitZone zone = HitZone.resolve(target, rawBullet, event.isHeadShot());
        BallisticProfile.AmmoSpec ammo = BallisticProfile.resolveAmmo(bullet, event.getGunId(), event.getBaseAmount());

        // Start from 100-HP calibrated flesh damage * zone multiplier (neutralize TaCZ's own headshot multiplier
        // because HitZone.HEAD already applies the calibrated 1.85x multiplier cleanly!)
        float baseFlesh = ammo.fleshDamage() > 0.0f
            ? ammo.fleshDamage()
            : Math.max(4.0f, event.getBaseAmount() * BallisticProfile.TACZ_PLACEHOLDER_DAMAGE_SCALE);
        float incomingDamage = baseFlesh * zone.fleshMultiplier;
        event.setHeadshot(zone == HitZone.HEAD);
        event.setHeadshotMultiplier(1.0f);

        float finalDamage = switch (zone) {
            case HEAD -> resolveHelmetHit(target, incomingDamage, ammo);
            case UPPER_CHEST -> resolveUpperChestHit(target, rawBullet, incomingDamage, ammo);
            case LOWER_ABDOMEN -> resolveAbdomenHit(target, incomingDamage, ammo);
            case ARMS -> resolveLimbHit(target, EquipmentSlot.CHEST, incomingDamage, ammo, true);
            case LEGS -> resolveLimbHit(target, EquipmentSlot.LEGS, incomingDamage, ammo, false);
        };

        event.setBaseAmount(Math.max(0.5f, finalDamage));
        // Prevent vanilla Minecraft armor attributes from double-mitigating our calibrated Lv.1-6 ballistic damage
        var apSource = event.getDamageSource(GunDamageSourcePart.ARMOR_PIERCING);
        if (apSource != null) {
            event.setDamageSource(GunDamageSourcePart.NON_ARMOR_PIERCING, apSource);
        }
    }

    private static float resolveHelmetHit(LivingEntity target, float rawDamage, BallisticProfile.AmmoSpec ammo) {
        ItemStack helmet = target.getItemBySlot(EquipmentSlot.HEAD);
        BallisticProfile.ArmorSpec spec = BallisticProfile.armorSpecOf(helmet);
        if (spec.armorClass() <= 0) return rawDamage;

        Result res = simulateArmorHit(target, helmet, spec, rawDamage, ammo, false);
        if (!res.penetrated()) {
            target.level().playSound(null, target.getX(), target.getEyeY(), target.getZ(),
                SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.45f, 1.85f + target.getRandom().nextFloat() * 0.25f);
        }
        return res.finalDamage();
    }

    private static float resolveUpperChestHit(LivingEntity target, Entity bullet, float rawDamage, BallisticProfile.AmmoSpec ammo) {
        ItemStack chest = target.getItemBySlot(EquipmentSlot.CHEST);
        BallisticProfile.ArmorSpec softSpec = BallisticProfile.armorSpecOf(chest);

        // Determine front vs back plate slot from bullet incoming direction
        ArmorRefit.Slot slot = ArmorRefit.Slot.FRONT;
        if (bullet != null) {
            Vec3 incoming = bullet.getDeltaMovement().scale(-1.0);
            if (incoming.horizontalDistanceSqr() > 1e-6) {
                Vec3 facing = Vec3.directionFromRotation(0.0f, target.yBodyRot);
                slot = incoming.dot(facing) >= 0.0 ? ArmorRefit.Slot.FRONT : ArmorRefit.Slot.BACK;
            }
        }

        // Check ballistic plate first (takes priority if unbroken & stronger than soft liner)
        if (!chest.isEmpty() && ArmorRefit.slots(chest).contains(slot)) {
            ItemStack plate = ArmorRefit.part(chest, slot);
            BallisticProfile.ArmorSpec plateSpec = BallisticProfile.armorSpecOf(plate);
            if (plateSpec.armorClass() > 0 && plateSpec.armorClass() >= softSpec.armorClass()) {
                Result plateRes = simulateArmorHit(target, plate, plateSpec, rawDamage, ammo, true);
                ArmorRefit.setPart(chest, slot, plate);
                if (!plateRes.penetrated()) {
                    target.level().playSound(null, target.getX(), target.getY() + 1.1, target.getZ(),
                        SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.55f, 1.35f + target.getRandom().nextFloat() * 0.2f);
                }
                return plateRes.finalDamage();
            }
        }

        // Fallback to soft vest liner (when no plate or plate is at 0 durability)
        if (softSpec.armorClass() > 0) {
            return simulateArmorHit(target, chest, softSpec, rawDamage, ammo, false).finalDamage();
        }
        return rawDamage;
    }

    private static float resolveAbdomenHit(LivingEntity target, float rawDamage, BallisticProfile.AmmoSpec ammo) {
        ItemStack chest = target.getItemBySlot(EquipmentSlot.CHEST);
        BallisticProfile.ArmorSpec spec = BallisticProfile.armorSpecOf(chest);
        // Only full-coverage vests (e.g. AS-IOTV) protect lower abdomen; lightweight carriers leave it exposed
        if (spec.armorClass() > 0 && spec.coversAbdomen()) {
            return simulateArmorHit(target, chest, spec, rawDamage, ammo, false).finalDamage();
        }
        return rawDamage;
    }

    private static float resolveLimbHit(LivingEntity target, EquipmentSlot slot, float rawDamage, BallisticProfile.AmmoSpec ammo, boolean arms) {
        ItemStack piece = target.getItemBySlot(slot);
        BallisticProfile.ArmorSpec spec = BallisticProfile.armorSpecOf(piece);
        if (arms) {
            // Only heavy arm-pad vests offer light Lv.2 shoulder grazing protection
            if (spec.armorClass() > 0 && spec.coversArms()) {
                BallisticProfile.ArmorSpec shoulderSpec = new BallisticProfile.ArmorSpec(Math.min(2, spec.armorClass()), spec.destructibility(), false, true);
                return simulateArmorHit(target, piece, shoulderSpec, rawDamage, ammo, false).finalDamage();
            }
            return rawDamage;
        }
        // Legs: never protected by chest plates; tactical leggings offer modest Lv.2 fragmentation/pistol mitigation
        if (spec.armorClass() > 0) {
            return simulateArmorHit(target, piece, spec, rawDamage, ammo, false).finalDamage();
        }
        return rawDamage;
    }

    private record Result(boolean penetrated, float finalDamage) {}

    private static Result simulateArmorHit(LivingEntity target, ItemStack armorPiece, BallisticProfile.ArmorSpec spec,
                                           float rawDamage, BallisticProfile.AmmoSpec ammo, boolean isPlate) {
        int maxDur = Math.max(1, armorPiece.getMaxDamage());
        int curDur = Math.max(0, maxDur - armorPiece.getDamageValue());
        float durPct = armorPiece.isDamageableItem() ? (float) curDur / (float) maxDur : 1.0f;
        if (durPct <= 0.0f) {
            // Broken 0-durability armor preserves the item for repair but offers zero ballistic protection
            return new Result(true, rawDamage);
        }

        // Open-source Tarkov-style effective armor resistance
        float effectiveResistance = (spec.armorClass() * 10.0f) * (0.45f + 0.55f * durPct);
        float delta = ammo.pen() - effectiveResistance;
        double penChance = 1.0 / (1.0 + Math.exp(-0.32 * delta));
        boolean penetrated = target.getRandom().nextDouble() < penChance;

        float outDamage;
        float wearMultiplier;
        if (penetrated) {
            // High over-pen = 100% damage; barely squeaking through = ~68% damage
            float keepRatio = Math.clamp(0.76f + delta * 0.02f, 0.68f, 1.0f);
            outDamage = rawDamage * keepRatio;
            wearMultiplier = 0.85f;
        } else {
            // Stopped by armor: 12%..24% blunt trauma depending on how close pen was to resistance
            float bluntRatio = Math.clamp(0.20f + delta * 0.006f, 0.12f, 0.24f);
            outDamage = rawDamage * bluntRatio;
            wearMultiplier = 1.15f; // stopping a bullet stresses the plate/helmet more
        }

        // Apply durability wear (0-durability preservation: never breaks/vanishes!)
        boolean creative = target instanceof Player p && p.hasInfiniteMaterials();
        if (!creative && armorPiece.isDamageableItem()) {
            float rawWear = (rawDamage / 5.0f) * ammo.armorDamageRatio() * spec.destructibility() * wearMultiplier;
            int wear = Math.max(1, (int) Math.ceil(rawWear));
            int nextDamage = Math.min(maxDur, armorPiece.getDamageValue() + wear);
            armorPiece.setDamageValue(nextDamage);
        }

        // Neutralize vanilla armor double-dipping on deep-combat ballistic hits by keeping output well-calibrated
        return new Result(penetrated, outDamage);
    }
}
